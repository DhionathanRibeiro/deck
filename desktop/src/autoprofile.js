// Perfil automático: olha qual app está em foco no PC e ativa o perfil ligado a ele.
// Ex.: abriu o Premiere → o celular troca para o perfil "Edição". Saiu dele → volta ao perfil de casa.
const path = require('path');
const store = require('./store');
const native = require('./native');

// Janelas que não devem tirar o perfil atual (área de trabalho, menu Iniciar, o próprio DECK…)
const IGNORE = new Set(['explorer', 'searchhost', 'startmenuexperiencehost', 'shellexperiencehost', 'lockapp',
  'applicationframehost', 'textinputhost', 'electron', 'deck', 'taskmgr', 'systemsettings', '']);

const exeName = (p) => path.basename(String(p || ''), path.extname(String(p || ''))).toLowerCase();

function start(server) {
  let last = null;
  let busy = false;
  setInterval(async () => {
    if (busy || !server.online() || store.getSettings().autoProfiles === false) return;
    const deck = store.getDeck();
    const watched = deck.profiles.filter((p) => (p.apps || []).length);
    if (!watched.length) { if (server.active) server.setActive(null); return; }
    busy = true;
    try {
      const fg = exeName(await native.call('fg'));
      if (fg === last) return;
      last = fg;
      const hit = watched.find((p) => p.apps.some((a) => exeName(a) === fg));
      if (hit) server.setActive(hit.id);
      else if (!IGNORE.has(fg) && server.active && watched.some((p) => p.id === server.active)) server.setActive(null);
    } catch { /* app em foco protegido (admin): ignora */ } finally { busy = false; }
  }, 700);
}

module.exports = { start, exeName };
