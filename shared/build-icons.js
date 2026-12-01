// Gera shared/icons.json a partir do Lucide (ISC): cada ícone vira uma lista de caminhos SVG
// (traço, viewBox 24×24), já que o celular só desenha <path>. Copia para o PC e para o APK.
// Rodar: node shared/build-icons.js   (precisa do lucide-static em desktop/node_modules)
const fs = require('fs');
const path = require('path');

const root = path.join(__dirname, '..');
const lucide = path.join(root, 'desktop', 'node_modules', 'lucide-static');
const nodes = require(path.join(lucide, 'icon-nodes.json'));
const tags = require(path.join(lucide, 'tags.json'));

const n = (v) => Number(v) || 0;
const fmt = (v) => +n(v).toFixed(3);

function arcPath(cx, cy, rx, ry) {
  // elipse inteira em dois arcos
  return `M${fmt(cx - rx)} ${fmt(cy)}a${fmt(rx)} ${fmt(ry)} 0 1 0 ${fmt(rx * 2)} 0a${fmt(rx)} ${fmt(ry)} 0 1 0 ${fmt(-rx * 2)} 0z`;
}

function toPath([tag, a]) {
  switch (tag) {
    case 'path': return a.d;
    case 'circle': return arcPath(n(a.cx), n(a.cy), n(a.r), n(a.r));
    case 'ellipse': return arcPath(n(a.cx), n(a.cy), n(a.rx), n(a.ry));
    case 'line': return `M${a.x1} ${a.y1}L${a.x2} ${a.y2}`;
    case 'polyline':
    case 'polygon': {
      const p = String(a.points).trim().split(/[\s,]+/).map(Number);
      let d = `M${p[0]} ${p[1]}`;
      for (let i = 2; i < p.length; i += 2) d += `L${p[i]} ${p[i + 1]}`;
      return tag === 'polygon' ? d + 'z' : d;
    }
    case 'rect': {
      const x = n(a.x), y = n(a.y), w = n(a.width), h = n(a.height);
      let rx = Math.min(n(a.rx ?? a.ry), w / 2), ry = Math.min(n(a.ry ?? a.rx), h / 2);
      if (!rx && !ry) return `M${x} ${y}h${w}v${h}h${-w}z`;
      return `M${fmt(x + rx)} ${y}h${fmt(w - 2 * rx)}a${rx} ${ry} 0 0 1 ${rx} ${ry}v${fmt(h - 2 * ry)}a${rx} ${ry} 0 0 1 ${-rx} ${ry}`
        + `h${fmt(-(w - 2 * rx))}a${rx} ${ry} 0 0 1 ${-rx} ${-ry}v${fmt(-(h - 2 * ry))}a${rx} ${ry} 0 0 1 ${rx} ${-ry}z`;
    }
    default: throw new Error('elemento não suportado: ' + tag);
  }
}

// Palavras em português para a busca dos ícones mais usados num deck
const PT = {
  play: 'tocar reproduzir', pause: 'pausar', 'skip-forward': 'próxima avançar', 'skip-back': 'anterior voltar',
  'volume-2': 'volume som alto', 'volume-1': 'volume som baixo', 'volume-x': 'mudo silenciar', mic: 'microfone',
  'mic-off': 'microfone mudo', camera: 'câmera foto print', video: 'vídeo filmar', film: 'filme vídeo edição',
  clapperboard: 'claquete filme cena', aperture: 'abertura foto lente', image: 'imagem foto', folder: 'pasta',
  'folder-open': 'pasta aberta', file: 'arquivo', globe: 'site navegador internet', lock: 'bloquear cadeado',
  power: 'desligar energia', 'rotate-cw': 'reiniciar', moon: 'suspender dormir noite', sun: 'brilho dia',
  monitor: 'tela monitor', calculator: 'calculadora', music: 'música', radio: 'ao vivo transmissão obs',
  scissors: 'cortar tesoura', copy: 'copiar', clipboard: 'colar área de transferência', keyboard: 'teclado atalho',
  type: 'texto digitar', terminal: 'terminal comando script', 'arrow-left': 'voltar', home: 'início casa',
  settings: 'configurações', mail: 'email e-mail', 'message-circle': 'mensagem chat', circle: 'gravar círculo',
  crop: 'recortar', minimize: 'minimizar', 'layout-grid': 'grade', download: 'downloads baixar', upload: 'enviar',
  zap: 'raio rápido macro', star: 'favorito estrela', heart: 'coração', palette: 'cores paleta', brush: 'pincel',
  'pen-tool': 'caneta vetor', layers: 'camadas', 'sliders-horizontal': 'ajustes', timer: 'cronômetro',
  clock: 'relógio hora', calendar: 'calendário data', cpu: 'processador cpu', 'memory-stick': 'memória ram',
};

const icons = {};
for (const [name, list] of Object.entries(nodes)) {
  try { icons[name] = list.map(toPath); } catch (e) { console.warn(name, e.message); }
}
const search = {};
for (const name of Object.keys(icons)) search[name] = [PT[name] || '', ...(tags[name] || [])].join(' ').trim();

const out = { source: 'lucide-static 0.460.0 (ISC)', icons };
fs.writeFileSync(path.join(__dirname, 'icons.json'), JSON.stringify(out));
fs.writeFileSync(path.join(root, 'desktop', 'src', 'ui', 'icons.js'),
  '// gerado por shared/build-icons.js\nwindow.ICONS=' + JSON.stringify(icons) + ';\nwindow.ICON_TAGS=' + JSON.stringify(search) + ';\n');
const assets = path.join(root, 'android', 'app', 'src', 'main', 'assets');
fs.mkdirSync(assets, { recursive: true });
fs.writeFileSync(path.join(assets, 'icons.json'), JSON.stringify(icons));
console.log(Object.keys(icons).length, 'ícones');
