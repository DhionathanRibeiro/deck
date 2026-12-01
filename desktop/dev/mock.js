// window.deck falso para o preview do editor no navegador (dev/preview.js).
(() => {
  const ICON = 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==';
  const b = (id, pos, label, action) => ({ id, pos, label, icon: '', color: '#1a1a1d', iconColor: '#f2f2f2', action });
  window.deck = {
    info: async () => ({ pin: '123456', port: 7531, ips: ['192.168.0.10'], name: 'PC', error: null, paused: false, online: [], devices: [], qr: '' }),
    logo: async () => null, regenPin: async () => {}, forget: async () => {}, onInfo: () => {},
    getDeck: async () => ({
      v: 1, profile: 'geral', images: {},
      profiles: [{ id: 'geral', name: 'Geral', apps: [], pages: [
        { id: 'p1', name: 'Início', cols: 4, rows: 3, buttons: [
          b('b1', 0, 'Chrome', { type: 'open_app', path: 'C:\\chrome.exe' }),
          b('b2', 1, 'Play', { type: 'media', key: 'playpause' }),
          b('b3', 5, 'Sistema', { type: 'page', page: 'p2' }),
        ] },
        { id: 'p2', name: 'Sistema', cols: 4, rows: 3, buttons: [b('b4', 0, 'Voltar', { type: 'back' })] },
      ] }],
    }),
    setDeck: async (d) => { window.__saved = JSON.parse(JSON.stringify(d)); },
    onDeck: () => {},
    inspectFile: async (p) => ({ label: 'App', action: { type: 'open_app', path: p, args: '' }, icon: ICON }),
    pathOf: (f) => 'C:\\x\\' + (f.name || 'App.exe'),
    iconFromPath: async () => ICON, uploadIcon: async () => ICON,
    pickFile: async () => 'C:\\Program Files\\obs-studio\\bin\\64bit\\obs64.exe', pickFolder: async () => 'C:\\Videos',
    exportProfile: async () => true, importProfile: async () => null,
    getSettings: async () => ({ autoProfiles: true }), setSettings: async (p) => p,
    runningApps: async () => [{ name: 'Photoshop', exe: 'Photoshop.exe', path: 'C:\\PS\\Photoshop.exe' }, { name: 'obs64', exe: 'obs64.exe', path: 'C:\\obs\\obs64.exe' }],
  };
})();
