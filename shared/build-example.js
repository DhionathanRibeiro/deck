// Gera exemplos/DECK - Exemplo.json: um perfil que mostra o que o DECK faz.
// Importar no PC: menu ⋯ › Importar perfil. Só usa coisas que existem em qualquer Windows.
const fs = require('fs');
const path = require('path');

let n = 0;
const btn = (pos, label, icon, action, extra = {}) =>
  Object.assign({ id: 'x' + (++n), pos, label, icon, color: '#1a1a1d', iconColor: '#f2f2f2', action }, extra);

const profile = {
  id: 'exemplo',
  name: 'Exemplo',
  apps: [],
  pages: [
    {
      id: 'e1', name: 'Dia a dia', cols: 4, rows: 3,
      buttons: [
        btn(0, 'YouTube', 'youtube', { type: 'open_url', url: 'https://www.youtube.com' }),
        btn(1, 'Gmail', 'mail', { type: 'open_url', url: 'https://mail.google.com' }),
        btn(2, 'Downloads', 'download', { type: 'open_path', path: '%USERPROFILE%\\Downloads' }),
        btn(3, 'Calculadora', 'calculator', { type: 'open_app', path: 'calc.exe' }),
        btn(4, 'Recorte', 'crop', { type: 'screenshot', mode: 'snip' }),
        btn(5, 'Área de trabalho', 'monitor', { type: 'window', op: 'show_desktop' }),
        btn(6, 'Copiar', 'copy', { type: 'hotkey', keys: 'ctrl+c' }),
        btn(7, 'Colar', 'clipboard', { type: 'hotkey', keys: 'ctrl+v' }),
        btn(8, 'Assinatura', 'pen-line', { type: 'text', text: 'Abraço,\nSeu nome', mode: 'paste' }),
        btn(9, 'CPU', 'cpu', { type: 'none' }, { widget: 'cpu' }),
        btn(10, 'RAM', 'memory-stick', { type: 'none' }, { widget: 'ram' }),
        btn(11, 'Mais', 'folder-open', { type: 'page', page: 'e2' }, { color: '#2b2b30' }),
      ],
    },
    {
      id: 'e2', name: 'Mais', cols: 4, rows: 3,
      buttons: [
        btn(0, 'Voltar', 'arrow-left', { type: 'back' }, { color: '#2b2b30' }),
        // botão de dois estados: um toque silencia, o outro volta
        btn(1, 'Som ligado', 'volume-2', { type: 'volume', op: 'mute', value: 'on' }, {
          toggle: true, on: false,
          alt: { label: 'Mudo', icon: 'volume-x', color: '#ff8a80', iconColor: '#0b0b0c', action: { type: 'volume', op: 'mute', value: 'off' } },
        }),
        btn(2, 'Spotify −', 'music', { type: 'app_volume', app: 'spotify.exe', op: 'step', value: -10 }),
        btn(3, 'Spotify +', 'music', { type: 'app_volume', app: 'spotify.exe', op: 'step', value: 10 }),
        // macro: abre o Bloco de Notas, espera e digita
        btn(4, 'Nota rápida', 'notebook-pen', {
          type: 'macro', steps: [
            { action: { type: 'open_app', path: 'notepad.exe', focus: false }, delay: 900 },
            { action: { type: 'text', text: 'Anotação:\n', mode: 'paste' }, delay: 0 },
          ],
        }),
        btn(5, 'Explorador', 'folder', { type: 'hotkey', keys: 'win+e' }),
        btn(6, 'Gerenciador', 'activity', { type: 'hotkey', keys: 'ctrl+shift+esc' }),
        btn(7, 'Gravar tela', 'circle', { type: 'screenshot', mode: 'record' }),
        btn(8, 'Relógio', 'clock', { type: 'none' }, { widget: 'clock' }),
        btn(9, 'Data', 'calendar', { type: 'none' }, { widget: 'date' }),
        btn(10, 'Bloquear', 'lock', { type: 'system', op: 'lock' }),
        btn(11, 'Suspender', 'moon', { type: 'system', op: 'sleep' }, { confirm: true }),
      ],
    },
  ],
};

const out = path.join(__dirname, '..', 'exemplos', 'DECK - Exemplo.json');
fs.mkdirSync(path.dirname(out), { recursive: true });
fs.writeFileSync(out, JSON.stringify({ format: 'deck-profile', v: 1, profile, images: {} }, null, 2));
console.log(out);
