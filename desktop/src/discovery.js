// Anuncia o PC na rede local como _deck._tcp (o celular acha sozinho).
const { Bonjour } = require('bonjour-service');
const os = require('os');

let bonjour = null;

function publish(port) {
  unpublish();
  try {
    bonjour = new Bonjour();
    bonjour.publish({ name: 'DECK ' + os.hostname(), type: 'deck', protocol: 'tcp', port, txt: { name: os.hostname(), v: '1' } });
  } catch (e) { console.error('mDNS falhou:', e.message); }
}

function unpublish() {
  if (!bonjour) return;
  try { bonjour.unpublishAll(); bonjour.destroy(); } catch {}
  bonjour = null;
}

module.exports = { publish, unpublish };
