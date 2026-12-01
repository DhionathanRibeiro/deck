// DECK — criado por Dhionathan Ribeiro. © 2026 Dhionathan Ribeiro. Gratuito e de código aberto; PROIBIDA A VENDA (veja LICENSE).
// Feito para ajudar as pessoas a ter uma internet e um computador melhores. O autor não autoriza a venda em nenhum momento.
// DECK, processo principal: bandeja, janela de pareamento, servidor e anúncio mDNS.
const { app, BrowserWindow, Tray, Menu, ipcMain, nativeImage, dialog, shell } = require('electron');
const path = require('path');
const fs = require('fs');
const QRCode = require('qrcode');
const store = require('./store');
const discovery = require('./discovery');
const { DeckServer } = require('./server');
const native = require('./native');

// Pasta de dados alternativa (só para testes): DECK_DATA=C:\pasta
if (process.env.DECK_DATA) app.setPath('userData', process.env.DECK_DATA);
if (!app.requestSingleInstanceLock()) { app.quit(); return; }

const LOGO_FILE = 'dhlogo-ilustrator-branco.png';
const logoPath = () => {
  const candidates = [
    path.join(process.resourcesPath || '', 'assets', LOGO_FILE),
    path.join(__dirname, '..', '..', 'assets', LOGO_FILE),
  ];
  return candidates.find((p) => fs.existsSync(p)) || null;
};

let win = null;
let tray = null;
let quitting = false;
const server = new DeckServer(() => pushInfo());

function trayIcon() {
  const p = logoPath();
  if (p) {
    const img = nativeImage.createFromPath(p);
    const { width, height } = img.getSize();
    const s = 32 / Math.max(width, height);
    return img.resize({ width: Math.round(width * s), height: Math.round(height * s), quality: 'best' });
  }
  // Sem logo ainda: um ponto branco discreto.
  const n = 16, buf = Buffer.alloc(n * n * 4);
  for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
    const d = Math.hypot(x - 7.5, y - 7.5), i = (y * n + x) * 4;
    if (d < 5) buf.fill(255, i, i + 4);
  }
  return nativeImage.createFromBitmap(buf, { width: n, height: n });
}

function createWindow() {
  if (win) { win.show(); win.focus(); return; }
  win = new BrowserWindow({
    width: 1180, height: 760, minWidth: 900, minHeight: 600,
    show: false, backgroundColor: '#0b0b0c', title: 'DECK',
    titleBarStyle: 'hidden',
    titleBarOverlay: { color: '#0b0b0c', symbolColor: '#a1a1aa', height: 40 },
    autoHideMenuBar: true,
    icon: fs.existsSync(path.join(__dirname, '..', 'build', 'icon.ico')) ? path.join(__dirname, '..', 'build', 'icon.ico') : undefined,
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false },
  });
  win.loadFile(path.join(__dirname, 'ui', 'index.html'));
  if (!app.isPackaged) win.webContents.on('console-message', (e) => { if (e.level === 'error' || e.level === 'warning') console.log('[ui]', e.message); });
  win.once('ready-to-show', () => win.show());
  win.on('close', (e) => { if (!quitting) { e.preventDefault(); win.hide(); } });
  win.on('closed', () => { win = null; });
}

async function infoPayload() {
  const i = server.info();
  const ip = i.ips[0] || '127.0.0.1';
  const alt = i.ips.slice(1).map((x) => '&alt=' + x).join('');
  const uri = `deck://${ip}:${i.port}?pin=${i.pin}&name=${encodeURIComponent(i.name)}${alt}`;
  const qr = await QRCode.toDataURL(uri, { margin: 1, width: 280, color: { dark: '#0b0b0c', light: '#f4f4f5' } });
  return { ...i, uri, qr };
}

let pushTimer = null;
function pushInfo() {
  clearTimeout(pushTimer);
  pushTimer = setTimeout(async () => {
    updateTray();
    if (win && !win.isDestroyed()) win.webContents.send('info', await infoPayload());
  }, 30);
}

function updateTray() {
  if (!tray) return;
  const i = server.info();
  const paused = i.paused;
  tray.setToolTip(`DECK — ${paused ? 'pausado' : i.online.length ? i.online.length + ' conectado(s)' : 'aguardando celular'}`);
  tray.setContextMenu(Menu.buildFromTemplate([
    { label: 'Abrir DECK', click: createWindow },
    { label: paused ? 'Retomar' : 'Pausar', click: () => { store.setSettings({ paused: !paused }); pushInfo(); } },
    { type: 'separator' },
    { label: 'Iniciar com o Windows', type: 'checkbox', checked: !!store.getSettings().openAtLogin, click: (m) => setAutoStart(m.checked) },
    { type: 'separator' },
    { label: 'Sair', click: () => { quitting = true; app.quit(); } },
  ]));
}

// Na versão portátil o .exe roda de uma pasta temporária: o Windows precisa abrir o arquivo original.
function loginItem(on) {
  if (!app.isPackaged) return;
  const portable = process.env.PORTABLE_EXECUTABLE_FILE;
  app.setLoginItemSettings({ openAtLogin: on, args: ['--hidden'], ...(portable ? { path: portable } : {}) });
}

function setAutoStart(on) {
  store.setSettings({ openAtLogin: on });
  loginItem(on);
  updateTray();
}

// ---------- Editor ----------
server.iconOf = (p) => iconOf(p);
server.onDeckEdited = () => { if (win && !win.isDestroyed()) win.webContents.send('deck', store.getDeck()); };

ipcMain.handle('deck:get', () => store.getDeck());
ipcMain.handle('settings:get', () => store.getSettings());
ipcMain.handle('settings:set', (_e, patch) => { store.setSettings(patch); if (patch.autoProfiles === false) server.setActive(null); return store.getSettings(); });
// apps com janela abertas agora (para ligar um app a um perfil com um clique)
ipcMain.handle('apps:running', async () => {
  const out = await new Promise((resolve) => {
    require('child_process').execFile('powershell.exe', ['-NoProfile', '-Command',
      'Get-Process | Where-Object { $_.MainWindowTitle -and $_.Path } | Select-Object -Property ProcessName,Path -Unique | ConvertTo-Json -Compress'],
    { windowsHide: true, timeout: 8000 }, (err, stdout) => resolve(err ? '[]' : stdout || '[]'));
  });
  let list; try { list = JSON.parse(out); } catch { list = []; }
  if (!Array.isArray(list)) list = [list];
  const seen = new Set();
  return list.filter((p) => p && p.Path && !seen.has(p.ProcessName.toLowerCase()) && seen.add(p.ProcessName.toLowerCase()))
    .map((p) => ({ name: p.ProcessName, exe: path.basename(p.Path), path: p.Path }));
});
ipcMain.handle('deck:set', (_e, deck) => { server.setDeck(deck); });

async function iconOf(p) {
  const tmp = path.join(app.getPath('temp'), `deck-icon-${Date.now()}-${Math.random().toString(36).slice(2)}.png`);
  try {
    p = String(p || '').replace(/%([^%]+)%/g, (m, k) => process.env[k] ?? m);
    await native.call('icon', p, tmp);
    return fs.readFileSync(tmp).toString('base64');
  } catch { return null; } finally { fs.rm(tmp, { force: true }, () => {}); }
}

// Arquivo arrastado para a janela: descobre o que ele é e sugere o botão.
ipcMain.handle('file:inspect', async (_e, p) => {
  const ext = path.extname(p).toLowerCase();
  const name = path.basename(p, ext);
  let st; try { st = fs.statSync(p); } catch { return null; }
  if (st.isDirectory()) return { label: name || p, action: { type: 'open_path', path: p }, icon: await iconOf(p) };
  if (ext === '.lnk') {
    let link = null; try { link = shell.readShortcutLink(p); } catch {}
    if (link && link.target) {
      const isExe = /\.exe$/i.test(link.target);
      return {
        label: name,
        action: isExe ? { type: 'open_app', path: link.target, args: link.args || '' } : { type: 'open_path', path: link.target },
        icon: await iconOf(p),
      };
    }
    return { label: name, action: { type: 'open_app', path: p, args: '' }, icon: await iconOf(p) };
  }
  if (ext === '.url') {
    const url = (fs.readFileSync(p, 'utf8').match(/^URL=(.+)$/m) || [])[1];
    if (url) return { label: name, action: { type: 'open_url', url: url.trim() }, icon: await iconOf(p) };
  }
  if (ext === '.exe') return { label: name, action: { type: 'open_app', path: p, args: '' }, icon: await iconOf(p) };
  if (['.bat', '.cmd', '.ps1', '.py', '.pyw'].includes(ext)) return { label: name, action: { type: 'script', path: p, args: '', hidden: true }, icon: null };
  return { label: name, action: { type: 'open_path', path: p }, icon: await iconOf(p) };
});

ipcMain.handle('icon:fromPath', (_e, p) => iconOf(p));

ipcMain.handle('icon:upload', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: [{ name: 'Imagens', extensions: ['png', 'jpg', 'jpeg', 'webp', 'ico', 'bmp'] }] });
  if (r.canceled || !r.filePaths[0]) return null;
  let img = nativeImage.createFromPath(r.filePaths[0]);
  if (img.isEmpty()) return null;
  const { width, height } = img.getSize();
  const s = Math.min(1, 160 / Math.max(width, height));
  if (s < 1) img = img.resize({ width: Math.round(width * s), height: Math.round(height * s), quality: 'best' });
  return img.toPNG().toString('base64');
});

ipcMain.handle('dialog:file', async (_e, filters) => {
  const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: filters || [] });
  return r.canceled ? null : r.filePaths[0];
});
ipcMain.handle('dialog:folder', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openDirectory'] });
  return r.canceled ? null : r.filePaths[0];
});

// ---------- Importar / exportar perfil ----------
ipcMain.handle('profile:export', async (_e, profileId) => {
  const deck = store.getDeck();
  const profile = deck.profiles.find((p) => p.id === profileId);
  if (!profile) return false;
  const used = new Set();
  for (const pg of profile.pages) for (const b of pg.buttons) if (/^img:/.test(b.icon || '')) used.add(b.icon.slice(4));
  const images = Object.fromEntries([...used].filter((k) => deck.images?.[k]).map((k) => [k, deck.images[k]]));
  const r = await dialog.showSaveDialog(win, {
    defaultPath: path.join(app.getPath('documents'), `DECK - ${profile.name}.json`),
    filters: [{ name: 'Perfil do DECK', extensions: ['json'] }],
  });
  if (r.canceled || !r.filePath) return false;
  fs.writeFileSync(r.filePath, JSON.stringify({ format: 'deck-profile', v: 1, profile, images }, null, 2));
  return true;
});

ipcMain.handle('profile:import', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: [{ name: 'Perfil do DECK', extensions: ['json'] }] });
  if (r.canceled || !r.filePaths[0]) return null;
  const data = JSON.parse(fs.readFileSync(r.filePaths[0], 'utf8'));
  if (data.format !== 'deck-profile' || !data.profile?.pages) throw new Error('Arquivo não é um perfil do DECK');
  const deck = structuredClone(store.getDeck());
  const uid = () => Math.random().toString(36).slice(2, 9);
  const pageIds = new Map(data.profile.pages.map((p) => [p.id, 'p' + uid()]));
  const profile = {
    ...data.profile,
    id: 'pf' + uid(),
    pages: data.profile.pages.map((p) => ({
      ...p, id: pageIds.get(p.id),
      buttons: p.buttons.map((b) => ({
        ...b, id: 'b' + uid(),
        action: b.action?.type === 'page' ? { ...b.action, page: pageIds.get(b.action.page) || b.action.page } : b.action,
      })),
    })),
  };
  deck.profiles.push(profile);
  deck.images = { ...(deck.images || {}), ...(data.images || {}) };
  server.setDeck(deck);
  return deck;
});

ipcMain.on('theme', (_e, t) => {
  if (!win || win.isDestroyed()) return;
  const light = t === 'light';
  try { win.setTitleBarOverlay({ color: light ? '#f4f4f3' : '#0b0b0c', symbolColor: light ? '#6b6b74' : '#a1a1aa', height: 40 }); } catch {}
  win.setBackgroundColor(light ? '#f4f4f3' : '#0b0b0c');
});

ipcMain.handle('info', () => infoPayload());
ipcMain.handle('regen-pin', () => { server.regenPin(); });
ipcMain.handle('forget', (_e, id) => server.forget(id));
ipcMain.handle('logo', () => {
  const p = logoPath();
  return p ? 'data:image/png;base64,' + fs.readFileSync(p).toString('base64') : null;
});

app.on('second-instance', createWindow);
app.on('window-all-closed', (e) => e.preventDefault());
app.on('before-quit', () => { quitting = true; server.stop(); discovery.unpublish(); native.stop(); });

app.whenReady().then(() => {
  app.setAppUserModelId('com.dhionathan.deck');
  const { port } = store.getSettings();
  server.start(port);
  discovery.publish(port);
  native.warm();
  server.startStats();
  require('./autoprofile').start(server);
  tray = new Tray(trayIcon());
  tray.on('click', createWindow);
  updateTray();
  if (!app.isPackaged) console.log(`[deck] porta ${port} PIN ${server.pin}`);
  loginItem(!!store.getSettings().openAtLogin);
  if (!process.argv.includes('--hidden')) createWindow();
  if (!store.hasSavedDeck()) seedIcons();
});

// Primeira vez: o deck de exemplo ganha os ícones reais dos programas.
async function seedIcons() {
  const d = structuredClone(store.getDeck());
  d.images = d.images || {};
  let n = 0;
  for (const pf of d.profiles) for (const pg of pf.pages) for (const b of pg.buttons) {
    const p = b.action?.type === 'open_app' || b.action?.type === 'open_path' ? b.action.path : null;
    if (!p || b.icon?.startsWith('img:') || !/[\\%]/.test(p)) continue;
    const data = await iconOf(p);
    if (data) { const id = 'i' + (++n) + Date.now().toString(36); d.images[id] = data; b.icon = 'img:' + id; }
  }
  server.setDeck(d);
  server.onDeckEdited();
}
