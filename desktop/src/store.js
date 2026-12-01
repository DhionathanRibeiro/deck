// Guarda o deck e os aparelhos pareados em %APPDATA%\DECK
const fs = require('fs');
const path = require('path');
const { app } = require('electron');
const { defaultDeck } = require('./defaults');

const dir = () => app.getPath('userData');
const file = (n) => path.join(dir(), n);

function readJson(name, fallback) {
  try { return JSON.parse(fs.readFileSync(file(name), 'utf8')); } catch { return fallback; }
}

function writeJson(name, data) {
  fs.mkdirSync(dir(), { recursive: true });
  const tmp = file(name + '.tmp');
  fs.writeFileSync(tmp, JSON.stringify(data, null, 2));
  fs.renameSync(tmp, file(name));
}

let deck = null;
let devices = null;
let settings = null;

module.exports = {
  hasSavedDeck() { return !!deck || fs.existsSync(file('deck.json')); },
  getDeck() { return deck || (deck = readJson('deck.json', null) || defaultDeck()); },
  setDeck(d) { deck = d; writeJson('deck.json', d); },

  getDevices() { return devices || (devices = readJson('devices.json', [])); },
  setDevices(list) { devices = list; writeJson('devices.json', list); },

  getSettings() {
    return settings || (settings = Object.assign({ port: 7531, openAtLogin: true, paused: false }, readJson('settings.json', {})));
  },
  setSettings(patch) { settings = Object.assign(this.getSettings(), patch); writeJson('settings.json', settings); },
};
