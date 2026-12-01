// Tipos de ação que o editor oferece, com os campos de cada um.
// kind: text | textarea | number | bool | select | file | folder | path | hotkey | page
window.ACTIONS = [
  { type: 'open_app', name: 'Abrir programa', hint: '.exe, atalho ou app da Store', group: 'Abrir',
    fields: [
      { k: 'path', label: 'Programa', kind: 'file', filters: [{ name: 'Programas', extensions: ['exe', 'lnk', 'bat', 'cmd'] }] },
      { k: 'args', label: 'Argumentos', kind: 'text', placeholder: 'opcional' },
      { k: 'focus', label: 'Se já estiver aberto, trazer para frente', kind: 'bool', def: true },
    ] },
  { type: 'open_path', name: 'Abrir pasta ou arquivo', group: 'Abrir',
    fields: [{ k: 'path', label: 'Caminho', kind: 'path' }] },
  { type: 'open_url', name: 'Abrir site', group: 'Abrir',
    fields: [
      { k: 'url', label: 'Endereço', kind: 'text', placeholder: 'https://' },
      { k: 'browser', label: 'Navegador', kind: 'file', placeholder: 'padrão do Windows', filters: [{ name: 'Programas', extensions: ['exe'] }] },
    ] },
  { type: 'hotkey', name: 'Atalho de teclado', hint: 'Ctrl+Shift+S, Alt+Tab, Win+D…', group: 'Teclado',
    fields: [{ k: 'keys', label: 'Atalho', kind: 'hotkey' }] },
  { type: 'text', name: 'Digitar texto', hint: 'frases, e-mails, links, legendas', group: 'Teclado',
    fields: [
      { k: 'text', label: 'Texto', kind: 'textarea' },
      { k: 'mode', label: 'Como', kind: 'select', def: 'paste', options: [['paste', 'Colar (rápido)'], ['type', 'Digitar letra por letra']] },
      { k: 'enter', label: 'Apertar Enter no final', kind: 'bool' },
    ] },
  { type: 'media', name: 'Mídia', hint: 'play/pause, próxima, anterior', group: 'Som',
    fields: [{ k: 'key', label: 'Tecla', kind: 'select', def: 'playpause', options: [['playpause', 'Play / Pause'], ['next', 'Próxima'], ['prev', 'Anterior'], ['stop', 'Parar'], ['mute', 'Mudo']] }] },
  { type: 'volume', name: 'Volume geral', group: 'Som',
    fields: [
      { k: 'op', label: 'Ação', kind: 'select', def: 'step', options: [['step', 'Aumentar / diminuir'], ['set', 'Definir em'], ['mute', 'Mudo']] },
      { k: 'value', label: 'Valor (%)', kind: 'number', def: 5, when: (a) => a.op !== 'mute' },
    ] },
  { type: 'app_volume', name: 'Volume de um app', hint: 'Spotify, Chrome, Discord…', group: 'Som',
    fields: [
      { k: 'app', label: 'App (nome do .exe)', kind: 'text', placeholder: 'spotify.exe' },
      { k: 'op', label: 'Ação', kind: 'select', def: 'step', options: [['step', 'Aumentar / diminuir'], ['set', 'Definir em'], ['mute', 'Mudo']] },
      { k: 'value', label: 'Valor (%)', kind: 'number', def: 10, when: (a) => a.op !== 'mute' },
    ] },
  { type: 'brightness', name: 'Brilho da tela', group: 'Sistema',
    fields: [
      { k: 'op', label: 'Ação', kind: 'select', def: 'step', options: [['step', 'Aumentar / diminuir'], ['set', 'Definir em']] },
      { k: 'value', label: 'Valor (%)', kind: 'number', def: 10 },
    ] },
  { type: 'system', name: 'Energia e bloqueio', hint: 'bloquear, suspender, desligar', group: 'Sistema',
    fields: [{ k: 'op', label: 'Ação', kind: 'select', def: 'lock', options: [['lock', 'Bloquear'], ['sleep', 'Suspender'], ['restart', 'Reiniciar'], ['shutdown', 'Desligar'], ['logoff', 'Sair da conta']] }] },
  { type: 'screenshot', name: 'Print / gravação de tela', group: 'Sistema',
    fields: [{ k: 'mode', label: 'Modo', kind: 'select', def: 'snip', options: [['snip', 'Recortar área'], ['file', 'Salvar print da tela'], ['record', 'Gravar tela (Game Bar)']] }] },
  { type: 'window', name: 'Janelas', hint: 'minimizar tudo, trazer app para frente', group: 'Sistema',
    fields: [
      { k: 'op', label: 'Ação', kind: 'select', def: 'minimize_all', options: [['minimize_all', 'Minimizar tudo'], ['show_desktop', 'Mostrar área de trabalho'], ['switch', 'Alternar (Alt+Tab)'], ['focus', 'Trazer app para frente']] },
      { k: 'app', label: 'App', kind: 'file', when: (a) => a.op === 'focus', filters: [{ name: 'Programas', extensions: ['exe'] }] },
    ] },
  { type: 'script', name: 'Executar script', hint: '.bat, .ps1, .py', group: 'Avançado',
    fields: [
      { k: 'path', label: 'Script', kind: 'file', filters: [{ name: 'Scripts', extensions: ['bat', 'cmd', 'ps1', 'py', 'pyw', 'exe'] }] },
      { k: 'args', label: 'Argumentos', kind: 'text', placeholder: 'opcional' },
      { k: 'hidden', label: 'Rodar sem janela', kind: 'bool', def: true },
    ] },
  { type: 'command', name: 'Comando de terminal', group: 'Avançado',
    fields: [
      { k: 'cmd', label: 'Comando', kind: 'textarea', placeholder: 'ex.: ipconfig /flushdns' },
      { k: 'hidden', label: 'Rodar sem janela', kind: 'bool', def: true },
    ] },
  { type: 'macro', name: 'Macro', hint: 'várias ações em sequência, com pausas', group: 'Avançado',
    fields: [{ k: 'steps', label: 'Passos', kind: 'steps' }] },
  { type: 'profile', name: 'Trocar de perfil', hint: 'muda o deck do celular', group: 'Deck',
    fields: [{ k: 'profile', label: 'Perfil', kind: 'profile' }] },
  { type: 'none', name: 'Nenhuma ação', hint: 'o botão não faz nada', group: 'Deck', fields: [] },
  { type: 'page', name: 'Abrir página', hint: 'pasta de botões', group: 'Deck',
    fields: [{ k: 'page', label: 'Página', kind: 'page' }] },
  { type: 'back', name: 'Voltar', hint: 'volta para a página anterior', group: 'Deck', fields: [] },
  // Widgets: botão que mostra um valor ao vivo (a ação fica "nenhuma", dá para trocar depois)
  { type: 'none', widget: 'clock', name: 'Relógio', hint: 'hora ao vivo', group: 'Widgets', fields: [] },
  { type: 'none', widget: 'date', name: 'Data', hint: 'dia da semana e dia', group: 'Widgets', fields: [] },
  { type: 'none', widget: 'cpu', name: 'Uso da CPU', hint: '% do processador do PC', group: 'Widgets', fields: [] },
  { type: 'none', widget: 'ram', name: 'Uso da memória', hint: '% da RAM do PC', group: 'Widgets', fields: [] },
];

window.ACTION_BY_TYPE = Object.fromEntries(window.ACTIONS.filter((a) => !a.widget).map((a) => [a.type, a]));

// Ações que devem pedir confirmação por padrão
window.NEEDS_CONFIRM = (a) => a && a.type === 'system' && a.op !== 'lock';

// Ícone sugerido para cada ação (biblioteca Lucide)
window.ICON_FOR = (a) => {
  if (!a) return '';
  switch (a.type) {
    case 'open_app': return 'app-window';
    case 'open_path': return 'folder';
    case 'open_url': return 'globe';
    case 'hotkey': return 'keyboard';
    case 'text': return 'type';
    case 'media': return { playpause: 'play', next: 'skip-forward', prev: 'skip-back', stop: 'square', mute: 'volume-x' }[a.key] || 'play';
    case 'volume': return a.op === 'mute' ? 'volume-x' : Number(a.value) < 0 ? 'volume-1' : 'volume-2';
    case 'app_volume': return a.op === 'mute' ? 'volume-x' : 'sliders-horizontal';
    case 'brightness': return Number(a.value) < 0 && a.op !== 'set' ? 'sun-dim' : 'sun';
    case 'system': return { lock: 'lock', sleep: 'moon', restart: 'rotate-cw', shutdown: 'power', logoff: 'log-out' }[a.op] || 'power';
    case 'screenshot': return { snip: 'crop', file: 'camera', record: 'circle-dot' }[a.mode] || 'camera';
    case 'window': return { minimize_all: 'minimize-2', show_desktop: 'monitor', switch: 'layers', focus: 'app-window' }[a.op] || 'app-window';
    case 'script': case 'command': return 'terminal';
    case 'macro': return 'zap';
    case 'profile': return 'layout-grid';
    case 'none': return 'circle';
    case 'page': return 'folder-open';
    case 'back': return 'arrow-left';
    default: return '';
  }
};

window.SWATCHES =['#1a1a1d', '#2b2b30', '#f4f4f5', '#7c9cff', '#5fd39a', '#e6b450', '#ff8a80', '#b48cff'];
