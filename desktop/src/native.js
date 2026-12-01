// Fala com o deck-native.exe (um processo só, aberto o tempo todo, para o toque ser instantâneo).
const { spawn } = require('child_process');
const path = require('path');
const fs = require('fs');

const exePath = () => [
  path.join(process.resourcesPath || '', 'deck-native.exe'),
  path.join(__dirname, '..', 'native', 'deck-native.exe'),
].find((p) => fs.existsSync(p));

let child = null;
let seq = 0;
let buf = '';
const pending = new Map();

function ensure() {
  if (child) return child;
  const exe = exePath();
  if (!exe) throw new Error('deck-native.exe não encontrado (rode npm run native)');
  child = spawn(exe, [], { stdio: ['pipe', 'pipe', 'ignore'], windowsHide: true });
  child.stdout.setEncoding('utf8');
  child.stdout.on('data', (d) => {
    buf += d;
    let i;
    while ((i = buf.indexOf('\n')) >= 0) {
      const line = buf.slice(0, i).replace(/\r$/, ''); buf = buf.slice(i + 1);
      const [id, st, ...rest] = line.split('\t');
      const p = pending.get(id); if (!p) continue;
      pending.delete(id); clearTimeout(p.t);
      st === 'ok' ? p.resolve(rest.join('\t')) : p.reject(new Error(rest.join('\t') || 'falhou'));
    }
  });
  child.on('exit', () => {
    child = null; buf = '';
    for (const p of pending.values()) { clearTimeout(p.t); p.reject(new Error('ajudante nativo fechou')); }
    pending.clear();
  });
  return child;
}

function call(cmd, ...args) {
  return new Promise((resolve, reject) => {
    let c;
    try { c = ensure(); } catch (e) { return reject(e); }
    const id = String(++seq);
    const t = setTimeout(() => { pending.delete(id); reject(new Error('o PC demorou a responder')); }, 8000);
    pending.set(id, { resolve, reject, t });
    c.stdin.write([id, cmd, ...args.map((a) => String(a ?? '').replace(/[\t\r\n]/g, ' '))].join('\t') + '\n');
  });
}

function stop() { if (child) { child.kill(); child = null; } }

module.exports = { call, stop, warm: () => { try { ensure(); } catch {} } };
