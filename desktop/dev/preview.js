// Abre o editor do DECK no navegador, com um window.deck falso no lugar do Electron.
// Só para testar a interface: node dev/preview.js  →  http://localhost:5321
const http = require('http');
const fs = require('fs');
const path = require('path');

const UI = path.join(__dirname, '..', 'src', 'ui');
const PORT = 5321;
const types = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.png': 'image/png' };

http.createServer((req, res) => {
  let url = decodeURIComponent(req.url.split('?')[0]);
  if (url === '/') url = '/index.html';
  const file = url === '/mock.js' ? path.join(__dirname, 'mock.js') : path.join(UI, path.normalize(url));
  if (!file.startsWith(UI) && !file.endsWith('mock.js')) { res.writeHead(403); return res.end(); }
  fs.readFile(file, (err, data) => {
    if (err) { res.writeHead(404); return res.end(); }
    if (file.endsWith('index.html')) data = String(data).replace('<script src="schema.js">', '<script src="mock.js"></script>\n  <script src="schema.js">');
    res.writeHead(200, { 'Content-Type': types[path.extname(file)] || 'application/octet-stream' });
    res.end(data);
  });
}).listen(PORT, '127.0.0.1', () => console.log('preview do editor em http://localhost:' + PORT));
