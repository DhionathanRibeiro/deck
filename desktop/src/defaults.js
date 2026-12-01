// Deck inicial para ver funcionando de cara (com os apps que já estão instalados no PC).
let n = 0;
const btn = (pos, label, icon, action, extra = {}) =>
  Object.assign({ id: 'b' + (++n), pos, label, icon, color: '#1a1a1d', iconColor: '#f2f2f2', action }, extra);

function defaultDeck() {
  n = 0;
  return {
    v: 1,
    profile: 'geral',
    profiles: [{
      id: 'geral',
      name: 'Geral',
      apps: [],
      pages: [
        {
          id: 'p1', name: 'Início', cols: 4, rows: 3,
          buttons: [
            btn(0, 'Chrome', 'globe', { type: 'open_app', path: 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe' }),
            btn(1, 'Projetos', 'folder', { type: 'open_path', path: '%USERPROFILE%\\Videos' }),
            btn(2, 'Lightroom', 'aperture', { type: 'open_app', path: 'C:\\Program Files\\Adobe\\Adobe Lightroom CC\\lightroom.exe' }),
            btn(3, 'CapCut', 'scissors', { type: 'open_app', path: '%LOCALAPPDATA%\\CapCut\\Apps\\CapCut.exe' }),
            btn(4, 'OBS', 'radio', { type: 'open_app', path: 'C:\\Program Files\\obs-studio\\bin\\64bit\\obs64.exe' }),
            btn(5, 'Spotify', 'music', { type: 'open_app', path: '%APPDATA%\\Spotify\\Spotify.exe' }),
            // mídia e volume ficam na barra de cima do celular, não precisam de botão
            btn(6, 'Recorte', 'crop', { type: 'screenshot', mode: 'snip' }),
            btn(7, 'Área de trabalho', 'monitor', { type: 'window', op: 'show_desktop' }),
            btn(8, 'Copiar', 'copy', { type: 'hotkey', keys: 'ctrl+c' }),
            btn(9, 'Colar', 'clipboard', { type: 'hotkey', keys: 'ctrl+v' }),
            btn(10, 'CPU', 'cpu', { type: 'none' }, { widget: 'cpu' }),
            btn(11, 'Sistema', 'folder-open', { type: 'page', page: 'p2' }),
          ],
        },
        {
          id: 'p2', name: 'Sistema', cols: 4, rows: 3,
          buttons: [
            btn(0, 'Voltar', 'arrow-left', { type: 'back' }),
            btn(1, 'Calculadora', 'calculator', { type: 'open_app', path: 'calc.exe' }),
            btn(2, 'RAM', 'memory-stick', { type: 'none' }, { widget: 'ram' }),
            btn(3, 'Bloquear', 'lock', { type: 'system', op: 'lock' }),
            btn(4, 'Gerenciador', 'activity', { type: 'hotkey', keys: 'ctrl+shift+esc' }),
            btn(5, 'Print', 'camera', { type: 'screenshot', mode: 'file' }),
            btn(6, 'Gravar tela', 'circle', { type: 'screenshot', mode: 'record' }),
            btn(7, 'Minimizar tudo', 'minimize', { type: 'window', op: 'minimize_all' }),
            btn(8, 'Explorador', 'folder', { type: 'hotkey', keys: 'win+e' }),
            btn(9, 'Suspender', 'moon', { type: 'system', op: 'sleep' }, { confirm: true }),
            btn(10, 'Reiniciar', 'rotate-cw', { type: 'system', op: 'restart' }, { confirm: true }),
            btn(11, 'Desligar', 'power', { type: 'system', op: 'shutdown' }, { confirm: true }),
          ],
        },
      ],
    }],
  };
}

module.exports = { defaultDeck };
