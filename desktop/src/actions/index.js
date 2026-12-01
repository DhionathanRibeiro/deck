// Registro de tipos de ação. Cada tipo é uma função async (action, ctx) => valor opcional.
// Plugins futuros (OBS etc.) só precisam chamar register('obs_scene', fn).
const { shell } = require('electron');
const { spawn } = require('child_process');
const path = require('path');
const native = require('../native');

const registry = new Map();
const register = (type, fn) => registry.set(type, fn);

const expand = (s = '') => s.replace(/%([^%]+)%/g, (m, k) => process.env[k] ?? m);
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function splitArgs(s = '') {
  const out = []; const re = /"([^"]*)"|(\S+)/g; let m;
  while ((m = re.exec(s))) out.push(m[1] ?? m[2]);
  return out;
}

function launch(file, args = [], opts = {}) {
  return new Promise((resolve, reject) => {
    const child = spawn(file, args, { detached: true, stdio: 'ignore', windowsHide: !!opts.hidden, cwd: opts.cwd, shell: false });
    child.once('error', reject);
    child.once('spawn', () => { child.unref(); resolve(); });
  });
}

async function openPath(p) {
  const err = await shell.openPath(p);
  if (err) throw new Error(err);
}

// ---------- Abrir ----------
register('open_url', async (a) => {
  if (a.browser) return launch(expand(a.browser), [a.url]);
  await shell.openExternal(a.url);
});

register('open_path', async (a) => openPath(expand(a.path)));

register('open_app', async (a) => {
  const p = expand(a.path);
  // "Trazer para frente se já estiver aberto" em vez de abrir outra instância
  if (a.focus !== false && !/^shell:/i.test(p)) {
    try { await native.call('focus', p); return; } catch (e) { if (!/notfound/.test(e.message)) console.warn(e.message); }
  }
  if (/^shell:AppsFolder\\/i.test(p)) return launch('explorer.exe', [p]);   // app da Microsoft Store
  if (!a.args && /\.(lnk|url)$/i.test(p)) return openPath(p);                // atalho: o Windows resolve
  return launch(p, splitArgs(expand(a.args)), { cwd: /[\\/]/.test(p) ? path.dirname(p) : undefined });
});

// ---------- Teclado ----------
register('hotkey', async (a) => { await native.call('keys', a.keys); });

register('text', async (a) => {
  const t = a.enter ? a.text + '\n' : a.text;
  await native.call('text', Buffer.from(t, 'utf8').toString('base64'), a.mode === 'type' ? 'type' : 'paste');
});

// ---------- Mídia e som ----------
const MEDIA = { playpause: 'playpause', next: 'next', prev: 'prev', stop: 'stop' };
register('media', async (a) => {
  if (a.key === 'mute') return native.call('vol', 'mute', 'toggle');
  if (!MEDIA[a.key]) throw new Error('tecla de mídia inválida');
  await native.call('keys', MEDIA[a.key]);
});

// op: set (0..100) | step (±pontos) | mute (toggle|on|off)
const muteArg = (v) => (v === 'on' || v === true ? '1' : v === 'off' || v === false ? '0' : 'toggle');
// O ajudante devolve "0.45" ou "0.45 mute"; o celular mostra isso num aviso discreto.
const volMsg = (prefix) => (r) => (/mute/.test(r) ? `${prefix} mudo` : `${prefix} ${Math.round(parseFloat(r) * 100)}%`);

register('volume', async (a) => {
  const r = a.op === 'mute'
    ? await native.call('vol', 'mute', muteArg(a.value))
    : await native.call('vol', a.op === 'set' ? 'set' : 'step', (Number(a.value) || 0) / 100);
  return volMsg('Volume')(r);
});

register('app_volume', async (a) => {
  const r = a.op === 'mute'
    ? await native.call('appvol', a.app, 'mute', muteArg(a.value))
    : await native.call('appvol', a.app, a.op === 'set' ? 'set' : 'step', (Number(a.value) || 0) / 100);
  return volMsg(path.basename(a.app, path.extname(a.app)))(r);
});

register('brightness', async (a) => 'Brilho ' + await native.call('bright', a.op === 'set' ? 'set' : 'step', Number(a.value) || 0) + '%');

// ---------- Sistema ----------
register('system', async (a) => {
  switch (a.op) {
    case 'lock': return native.call('lock');
    case 'sleep': return native.call('sleep');
    case 'shutdown': return launch('shutdown.exe', ['/s', '/t', '0'], { hidden: true });
    case 'restart': return launch('shutdown.exe', ['/r', '/t', '0'], { hidden: true });
    case 'logoff': return launch('shutdown.exe', ['/l'], { hidden: true });
    default: throw new Error('operação de sistema inválida');
  }
});

register('screenshot', async (a) => {
  if (a.mode === 'file') { await native.call('shot', expand(a.folder || '')); return 'Print salvo em Imagens › Screenshots'; }
  if (a.mode === 'record') return native.call('keys', 'win+alt+r');   // Xbox Game Bar
  return native.call('keys', 'win+shift+s');                          // Ferramenta de Captura
});

register('window', async (a) => {
  if (a.op === 'minimize_all') return native.call('minall');
  if (a.op === 'show_desktop') return native.call('keys', 'win+d');
  if (a.op === 'switch') return native.call('keys', 'alt+tab');
  if (a.op === 'focus') {
    try { await native.call('focus', expand(a.app)); } catch (e) { throw new Error(/notfound/.test(e.message) ? 'Esse app não está aberto' : e.message); }
    return;
  }
  throw new Error('operação de janela inválida');
});

// ---------- Scripts ----------
register('script', async (a) => {
  const p = expand(a.path);
  const args = splitArgs(expand(a.args));
  const opts = { hidden: a.hidden !== false, cwd: path.dirname(p) };
  const ext = path.extname(p).toLowerCase();
  if (ext === '.ps1') return launch('powershell.exe', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', p, ...args], opts);
  if (ext === '.py' || ext === '.pyw') return launch(ext === '.pyw' || opts.hidden ? 'pythonw.exe' : 'python.exe', [p, ...args], opts);
  if (ext === '.bat' || ext === '.cmd') return launch('cmd.exe', ['/c', p, ...args], opts);
  return launch(p, args, opts);
});

register('command', async (a) => launch('cmd.exe', ['/c', expand(a.cmd)], { hidden: a.hidden !== false }));

// ---------- Deck ----------
register('none', async () => {});
register('profile', async (a, ctx) => {
  if (!ctx.server) throw new Error('sem servidor');
  ctx.server.setActive(a.profile || null);
});

// ---------- Macro ----------
// steps: [{ action: {...}, delay: ms antes do próximo }]
register('macro', async (a, ctx) => {
  for (const s of a.steps || []) {
    await run(s.action, ctx);
    if (s.delay) await sleep(Math.min(Number(s.delay) || 0, 60000));
  }
});

async function run(action, ctx = {}) {
  const fn = registry.get(action && action.type);
  if (!fn) throw new Error('Ação desconhecida: ' + (action && action.type));
  return fn(action, ctx);
}

module.exports = { register, run, types: () => [...registry.keys()] };
