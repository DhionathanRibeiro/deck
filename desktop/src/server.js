// Servidor WebSocket: pareamento por PIN, token por aparelho, envio do deck e execução dos toques.
const { WebSocketServer } = require('ws');
const crypto = require('crypto');
const os = require('os');
const store = require('./store');
const actions = require('./actions');
const deckops = require('./deckops');
const native = require('./native');
// fora da lista de volume: o próprio DECK e serviços do Windows que às vezes abrem sessão de som
const HIDE_MIX = new Set(['deck-native', 'svchost', 'audiodg', 'deck']);

const sha = (s) => crypto.createHash('sha256').update(s).digest('hex');
const newPin = () => String(crypto.randomInt(0, 1e6)).padStart(6, '0');

// Só rede local: loopback, 10/8, 172.16/12, 192.168/16, link-local e IPv6 locais.
function isLocal(addr = '') {
  const a = addr.replace(/^::ffff:/, '');
  if (a === '127.0.0.1' || a === '::1') return true;
  if (/^10\./.test(a) || /^192\.168\./.test(a) || /^169\.254\./.test(a)) return true;
  const m = a.match(/^172\.(\d+)\./); if (m && +m[1] >= 16 && +m[1] <= 31) return true;
  if (/^f[cd]/i.test(a) || /^fe80:/i.test(a)) return true;
  return false;
}

function lanIps() {
  const skip = /vEthernet|VirtualBox|VMware|WSL|Hyper-V|Loopback|Bluetooth|Tailscale|ZeroTier/i;
  const out = [];
  for (const [name, list] of Object.entries(os.networkInterfaces())) {
    if (skip.test(name)) continue;
    for (const i of list || []) if (i.family === 'IPv4' && !i.internal && isLocal(i.address)) out.push(i.address);
  }
  // 192.168.x primeiro (Wi-Fi doméstico costuma ser esse)
  return out.sort((x, y) => (y.startsWith('192.168.') - x.startsWith('192.168.')));
}

class DeckServer {
  constructor(onChange) {
    this.onChange = onChange || (() => {});
    this.pin = newPin();
    this.badTries = 0;
    this.clients = new Set();
    this.wss = null;
  }

  start(port) {
    this.port = port;
    this.wss = new WebSocketServer({ host: '0.0.0.0', port, perMessageDeflate: false, maxPayload: 1 << 20 });
    this.wss.on('connection', (ws, req) => this._accept(ws, req));
    this.wss.on('error', (e) => { this.error = e.message; this.onChange(); });
    this.wss.on('listening', () => { this.error = null; this.onChange(); });
  }

  stop() { if (this.wss) { for (const c of this.clients) c.ws.terminate(); this.wss.close(); this.wss = null; } }

  regenPin() { this.pin = newPin(); this.badTries = 0; this.onChange(); }

  info() {
    return {
      pin: this.pin, port: this.port, ips: lanIps(), name: os.hostname(), error: this.error || null,
      paused: !!store.getSettings().paused,
      online: [...this.clients].filter((c) => c.auth).map((c) => ({ id: c.deviceId, device: c.device, ip: c.ip })),
      devices: store.getDevices().map(({ id, device, created, lastSeen }) => ({ id, device, created, lastSeen })),
    };
  }

  forget(id) {
    store.setDevices(store.getDevices().filter((d) => d.id !== id));
    for (const c of this.clients) if (c.deviceId === id) c.ws.close(4001, 'forgotten');
    this.onChange();
  }

  // ---------- Perfil ativo ----------
  // deck.profile é o perfil "de casa" (o que está aberto no editor). O perfil automático ou o escolhido
  // por um botão fica só aqui, em memória, e o celular recebe por {t:'profile'}.
  activeProfile() {
    const d = store.getDeck();
    return this.active && d.profiles.some((p) => p.id === this.active) ? this.active : d.profile;
  }
  setActive(id) {
    const before = this.activeProfile();
    this.active = id || null;
    const now = this.activeProfile();
    if (now !== before) { this.broadcast({ t: 'profile', profile: now }); this.onChange(); }
  }
  deckForClients() { return { ...store.getDeck(), profile: this.activeProfile() }; }
  online() { return [...this.clients].some((c) => c.auth); }

  broadcastDeck() { const d = this.deckForClients(); for (const c of this.clients) if (c.auth) this._send(c, { t: 'deck', deck: d }); }
  broadcast(msg) { for (const c of this.clients) if (c.auth) this._send(c, msg); }

  _send(c, msg) { if (c.ws.readyState === 1) c.ws.send(JSON.stringify(msg)); }

  _accept(ws, req) {
    const ip = (req.socket.remoteAddress || '').replace(/^::ffff:/, '');
    if (!isLocal(ip)) { ws.close(4003, 'not local'); return; }
    req.socket.setNoDelay(true);
    const c = { ws, ip, auth: false, device: '?', deviceId: null, alive: Date.now() };
    this.clients.add(c);
    const timer = setTimeout(() => { if (!c.auth) { this._send(c, { t: 'error', code: 'timeout' }); ws.close(); } }, 10000);

    ws.on('message', (raw) => {
      let m; try { m = JSON.parse(raw); } catch { return; }
      c.alive = Date.now();
      if (!c.auth) return this._auth(c, m, timer);
      this._handle(c, m);
    });
    ws.on('close', () => { clearTimeout(timer); this.clients.delete(c); if (c.auth) this.onChange(); });
    ws.on('error', () => {});
  }

  _auth(c, m, timer) {
    const devices = store.getDevices();
    if (m.t === 'hello' && m.token) {
      const d = devices.find((x) => x.hash === sha(m.token));
      if (!d) { this._send(c, { t: 'error', code: 'bad_token' }); return c.ws.close(); }
      d.lastSeen = Date.now(); d.device = m.device || d.device; store.setDevices(devices);
      return this._ok(c, d, timer);
    }
    if (m.t === 'pair') {
      if (store.getSettings().paused || String(m.pin) !== this.pin) {
        if (++this.badTries >= 5) this.regenPin();
        this._send(c, { t: 'error', code: 'bad_pin' }); return c.ws.close();
      }
      const token = crypto.randomBytes(24).toString('base64url');
      const d = { id: crypto.randomUUID(), device: String(m.device || 'Celular').slice(0, 60), hash: sha(token), created: Date.now(), lastSeen: Date.now() };
      store.setDevices([...devices, d]);
      this.regenPin(); // PIN é de uso único
      this._send(c, { t: 'paired', token, name: os.hostname() });
      return this._ok(c, d, timer);
    }
    this._send(c, { t: 'error', code: 'bad_token' }); c.ws.close();
  }

  _ok(c, d, timer) {
    clearTimeout(timer);
    Object.assign(c, { auth: true, device: d.device, deviceId: d.id });
    this._send(c, { t: 'deck', deck: this.deckForClients() });
    if (this.lastStats) this._send(c, this.lastStats);
    this.onChange();
  }

  setDeck(deck) {
    // trocou de perfil no editor: o celular acompanha (cancela o perfil automático)
    if (deck.profile !== store.getDeck().profile) this.active = null;
    store.setDeck(deck);
    this.broadcastDeck();
  }

  async _handle(c, m) {
    if (m.t === 'ping') return this._send(c, { t: 'pong' });
    if (m.t === 'mixer') return this._mixer(c);
    // ---------- Teclado e mouse (tela Controle do celular) ----------
    if (m.t === 'm' || m.t === 'click' || m.t === 'wheel' || m.t === 'type' || m.t === 'key') {
      if (store.getSettings().paused) return;
      const int = (v, lim) => Math.max(-lim, Math.min(lim, Math.round(Number(v) || 0)));
      try {
        if (m.t === 'm') await native.call('mmove', int(m.x, 2000), int(m.y, 2000));
        else if (m.t === 'wheel') await native.call('mwheel', int(m.y, 3000), int(m.x, 3000));
        else if (m.t === 'click') {
          const b = ['left', 'right', 'middle'].includes(m.b) ? m.b : 'left';
          const a = ['click', 'down', 'up', 'dbl'].includes(m.a) ? m.a : 'click';
          await native.call('mbtn', b, a);
        } else if (m.t === 'key') {
          if (typeof m.keys === 'string' && m.keys.length <= 60) await native.call('keys', m.keys);
        } else {
          const back = Math.max(0, Math.min(60, Number(m.back) || 0));
          if (back) await native.call('keys', Array(back).fill('backspace').join(' '));
          if (typeof m.text === 'string' && m.text) await native.call('text', Buffer.from(m.text.slice(0, 2000)).toString('base64'), 'type');
        }
      } catch (e) {
        // mover o mouse em cima de janela de administrador falha: avisa só uma vez a cada 5 s
        if (!c.ctlErr || Date.now() - c.ctlErr > 5000) { c.ctlErr = Date.now(); this._send(c, { t: 'ack', ok: false, msg: String(e.message || e) }); }
      }
      return;
    }
    if (m.t === 'vol' || m.t === 'media') {
      if (store.getSettings().paused) return this._send(c, { t: 'ack', ok: false, msg: 'DECK pausado no PC' });
      try {
        if (m.t === 'media') {
          if (!['playpause', 'next', 'prev'].includes(m.key)) return;
          await native.call('keys', m.key);
          return;
        }
        const app = m.app ? String(m.app) : null;
        const op = m.mute !== undefined ? ['mute', m.mute === true ? '1' : m.mute === false ? '0' : 'toggle']
          : ['set', Math.max(0, Math.min(1, Number(m.set) || 0)).toFixed(3)];
        const r = await native.call(app ? 'appvol' : 'vol', ...(app ? [app] : []), ...op);
        this._send(c, { t: 'vol', app, vol: parseFloat(r), mute: / mute$/.test(r) });
      } catch (e) { this._send(c, { t: 'ack', ok: false, msg: String(e.message || e) }); }
      return;
    }
    if (m.t === 'edit') {
      try { this.setDeck(deckops.apply(store.getDeck(), m)); this.onDeckEdited && this.onDeckEdited(); }
      catch (e) { this._send(c, { t: 'ack', b: m.b, ok: false, msg: e.message }); }
      return;
    }
    if (m.t === 'press') {
      if (store.getSettings().paused) return this._send(c, { t: 'ack', b: m.b, ok: false, msg: 'DECK pausado no PC' });
      const b = findButton(store.getDeck(), m.b);
      if (!b) return this._send(c, { t: 'ack', b: m.b, ok: false, msg: 'Botão não existe' });
      // botão de dois estados: no estado 2 executa a ação do estado 2, depois troca
      const on = !!(b.toggle && b.on);
      const action = on ? b.alt?.action : b.action;
      if (action && (action.type === 'page' || action.type === 'back')) return; // navegação é no celular
      try {
        const value = await actions.run(action, { button: b, server: this });
        this._send(c, { t: 'ack', b: m.b, ok: true, ...(typeof value === 'string' && value ? { value } : {}) });
        if (b.toggle) this._flip(b.id, !on);
      }
      catch (e) { this._send(c, { t: 'ack', b: m.b, ok: false, msg: String(e.message || e) }); }
    }
  }

  // ---------- Mixer: volume geral + apps com som. O ícone de cada app vai só na primeira vez por conexão. ----------
  async _mixer(c) {
    try {
      const r = JSON.parse(await native.call('mixer'));
      c.icons = c.icons || new Set();
      this.iconCache = this.iconCache || new Map();
      const apps = [];
      for (const a of r.apps) {
        if (HIDE_MIX.has(a.id)) continue;
        const o = { id: a.id, name: a.name === a.id ? a.id[0].toUpperCase() + a.id.slice(1) : a.name, vol: a.vol, mute: a.mute, active: a.active };
        if (!c.icons.has(a.id) && a.path && this.iconOf) {
          if (!this.iconCache.has(a.path)) this.iconCache.set(a.path, await this.iconOf(a.path));
          const icon = this.iconCache.get(a.path);
          if (icon) o.icon = icon;
          c.icons.add(a.id);
        }
        apps.push(o);
      }
      apps.sort((x, y) => (y.active - x.active) || x.name.localeCompare(y.name));
      // tocando = algum app soltando som agora (serve para o ícone de play/pause)
      const playing = r.apps.some((a) => a.id !== 'deck-native' && a.peak > 0.001);
      this._send(c, { t: 'mixer', master: r.master, mute: r.mute, playing, apps });
    } catch (e) { this._send(c, { t: 'mixer', error: String(e.message || e) }); }
  }

  // Salva o estado sem reenviar o deck inteiro (as imagens pesam): só avisa {t:'state'}.
  _flip(id, on) {
    const d = structuredClone(store.getDeck());
    const b = findButton(d, id); if (!b) return;
    b.on = on;
    store.setDeck(d);
    this.broadcast({ t: 'state', b: id, on });
    this.onDeckEdited && this.onDeckEdited();
  }

  // ---------- CPU e RAM para os widgets (só quando algum botão mostra isso e há celular conectado) ----------
  startStats() {
    let prev = cpuTimes();
    let busy = false;
    this.statsTimer = setInterval(async () => {
      const cur = cpuTimes();
      const idle = cur.idle - prev.idle, total = cur.total - prev.total;
      prev = cur;
      if (!this.online() || busy) return;
      const cpu = total > 0 ? Math.round(100 * (1 - idle / total)) : 0;
      const ram = Math.round(100 * (1 - os.freemem() / os.totalmem()));
      const gb = (b) => Math.round(b / 1073741824 * 10) / 10;
      const msg = { t: 'stats', cpu, ram, ramUsed: gb(os.totalmem() - os.freemem()), ramTotal: gb(os.totalmem()) };
      // GPU e disco vêm do ajudante nativo (se falhar, manda só CPU e RAM)
      busy = true;
      try { Object.assign(msg, JSON.parse(await native.call('perf'))); } catch {}
      busy = false;
      this.lastStats = msg;
      this.broadcast(msg);
    }, 2000);
  }
}

function cpuTimes() {
  let idle = 0, total = 0;
  for (const c of os.cpus()) { for (const v of Object.values(c.times)) total += v; idle += c.times.idle; }
  return { idle, total };
}


function findButton(deck, id) {
  for (const p of deck.profiles) for (const pg of p.pages) for (const b of pg.buttons) if (b.id === id) return b;
  return null;
}

module.exports = { DeckServer, lanIps };
