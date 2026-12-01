const { contextBridge, ipcRenderer, webUtils } = require('electron');

contextBridge.exposeInMainWorld('deck', {
  info: () => ipcRenderer.invoke('info'),
  logo: () => ipcRenderer.invoke('logo'),
  regenPin: () => ipcRenderer.invoke('regen-pin'),
  forget: (id) => ipcRenderer.invoke('forget', id),
  onInfo: (cb) => ipcRenderer.on('info', (_e, i) => cb(i)),

  setTheme: (t) => ipcRenderer.send('theme', t),
  getSettings: () => ipcRenderer.invoke('settings:get'),
  setSettings: (p) => ipcRenderer.invoke('settings:set', p),
  runningApps: () => ipcRenderer.invoke('apps:running'),
  getDeck: () => ipcRenderer.invoke('deck:get'),
  setDeck: (d) => ipcRenderer.invoke('deck:set', d),
  onDeck: (cb) => ipcRenderer.on('deck', (_e, d) => cb(d)),
  inspectFile: (p) => ipcRenderer.invoke('file:inspect', p),
  pathOf: (file) => webUtils.getPathForFile(file),
  iconFromPath: (p) => ipcRenderer.invoke('icon:fromPath', p),
  uploadIcon: () => ipcRenderer.invoke('icon:upload'),
  pickFile: (filters) => ipcRenderer.invoke('dialog:file', filters),
  pickFolder: () => ipcRenderer.invoke('dialog:folder'),
  exportProfile: (id) => ipcRenderer.invoke('profile:export', id),
  importProfile: () => ipcRenderer.invoke('profile:import'),
});
