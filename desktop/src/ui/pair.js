// Aba "Celular": QR, PIN, aparelhos. E o status no topo.
(() => {
  const $ = (id) => document.getElementById(id);

  function render(i) {
    $('qr').src = i.qr;
    $('addr').textContent = (i.ips[0] || '127.0.0.1') + ':' + i.port;
    $('addr').title = i.ips.join('\n');
    $('pin').textContent = i.pin;
    $('err').hidden = !i.error;
    $('err').textContent = i.error ? 'Servidor parado: ' + i.error : '';

    const online = new Set(i.online.map((o) => o.id));
    $('dot').className = i.error || i.paused ? 'warn' : online.size ? 'on' : '';
    $('statusText').textContent = i.error ? 'erro' : i.paused ? 'pausado'
      : online.size ? (i.online.length === 1 ? i.online[0].device : `${online.size} conectados`) : 'aguardando celular';

    $('list').replaceChildren(...i.devices.map((d) => {
      const li = document.createElement('li');
      const on = online.has(d.id);
      li.innerHTML = '<i></i><span class="name"></span><small></small><button>Remover</button>';
      li.querySelector('i').className = on ? 'on' : '';
      li.querySelector('.name').textContent = d.device;
      li.querySelector('small').textContent = on ? 'conectado' : 'visto ' + new Date(d.lastSeen).toLocaleDateString('pt-BR');
      li.querySelector('button').onclick = () => window.deck.forget(d.id);
      return li;
    }));
    $('empty').hidden = i.devices.length > 0;
  }

  $('regen').onclick = () => window.deck.regenPin();
  window.deck.onInfo(render);
  window.deck.info().then(render);
  window.deck.logo().then((src) => {
    if (!src) return;
    $('logo').src = src; $('logo').hidden = false; $('brandText').hidden = true;
    $('aboutLogo').src = src; $('aboutLogo').hidden = false;
    // abertura: a logo aparece e some suave
    const sp = $('splash');
    $('splashLogo').src = src; sp.hidden = false;
    setTimeout(() => { sp.classList.add('out'); setTimeout(() => { sp.hidden = true; }, 500); }, 750);
  });

  // a barra de título nativa acompanha o tema
  new MutationObserver(() => window.deck.setTheme?.(document.documentElement.dataset.theme))
    .observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });

  // Abas
  document.querySelectorAll('.tabs button').forEach((b) => {
    b.onclick = () => {
      document.querySelectorAll('.tabs button').forEach((x) => x.classList.toggle('on', x === b));
      document.querySelectorAll('.view').forEach((v) => { v.hidden = v.id !== 'tab-' + b.dataset.tab; });
      window.dispatchEvent(new Event('resize'));
    };
  });
})();
