// Editor do deck: grade com arrastar e soltar, painel de propriedades, busca de ações, desfazer.
(() => {
  const api = window.deck;
  const $ = (id) => document.getElementById(id);
  const uid = (p = 'b') => p + Math.random().toString(36).slice(2, 9);
  const esc = (s) => String(s ?? '').replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

  let deck = null;
  let pageId = null;
  let selected = null;            // id do botão selecionado
  let editAlt = false;            // editando o estado 2 de um botão alternável
  let clip = null;                // botão copiado
  const undo = [];
  const redo = [];

  // ---------- Estado ----------
  const profile = () => deck.profiles.find((p) => p.id === deck.profile) || deck.profiles[0];
  const page = () => { const pf = profile(); return pf.pages.find((p) => p.id === pageId) || pf.pages[0]; };
  const button = (id = selected) => page().buttons.find((b) => b.id === id) || null;

  function snapshot() { undo.push(JSON.stringify(deck)); if (undo.length > 80) undo.shift(); redo.length = 0; }
  function commit(fn, opts = {}) { snapshot(); fn(); save(); render(opts); }

  let saveTimer = null;
  function save() {
    clearTimeout(saveTimer);
    saveTimer = setTimeout(() => {
      // Remove imagens que nenhum botão usa mais
      const used = new Set();
      for (const pf of deck.profiles) for (const pg of pf.pages) for (const b of pg.buttons) if (/^img:/.test(b.icon || '')) used.add(b.icon.slice(4));
      for (const k of Object.keys(deck.images || {})) if (!used.has(k)) delete deck.images[k];
      api.setDeck(deck);
    }, 200);
  }

  function undoDo(from, to) {
    if (!from.length) return;
    to.push(JSON.stringify(deck));
    deck = JSON.parse(from.pop());
    if (!button()) selected = null;
    save(); render();
  }

  // ---------- Utilidades de botão ----------
  const lightBg = (hex) => {
    const m = /^#?([0-9a-f]{6})$/i.exec(hex || ''); if (!m) return false;
    const n = parseInt(m[1], 16), r = n >> 16, g = (n >> 8) & 255, b = n & 255;
    return (0.299 * r + 0.587 * g + 0.114 * b) / 255 > 0.62;
  };

  const svgIcon = (name) => ICONS[name]
    ? `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round">${ICONS[name].map((d) => `<path d="${d}"/>`).join('')}</svg>`
    : '';

  function glyphHtml(b) {
    const ic = b.icon || '';
    if (ic.startsWith('img:') && deck.images?.[ic.slice(4)]) return `<img src="data:image/png;base64,${deck.images[ic.slice(4)]}" alt="">`;
    if (ic.startsWith('emoji:')) return esc(ic.slice(6));
    if (ICONS[ic]) return svgIcon(ic);
    return esc((b.label || '?').trim().charAt(0).toUpperCase());
  }

  // No tema claro, o cinza-escuro padrão dos botões vira branco (as outras cores ficam como estão).
  const DEFAULT_TILE = '#1a1a1d';
  function tileColors(b) {
    if (document.documentElement.dataset.theme === 'light' && (b.color || '').toLowerCase() === DEFAULT_TILE) return ['#ffffff', '#18181b'];
    return [b.color, b.iconColor];
  }

  // botão de dois estados: no estado 2 mostra a "cara" do estado 2
  const faceOf = (b, alt = b.toggle && b.on) => (alt && b.alt ? { ...b, ...b.alt } : b);

  // widgets: o texto que aparece no lugar do ícone (no celular atualiza ao vivo)
  function widgetHtml(w) {
    const now = new Date();
    const t = w === 'clock' ? now.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' })
      : w === 'date' ? now.toLocaleDateString('pt-BR', { weekday: 'short', day: '2-digit' }).replace('.', '')
      : w === 'cpu' || w === 'ram' ? '–%' : '';   // o valor real aparece no celular
    return `<div class="widget">${esc(t)}</div>`;
  }

  function tileHtml(b, alt) {
    const f = faceOf(b, alt);
    const [bg, fg] = tileColors(f);
    const inner = b.widget ? widgetHtml(b.widget) : `<div class="glyph">${glyphHtml(f)}</div>`;
    return `<div class="tile${b.toggle ? ' toggle' : ''}" style="background:${esc(bg)};color:${esc(fg)}">
      ${inner}${f.label ? `<div class="lbl">${esc(f.label)}</div>` : ''}</div>`;
  }

  // troca o ícone junto com a ação, se o ícone atual ainda for o sugerido (ou vazio)
  function followIcon(b, oldAction) {
    if (!b.icon || b.icon === ICON_FOR(oldAction)) b.icon = ICON_FOR(b.action) || b.icon;
  }

  function newButton(pos, action, extra = {}) {
    const def = ACTION_BY_TYPE[action.type];
    const a = { type: action.type };
    for (const f of def?.fields || []) if (f.def !== undefined) a[f.k] = f.def;
    Object.assign(a, action);
    return Object.assign({
      id: uid(), pos, label: def ? def.name : '', icon: ICON_FOR(a), color: '#1a1a1d', iconColor: '#f2f2f2', action: a,
      ...(NEEDS_CONFIRM(a) ? { confirm: true } : {}),
    }, extra);
  }

  const freeSlots = (pg) => {
    const used = new Set(pg.buttons.map((b) => b.pos));
    const out = []; for (let i = 0; i < pg.cols * pg.rows; i++) if (!used.has(i)) out.push(i);
    return out;
  };

  function addImage(base64) {
    if (!base64) return null;
    deck.images = deck.images || {};
    const id = uid('i');
    deck.images[id] = base64;
    return 'img:' + id;
  }

  // ---------- Render ----------
  function render(opts = {}) {
    renderToolbar();
    renderGrid();
    if (!opts.keepInspector) renderInspector();
  }

  function renderToolbar() {
    const pf = profile();
    $('profile').innerHTML = deck.profiles.map((p) => `<option value="${esc(p.id)}">${esc(p.name)}${p.apps?.length ? ' · auto' : ''}</option>`).join('')
      + '<option value="__new">+ Novo perfil</option>';
    $('profile').value = pf.id;
    const pg = page(); pageId = pg.id;
    $('pages').replaceChildren(...pf.pages.map((p) => {
      const el = document.createElement('button');
      el.className = 'pill' + (p.id === pg.id ? ' on' : '');
      el.textContent = p.name;
      el.onclick = () => { pageId = p.id; selected = null; render(); };
      el.ondblclick = () => renamePageInline(el, p);
      el.oncontextmenu = (e) => { e.preventDefault(); pageId = p.id; render(); pageMenu(e.clientX, e.clientY); };
      // soltar um botão numa aba move para aquela página
      el.ondragover = (e) => { if (e.dataTransfer.types.includes('deck/button') && p.id !== pg.id) { e.preventDefault(); el.classList.add('drop'); } };
      el.ondragleave = () => el.classList.remove('drop');
      el.ondrop = (e) => {
        el.classList.remove('drop');
        const id = e.dataTransfer.getData('deck/button'); if (!id) return;
        const free = freeSlots(p); if (!free.length) return toast('Essa página está cheia');
        commit(() => { const b = button(id); pg.buttons.splice(pg.buttons.indexOf(b), 1); b.pos = free[0]; p.buttons.push(b); selected = null; });
      };
      return el;
    }));
    $('gridSize').value = `${pg.cols}x${pg.rows}`;
    if (![...$('gridSize').options].some((o) => o.value === $('gridSize').value)) {
      $('gridSize').insertAdjacentHTML('beforeend', `<option value="${pg.cols}x${pg.rows}">${pg.cols} × ${pg.rows}</option>`);
      $('gridSize').value = `${pg.cols}x${pg.rows}`;
    }
  }

  function layoutGrid() {
    const pg = page();
    const st = $('stage');
    const gap = 14;
    const W = st.clientWidth - 64, H = st.clientHeight - 80;
    const cell = Math.max(48, Math.min(132, (W - gap * (pg.cols - 1)) / pg.cols, (H - gap * (pg.rows - 1)) / pg.rows));
    const g = $('grid');
    g.style.setProperty('--cell', cell + 'px');
    g.style.setProperty('--gap', gap + 'px');
    g.style.gridTemplateColumns = `repeat(${pg.cols}, ${cell}px)`;
  }

  function renderGrid() {
    const pg = page();
    layoutGrid();
    const byPos = new Map(pg.buttons.map((b) => [b.pos, b]));
    const cells = [];
    for (let pos = 0; pos < pg.cols * pg.rows; pos++) {
      const b = byPos.get(pos);
      const c = document.createElement('div');
      c.className = 'cell' + (b ? '' : ' empty');
      c.dataset.pos = pos;
      if (b) {
        c.innerHTML = tileHtml(b);
        const t = c.firstElementChild;
        if (b.id === selected) t.classList.add('sel');
        t.draggable = true;
        t.onclick = (e) => { e.stopPropagation(); if (selected !== b.id) editAlt = false; selected = b.id; renderGrid(); renderInspector(); };
        t.oncontextmenu = (e) => { e.preventDefault(); selected = b.id; renderGrid(); renderInspector(); buttonMenu(e.clientX, e.clientY); };
        t.ondragstart = (e) => { e.dataTransfer.setData('deck/button', b.id); e.dataTransfer.effectAllowed = 'move'; requestAnimationFrame(() => t.classList.add('dragging')); };
        t.ondragend = () => t.classList.remove('dragging');
      } else {
        c.textContent = '+';
        c.onclick = (e) => { e.stopPropagation(); createAt(pos); };
        c.oncontextmenu = (e) => { e.preventDefault(); if (clip) menu(e.clientX, e.clientY, [['Colar', () => paste(pos), 'Ctrl+V']]); };
      }
      c.ondragover = (e) => {
        if (e.dataTransfer.types.includes('deck/button') || e.dataTransfer.types.includes('Files')) { e.preventDefault(); c.classList.add('over'); }
      };
      c.ondragleave = () => c.classList.remove('over');
      c.ondrop = (e) => { e.preventDefault(); e.stopPropagation(); c.classList.remove('over'); $('stage').classList.remove('filedrag'); onDrop(e, pos); };
      cells.push(c);
    }
    $('grid').replaceChildren(...cells);
  }

  // ---------- Arrastar ----------
  async function onDrop(e, pos) {
    const id = e.dataTransfer.getData('deck/button');
    if (id) {
      const pg = page();
      const b = button(id); if (!b || b.pos === pos) return;
      return commit(() => {
        const other = pg.buttons.find((x) => x.pos === pos);
        if (other) other.pos = b.pos;
        b.pos = pos;
      });
    }
    const files = [...(e.dataTransfer.files || [])];
    if (files.length) await dropFiles(files, pos);
  }

  async function dropFiles(files, pos) {
    const pg = page();
    const free = freeSlots(pg);
    // a primeira vai para o quadrado onde soltou (se estiver livre), o resto para os próximos livres
    const slots = pos != null && free.includes(pos) ? [pos, ...free.filter((p) => p !== pos)] : free;
    if (!slots.length) return toast('Página cheia: crie outra página');
    const made = [];
    for (const f of files.slice(0, slots.length)) {
      const p = api.pathOf(f); if (!p) continue;
      const info = await api.inspectFile(p);
      if (!info) continue;
      made.push({ info, pos: slots[made.length] });
    }
    if (!made.length) return;
    commit(() => {
      for (const { info, pos: at } of made) {
        const b = newButton(at, info.action, { label: info.label });
        if (info.icon) b.icon = addImage(info.icon);
        pg.buttons.push(b);
        selected = b.id;
      }
    });
    if (files.length > slots.length) toast('Algumas ficaram de fora: página cheia');
  }

  // arrastar arquivo do Windows para qualquer lugar do palco
  const stage = $('stage');
  stage.addEventListener('dragover', (e) => { if (e.dataTransfer.types.includes('Files')) { e.preventDefault(); stage.classList.add('filedrag'); } });
  stage.addEventListener('dragleave', (e) => { if (e.target === stage) stage.classList.remove('filedrag'); });
  stage.addEventListener('drop', (e) => { e.preventDefault(); stage.classList.remove('filedrag'); if (e.dataTransfer.files.length) dropFiles([...e.dataTransfer.files], null); });
  document.addEventListener('dragover', (e) => e.preventDefault());
  document.addEventListener('drop', (e) => e.preventDefault());
  stage.addEventListener('click', () => { if (selected) { selected = null; renderGrid(); renderInspector(); } });

  // ---------- Criar / copiar ----------
  function createAt(pos) {
    palette((def) => {
      const extra = {};
      if (def.type === 'page') {
        const other = profile().pages.find((p) => p.id !== page().id);
        if (other) { extra.label = other.name; }
      }
      if (def.widget) Object.assign(extra, { widget: def.widget, label: def.widget === 'cpu' ? 'CPU' : def.widget === 'ram' ? 'RAM' : '', icon: '' });
      commit(() => {
        const act = { type: def.type };
        if (def.type === 'page') { const other = profile().pages.find((p) => p.id !== page().id); if (other) act.page = other.id; }
        const b = newButton(pos, act, extra);
        page().buttons.push(b);
        selected = b.id;
      });
    });
  }

  function copySel() { const b = button(); if (b) { clip = JSON.parse(JSON.stringify(b)); toast('Copiado'); } }
  function paste(pos) {
    if (!clip) return;
    const pg = page();
    const free = freeSlots(pg);
    const at = pos != null && free.includes(pos) ? pos : free[0];
    if (at == null) return toast('Página cheia');
    commit(() => { const b = { ...JSON.parse(JSON.stringify(clip)), id: uid(), pos: at }; pg.buttons.push(b); selected = b.id; });
  }
  function duplicate() { const b = button(); if (!b) return; clip = JSON.parse(JSON.stringify(b)); paste(null); }
  function remove() {
    const b = button(); if (!b) return;
    commit(() => { const pg = page(); pg.buttons.splice(pg.buttons.indexOf(b), 1); selected = null; });
  }

  // ---------- Inspetor ----------
  function renderInspector() {
    const box = $('inspector');
    let b = button();
    if (!b) {
      box.innerHTML = `<div class="empty">
        <p>Clique num quadrado vazio para criar um botão, ou <b>arraste um programa, atalho, pasta ou arquivo</b> para a grade.</p><br>
        <p><span class="kbd">Ctrl Z</span> desfaz · <span class="kbd">Del</span> apaga · <span class="kbd">Ctrl D</span> duplica</p></div>`;
      return;
    }
    const btn = b;
    if (editAlt && !(btn.toggle && btn.alt)) editAlt = false;
    // "cara" sendo editada: o próprio botão ou o estado 2
    b = editAlt ? btn.alt : btn;
    const def = ACTION_BY_TYPE[b.action?.type];
    box.innerHTML = `
      ${btn.toggle ? `<div class="seg"><button data-s="0" class="${editAlt ? '' : 'on'}">Estado 1</button><button data-s="1" class="${editAlt ? 'on' : ''}">Estado 2</button></div>` : ''}
      <div class="preview"><div class="cell" id="pv">${tileHtml(btn, editAlt)}</div>
        <div class="field" style="flex:1"><span>Nome</span><input id="f-label" value="${esc(b.label)}" placeholder="sem nome" maxlength="40"></div></div>
      <div class="field"><span>Ícone</span><div class="iconRow">
        <button id="ic-lib">Biblioteca</button>
        <button id="ic-app" ${b.action?.path || b.action?.app ? '' : 'disabled'}>Do programa</button>
        <input id="f-emoji" placeholder="😀" value="${esc((b.icon || '').startsWith('emoji:') ? b.icon.slice(6) : '')}" maxlength="8" title="Emoji">
        <button id="ic-up">Imagem…</button>
        <button id="ic-clear" class="icon" title="Tirar ícone">×</button></div></div>
      <div class="field"><span>Mostrar no botão</span><select id="f-widget">
        ${[['', 'Ícone'], ['clock', 'Relógio (hora ao vivo)'], ['date', 'Data'], ['cpu', 'Uso da CPU do PC'], ['ram', 'Uso da memória do PC']]
          .map(([k, t]) => `<option value="${k}" ${(btn.widget || '') === k ? 'selected' : ''}>${t}</option>`).join('')}</select></div>
      <div class="field"><span>Cor</span><div class="swatches" id="sw"></div></div>
      <div class="sep"></div>
      <div class="field"><span>Ação</span>
        <button class="actionBtn" id="f-type"><span>${esc(def ? def.name : 'Escolher ação')}</span><small>trocar</small></button></div>
      <div id="fields" style="display:flex;flex-direction:column;gap:14px"></div>
      <div class="sep"></div>
      ${btn.action?.type !== 'page' && btn.action?.type !== 'back' ? `<label class="check"><input type="checkbox" id="f-toggle" ${btn.toggle ? 'checked' : ''}><i></i>Dois estados (liga / desliga)</label>` : ''}
      ${btn.action?.type !== 'page' && btn.action?.type !== 'back' ? `<label class="check"><input type="checkbox" id="f-confirm" ${btn.confirm ? 'checked' : ''}><i></i>Pedir confirmação no celular</label>` : ''}
      <div class="foot"><button id="dup">Duplicar</button><button id="del" class="danger">Apagar</button></div>`;

    const refreshPreview = () => { $('pv').innerHTML = tileHtml(btn, editAlt); renderGrid(); };

    box.querySelectorAll('.seg button').forEach((s) => { s.onclick = () => { editAlt = s.dataset.s === '1'; renderInspector(); renderGrid(); }; });
    $('f-widget').onchange = (e) => commit(() => { btn.widget = e.target.value || undefined; });
    const tg = $('f-toggle');
    if (tg) tg.onchange = () => commit(() => {
      btn.toggle = tg.checked || undefined;
      if (tg.checked) {
        btn.on = false;
        btn.alt = btn.alt || { label: btn.label, icon: btn.icon, color: '#7c9cff', iconColor: '#0b0b0c', action: JSON.parse(JSON.stringify(btn.action || { type: 'none' })) };
        editAlt = true; // já abre o estado 2 para configurar
      } else { delete btn.on; editAlt = false; }
    });

    // nome
    softInput($('f-label'), (v) => { b.label = v; }, refreshPreview);
    // emoji
    softInput($('f-emoji'), (v) => { b.icon = v.trim() ? 'emoji:' + v.trim() : ''; }, refreshPreview);
    $('ic-app').onclick = async () => {
      const p = b.action.path || b.action.app;
      const data = await api.iconFromPath(expandHint(p));
      if (!data) return toast('Não achei ícone nesse caminho');
      commit(() => { b.icon = addImage(data); });
    };
    $('ic-lib').onclick = () => iconPicker(b.icon, (name) => commit(() => { b.icon = name; }));
    $('ic-up').onclick = async () => { const data = await api.uploadIcon(); if (data) commit(() => { b.icon = addImage(data); }); };
    $('ic-clear').onclick = () => commit(() => { b.icon = ''; });

    // cores
    const sw = $('sw');
    for (const c of SWATCHES) {
      const s = document.createElement('button');
      s.className = 'swatch' + (b.color?.toLowerCase() === c ? ' on' : '');
      s.style.background = c;
      s.onclick = () => commit(() => { b.color = c; b.iconColor = lightBg(c) ? '#0b0b0c' : '#f2f2f2'; });
      sw.append(s);
    }
    const custom = document.createElement('label');
    custom.className = 'swatch custom' + (SWATCHES.includes(b.color?.toLowerCase()) ? '' : ' on');
    custom.title = 'Outra cor';
    custom.innerHTML = `<input type="color" value="${esc(b.color)}">`;
    const ci = custom.querySelector('input');
    ci.onfocus = snapshot;
    ci.oninput = () => { b.color = ci.value; b.iconColor = lightBg(ci.value) ? '#0b0b0c' : '#f2f2f2'; save(); refreshPreview(); };
    sw.append(custom);

    // ação
    $('f-type').onclick = () => palette((d) => commit(() => {
      const act = { type: d.type };
      for (const f of d.fields) if (f.def !== undefined) act[f.k] = f.def;
      const wasDefault = !b.label || b.label === def?.name;
      const old = b.action;
      b.action = act;
      followIcon(b, old);
      if (wasDefault) b.label = d.name;
      if (!editAlt) btn.confirm = NEEDS_CONFIRM(act) || undefined;
      if (d.widget) { btn.widget = d.widget; b.label = d.widget === 'cpu' ? 'CPU' : d.widget === 'ram' ? 'RAM' : ''; }
    }));
    renderFields(b, def);

    const cf = $('f-confirm');
    if (cf) cf.onchange = () => commit(() => { btn.confirm = cf.checked || undefined; }, { keepInspector: true });
    $('dup').onclick = duplicate;
    $('del').onclick = remove;
  }

  const expandHint = (p) => p; // o main expande %VARIÁVEIS% ao extrair

  // input que salva enquanto digita sem redesenhar o inspetor (não perde o foco)
  function softInput(el, set, after) {
    el.addEventListener('focus', snapshot);
    el.addEventListener('input', () => { set(el.value); save(); after && after(); });
  }

  function renderFields(b, def, box = $('fields')) {
    box.innerHTML = '';
    if (!def) return;
    const a = b.action;
    for (const f of def.fields) {
      if (f.when && !f.when(a)) continue;
      const wrap = document.createElement('div');
      wrap.className = 'field';
      const v = a[f.k] ?? f.def ?? '';
      const relabel = (p) => {
        // ao escolher um programa/arquivo, sugere nome e ícone se ainda estiverem no padrão
        const name = p.split(/[\\/]/).pop().replace(/\.[^.]+$/, '');
        if (!b.label || b.label === def.name) b.label = name;
      };
      switch (f.kind) {
        case 'bool':
          wrap.innerHTML = `<label class="check"><input type="checkbox" ${v ? 'checked' : ''}><i></i>${esc(f.label)}</label>`;
          wrap.querySelector('input').onchange = (e) => commit(() => { a[f.k] = e.target.checked; }, { keepInspector: true });
          break;
        case 'select':
          wrap.innerHTML = `<span>${esc(f.label)}</span><select>${f.options.map(([k, t]) => `<option value="${esc(k)}" ${k === v ? 'selected' : ''}>${esc(t)}</option>`).join('')}</select>`;
          wrap.querySelector('select').onchange = (e) => commit(() => {
            const old = { ...a };
            a[f.k] = e.target.value;
            followIcon(b, old);
            if (def.type === 'system') b.confirm = NEEDS_CONFIRM(a) || undefined;
          });
          break;
        case 'textarea':
          wrap.innerHTML = `<span>${esc(f.label)}</span><textarea placeholder="${esc(f.placeholder || '')}">${esc(v)}</textarea>`;
          softInput(wrap.querySelector('textarea'), (x) => { a[f.k] = x; });
          break;
        case 'number':
          wrap.innerHTML = `<span>${esc(f.label)}</span><input type="number" value="${esc(v)}" step="1">`;
          softInput(wrap.querySelector('input'), (x) => { a[f.k] = Number(x); });
          break;
        case 'file':
        case 'path': {
          wrap.innerHTML = `<span>${esc(f.label)}</span><div class="row"><input value="${esc(v)}" placeholder="${esc(f.placeholder || '')}" spellcheck="false">
            <button data-p="file">${f.kind === 'path' ? 'Arquivo' : '…'}</button>${f.kind === 'path' ? '<button data-p="dir">Pasta</button>' : ''}</div>`;
          const inp = wrap.querySelector('input');
          softInput(inp, (x) => { a[f.k] = x.trim(); }, () => renderGrid());
          wrap.querySelectorAll('button').forEach((btn) => {
            btn.onclick = async () => {
              const p = btn.dataset.p === 'dir' ? await api.pickFolder() : await api.pickFile(f.filters);
              if (!p) return;
              const icon = (f.k === 'path' || f.k === 'app') && !b.icon ? await api.iconFromPath(p) : null;
              commit(() => { a[f.k] = p; relabel(p); if (icon) b.icon = addImage(icon); });
            };
          });
          break;
        }
        case 'hotkey': {
          wrap.innerHTML = `<span>${esc(f.label)}</span><div class="row"><input class="hotkey" value="${esc(v)}" placeholder="ctrl+shift+s" spellcheck="false"><button>Gravar</button></div>`;
          const inp = wrap.querySelector('input');
          softInput(inp, (x) => { a[f.k] = x.trim().toLowerCase(); }, () => renderGrid());
          wrap.querySelector('button').onclick = () => recordHotkey(inp, (combo) => commit(() => {
            a[f.k] = combo;
            if (!b.label || b.label === def.name) b.label = combo.split('+').map((s) => s[0].toUpperCase() + s.slice(1)).join('+');
          }));
          break;
        }
        case 'page': {
          const pages = profile().pages;
          wrap.innerHTML = `<span>${esc(f.label)}</span><select>${pages.map((p) => `<option value="${esc(p.id)}" ${p.id === v ? 'selected' : ''}>${esc(p.name)}</option>`).join('')}</select>`;
          wrap.querySelector('select').onchange = (e) => commit(() => {
            const old = pages.find((p) => p.id === a.page);
            a.page = e.target.value;
            if (!b.label || b.label === old?.name || b.label === def.name) b.label = pages.find((p) => p.id === a.page)?.name || b.label;
          });
          break;
        }
        case 'profile': {
          wrap.innerHTML = `<span>${esc(f.label)}</span><select>${deck.profiles.map((p) => `<option value="${esc(p.id)}" ${p.id === v ? 'selected' : ''}>${esc(p.name)}</option>`).join('')}</select>`;
          if (!a.profile && deck.profiles[0]) a.profile = deck.profiles[0].id;
          wrap.querySelector('select').onchange = (e) => commit(() => {
            a.profile = e.target.value;
            if (!b.label || b.label === def.name) b.label = deck.profiles.find((p) => p.id === a.profile)?.name || b.label;
          });
          break;
        }
        case 'steps':
          renderSteps(wrap, a);
          break;
        default:
          wrap.innerHTML = `<span>${esc(f.label)}</span><input value="${esc(v)}" placeholder="${esc(f.placeholder || '')}" spellcheck="false">`;
          softInput(wrap.querySelector('input'), (x) => { a[f.k] = x; });
      }
      box.append(wrap);
    }
  }

  // ---------- Macro: lista de passos ----------
  let openStep = 0;
  const stepSummary = (s) => {
    const a = s.action || {};
    return a.keys || a.text?.slice(0, 24) || a.url || (a.path || a.app || a.cmd || '').split(/[\\/]/).pop()
      || (ACTION_BY_TYPE[a.type]?.fields.find((f) => f.kind === 'select')?.options.find(([k]) => k === a[ACTION_BY_TYPE[a.type].fields.find((f) => f.kind === 'select').k])?.[1]) || '';
  };

  function renderSteps(wrap, a) {
    a.steps = a.steps || [];
    wrap.innerHTML = '<span>Passos (executados em ordem)</span><div class="steps"></div><button class="addStep">+ Adicionar passo</button>';
    const list = wrap.querySelector('.steps');
    a.steps.forEach((s, i) => {
      const def = ACTION_BY_TYPE[s.action?.type];
      const el = document.createElement('div');
      el.className = 'step' + (i === openStep ? ' open' : '');
      el.innerHTML = `<div class="stepHead"><b>${i + 1}</b><span class="stepName">${esc(def?.name || '?')}<small>${esc(stepSummary(s))}</small></span>
        <button class="icon" data-m="up" title="Subir">↑</button><button class="icon" data-m="del" title="Tirar">×</button></div>
        <div class="stepBody"></div>
        <div class="stepDelay"><span>depois, esperar</span><input type="number" min="0" step="50" value="${Number(s.delay) || 0}"><span>ms</span></div>`;
      el.querySelector('.stepHead').onclick = (e) => {
        if (e.target.closest('button')) return;
        openStep = openStep === i ? -1 : i; renderInspector();
      };
      el.querySelector('[data-m="up"]').onclick = () => { if (i > 0) commit(() => { [a.steps[i - 1], a.steps[i]] = [a.steps[i], a.steps[i - 1]]; openStep = i - 1; }); };
      el.querySelector('[data-m="del"]').onclick = () => commit(() => { a.steps.splice(i, 1); openStep = -1; });
      softInput(el.querySelector('.stepDelay input'), (x) => { s.delay = Math.max(0, Number(x) || 0); });
      if (i === openStep && def) {
        // os campos do passo usam o mesmo editor dos botões (o "rótulo" é de mentira e não vai para lugar nenhum)
        const pseudo = { label: '', icon: '', action: s.action };
        renderFields(pseudo, def, el.querySelector('.stepBody'));
      }
      list.append(el);
    });
    wrap.querySelector('.addStep').onclick = () => palette((d) => commit(() => {
      const act = { type: d.type };
      for (const f of d.fields) if (f.def !== undefined) act[f.k] = f.def;
      a.steps.push({ action: act, delay: 150 });
      openStep = a.steps.length - 1;
    }), (d) => !d.widget && !['macro', 'page', 'back', 'none'].includes(d.type));
  }

  // ---------- Gravar atalho ----------
  const CODE_NAMES = {
    Minus: '-', Equal: '=', Comma: ',', Period: '.', Slash: '/', Semicolon: ';', Quote: "'", BracketLeft: '[', BracketRight: ']',
    Backslash: '\\', Backquote: '`', Space: 'space', Enter: 'enter', Tab: 'tab', Escape: 'esc', Backspace: 'backspace', Delete: 'delete',
    Insert: 'insert', Home: 'home', End: 'end', PageUp: 'pageup', PageDown: 'pagedown', ArrowUp: 'up', ArrowDown: 'down',
    ArrowLeft: 'left', ArrowRight: 'right', PrintScreen: 'printscreen', Pause: 'pause', NumpadAdd: 'numadd', NumpadSubtract: 'numsub',
    NumpadMultiply: 'nummul', NumpadDivide: 'numdiv', NumpadDecimal: 'numdec', ContextMenu: 'menu',
  };
  function keyName(e) {
    if (/^Key[A-Z]$/.test(e.code)) return e.code.slice(3).toLowerCase();
    if (/^Digit\d$/.test(e.code)) return e.code.slice(5);
    if (/^Numpad\d$/.test(e.code)) return 'num' + e.code.slice(6);
    if (/^F\d{1,2}$/.test(e.code)) return e.code.toLowerCase();
    return CODE_NAMES[e.code] || null;
  }
  function recordHotkey(inp, done) {
    inp.classList.add('rec');
    const old = inp.value;
    inp.value = 'pressione o atalho…';
    inp.focus();
    const onKey = (e) => {
      e.preventDefault(); e.stopPropagation();
      const k = keyName(e);
      if (!k) return; // só modificador por enquanto
      const mods = [e.ctrlKey && 'ctrl', e.shiftKey && 'shift', e.altKey && 'alt', e.metaKey && 'win'].filter(Boolean);
      finish(mods.concat(k).join('+'));
    };
    const finish = (combo) => {
      window.removeEventListener('keydown', onKey, true);
      inp.removeEventListener('blur', cancel);
      inp.classList.remove('rec');
      if (combo) done(combo); else inp.value = old;
    };
    const cancel = () => finish(null);
    window.addEventListener('keydown', onKey, true);
    inp.addEventListener('blur', cancel);
  }

  // ---------- Paleta de ações ----------
  function palette(onPick, filter = () => true) {
    const box = $('palette'), input = $('paletteInput'), list = $('paletteList');
    box.querySelector('.paletteBox').innerHTML = '<input id="paletteInput" placeholder="Buscar ação…" autocomplete="off" spellcheck="false"><ul id="paletteList"></ul>';
    const inp = $('paletteInput'), ul = $('paletteList');
    let items = []; let idx = 0;
    const norm = (s) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
    const draw = () => {
      const q = norm(inp.value.trim());
      // nome que começa com a busca > nome que contém > descrição/grupo
      const score = (a) => { const n = norm(a.name); return n.startsWith(q) ? 0 : n.includes(q) ? 1 : 2; };
      items = ACTIONS.filter(filter).filter((a) => !q ||norm(`${a.name} ${a.hint || ''} ${a.group}`).includes(q));
      if (q) items = items.map((a, i) => [a, i]).sort((x, y) => score(x[0]) - score(y[0]) || x[1] - y[1]).map((x) => x[0]);
      idx = Math.min(idx, Math.max(0, items.length - 1));
      let lastGroup = null;
      ul.innerHTML = items.map((a, i) => {
        const g = !q && a.group !== lastGroup ? `<li class="group">${esc(a.group)}</li>` : '';
        lastGroup = a.group;
        return `${g}<li data-i="${i}" class="${i === idx ? 'on' : ''}"><span>${esc(a.name)}</span><small>${esc(a.hint || '')}</small></li>`;
      }).join('') || '<li class="group">nada encontrado</li>';
      ul.querySelector('li.on')?.scrollIntoView({ block: 'nearest' });
    };
    const close = () => { box.hidden = true; };
    const pick = (i) => { const a = items[i]; if (!a) return; close(); onPick(a); };
    inp.oninput = () => { idx = 0; draw(); };
    inp.onkeydown = (e) => {
      if (e.key === 'ArrowDown') { idx = Math.min(items.length - 1, idx + 1); draw(); e.preventDefault(); }
      else if (e.key === 'ArrowUp') { idx = Math.max(0, idx - 1); draw(); e.preventDefault(); }
      else if (e.key === 'Enter') pick(idx);
      else if (e.key === 'Escape') close();
    };
    ul.onclick = (e) => { const li = e.target.closest('li[data-i]'); if (li) pick(+li.dataset.i); };
    ul.onmousemove = (e) => { const li = e.target.closest('li[data-i]'); if (li && +li.dataset.i !== idx) { idx = +li.dataset.i; draw(); } };
    box.onclick = (e) => { if (e.target === box) close(); };
    box.hidden = false;
    draw();
    inp.focus();
  }

  // ---------- Seletor de ícones ----------
  const POPULAR = ['play', 'pause', 'skip-back', 'skip-forward', 'volume-2', 'volume-1', 'volume-x', 'mic', 'mic-off', 'camera',
    'video', 'film', 'clapperboard', 'aperture', 'image', 'folder', 'folder-open', 'file', 'globe', 'app-window', 'monitor',
    'keyboard', 'type', 'terminal', 'zap', 'lock', 'moon', 'sun', 'power', 'rotate-cw', 'crop', 'circle-dot', 'radio',
    'music', 'headphones', 'scissors', 'copy', 'clipboard', 'layers', 'palette', 'brush', 'pen-tool', 'sliders-horizontal',
    'mail', 'message-circle', 'calendar', 'clock', 'timer', 'calculator', 'download', 'upload', 'star', 'heart', 'home',
    'settings', 'arrow-left', 'minimize-2', 'cpu', 'memory-stick', 'wifi', 'bluetooth', 'gamepad-2', 'youtube', 'instagram'];

  function iconPicker(current, onPick) {
    const box = $('palette');
    box.querySelector('.paletteBox').innerHTML = `<input id="icQ" placeholder="Buscar ícone… (ex.: câmera, play, pasta)" autocomplete="off" spellcheck="false">
      <div class="iconGrid" id="icGrid"></div>`;
    const q = $('icQ'), grid = $('icGrid');
    const norm = (s) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
    const names = Object.keys(ICONS);
    const draw = () => {
      const t = norm(q.value.trim());
      let list = !t ? POPULAR.filter((n) => ICONS[n])
        : names.filter((n) => n.includes(t) || norm(ICON_TAGS[n] || '').includes(t));
      // termo em português ("câmera") vira o nome do ícone se algum ícone tiver exatamente essa tag
      const rank = (n) => (n === t ? 0 : n.startsWith(t) ? 1 : n.includes(t) ? 2 : norm(ICON_TAGS[n] || '').split(' ').includes(t) ? 3 : 4);
      if (t) list.sort((x, y) => rank(x) - rank(y) || x.length - y.length);
      list = list.slice(0, 240);
      grid.innerHTML = list.map((n) => `<button data-n="${esc(n)}" title="${esc(n)}" class="${n === current ? 'on' : ''}">${svgIcon(n)}</button>`).join('')
        || '<p class="hint" style="padding:16px">Nada encontrado</p>';
    };
    const close = () => { box.hidden = true; };
    grid.onclick = (e) => { const bt = e.target.closest('button[data-n]'); if (bt) { close(); onPick(bt.dataset.n); } };
    q.oninput = draw;
    q.onkeydown = (e) => { if (e.key === 'Escape') close(); if (e.key === 'Enter') grid.querySelector('button')?.click(); };
    box.onclick = (e) => { if (e.target === box) close(); };
    box.hidden = false; draw(); q.focus();
  }

  // ---------- Apps que ativam o perfil ----------
  async function appsDialog() {
    const pf = profile();
    const box = $('palette');
    let running = [];
    const draw = () => {
      const apps = pf.apps || [];
      box.querySelector('.paletteBox').innerHTML = `<div class="askBody">
        <span class="label">Perfil automático · ${esc(pf.name)}</span>
        <p class="hint">Quando um destes apps estiver em foco no PC, o celular troca para este perfil sozinho.</p>
        <div class="chips">${apps.map((a, i) => `<span class="chip">${esc(a)}<button data-i="${i}" title="Tirar">×</button></span>`).join('') || '<span class="hint">Nenhum app ainda.</span>'}</div>
        <span class="label" style="margin-top:6px">Abertos agora</span>
        <div class="runList">${running.length ? running.map((r, i) => `<button data-r="${i}" ${apps.some((a) => a.toLowerCase() === r.exe.toLowerCase()) ? 'disabled' : ''}>${esc(r.name)}</button>`).join('') : '<span class="hint">procurando…</span>'}</div>
        <div class="row"><button id="apPick">Escolher .exe…</button><span class="spacer"></span><button id="apOk">Pronto</button></div></div>`;
      box.querySelectorAll('.chip button').forEach((b) => { b.onclick = () => commit(() => { pf.apps.splice(+b.dataset.i, 1); }) || draw(); });
      box.querySelectorAll('.runList button[data-r]').forEach((b) => {
        b.onclick = () => { const r = running[+b.dataset.r]; commit(() => { pf.apps = [...(pf.apps || []), r.exe]; }); draw(); };
      });
      $('apPick').onclick = async () => {
        const p = await api.pickFile([{ name: 'Programas', extensions: ['exe'] }]);
        if (p) { commit(() => { pf.apps = [...(pf.apps || []), p.split(/[\\/]/).pop()]; }); draw(); }
      };
      $('apOk').onclick = () => { box.hidden = true; };
    };
    box.onclick = (e) => { if (e.target === box) box.hidden = true; };
    box.hidden = false;
    draw();
    running = (await api.runningApps()).filter((r) => !/^(DECK|electron|explorer)$/i.test(r.name));
    if (!box.hidden) draw();
  }

  // pergunta de texto (o Electron não tem prompt())
  function ask(title, value = '', okText = 'Salvar') {
    return new Promise((resolve) => {
      const box = $('palette');
      box.querySelector('.paletteBox').innerHTML = `<div class="askBody"><span class="label">${esc(title)}</span>
        <input id="askInput" value="${esc(value)}" maxlength="40"><div class="row"><button id="askNo">Cancelar</button><button id="askOk">${esc(okText)}</button></div></div>`;
      const inp = $('askInput');
      const done = (v) => { box.hidden = true; resolve(v); };
      $('askOk').onclick = () => done(inp.value.trim() || null);
      $('askNo').onclick = () => done(null);
      inp.onkeydown = (e) => { if (e.key === 'Enter') done(inp.value.trim() || null); if (e.key === 'Escape') done(null); };
      box.onclick = (e) => { if (e.target === box) done(null); };
      box.hidden = false; inp.select(); inp.focus();
    });
  }

  // ---------- Menus ----------
  function menu(x, y, items) {
    const m = $('menu');
    m.innerHTML = '';
    for (const it of items) {
      if (it === '-') { m.append(document.createElement('hr')); continue; }
      const [label, fn, hint] = it;
      const bt = document.createElement('button');
      bt.innerHTML = `<span>${esc(label)}</span>${hint ? `<small>${esc(hint)}</small>` : ''}`;
      bt.onclick = () => { m.hidden = true; fn(); };
      m.append(bt);
    }
    m.hidden = false;
    const r = m.getBoundingClientRect();
    m.style.left = Math.min(x, innerWidth - r.width - 8) + 'px';
    m.style.top = Math.min(y, innerHeight - r.height - 8) + 'px';
  }
  document.addEventListener('mousedown', (e) => { if (!$('menu').contains(e.target)) $('menu').hidden = true; });

  const buttonMenu = (x, y) => menu(x, y, [
    ['Duplicar', duplicate, 'Ctrl+D'], ['Copiar', copySel, 'Ctrl+C'], '-', ['Apagar', remove, 'Del'],
  ]);

  const pageMenu = (x, y) => menu(x, y, [
    ['Renomear página', renamePage], ['Apagar página', deletePage],
  ]);

  async function renamePage() {
    const pg = page();
    const name = await ask('Nome da página', pg.name);
    if (name) commit(() => { pg.name = name; });
  }
  function renamePageInline(el, pg) {
    const inp = document.createElement('input');
    inp.value = pg.name; el.replaceChildren(inp); inp.focus(); inp.select();
    const end = (ok) => { if (ok && inp.value.trim() && inp.value.trim() !== pg.name) commit(() => { pg.name = inp.value.trim(); }); else renderToolbar(); };
    inp.onkeydown = (e) => { if (e.key === 'Enter') end(true); if (e.key === 'Escape') end(false); };
    inp.onblur = () => end(true);
  }
  function deletePage() {
    const pf = profile();
    if (pf.pages.length < 2) return toast('O perfil precisa de pelo menos uma página');
    const pg = page();
    commit(() => { pf.pages.splice(pf.pages.indexOf(pg), 1); pageId = pf.pages[0].id; selected = null; });
    toast(`Página apagada · Ctrl+Z desfaz`);
  }

  $('addPage').onclick = () => commit(() => {
    const pf = profile(); const cur = page();
    const pg = { id: uid('p'), name: 'Página ' + (pf.pages.length + 1), cols: cur.cols, rows: cur.rows, buttons: [] };
    pf.pages.push(pg); pageId = pg.id; selected = null;
  });

  $('gridSize').onchange = (e) => {
    const [cols, rows] = e.target.value.split('x').map(Number);
    const pg = page();
    if (pg.buttons.length > cols * rows) { toast(`Essa página tem ${pg.buttons.length} botões: não cabe em ${cols} × ${rows}`); return renderToolbar(); }
    commit(() => {
      // mantém linha/coluna de cada botão; o que não couber vai para o primeiro livre
      const keep = [], loose = [];
      for (const b of pg.buttons) {
        const r = Math.floor(b.pos / pg.cols), c = b.pos % pg.cols;
        if (r < rows && c < cols) { b.pos = r * cols + c; keep.push(b); } else loose.push(b);
      }
      pg.cols = cols; pg.rows = rows;
      const used = new Set(keep.map((b) => b.pos));
      let i = 0;
      for (const b of loose) { while (used.has(i)) i++; b.pos = i; used.add(i); }
    });
  };

  $('profile').onchange = async (e) => {
    if (e.target.value === '__new') {
      const name = await ask('Nome do novo perfil', 'Edição', 'Criar');
      if (!name) return renderToolbar();
      return commit(() => {
        const pf = { id: uid('pf'), name, apps: [], pages: [{ id: uid('p'), name: 'Início', cols: 4, rows: 3, buttons: [] }] };
        deck.profiles.push(pf); deck.profile = pf.id; pageId = pf.pages[0].id; selected = null;
      });
    }
    commit(() => { deck.profile = e.target.value; pageId = null; selected = null; });
  };

  $('more').onclick = (e) => {
    const r = e.currentTarget.getBoundingClientRect();
    menu(r.right - 220, r.bottom + 6, [
      ['Renomear página', renamePage], ['Apagar página', deletePage], '-',
      ['Apps que ativam este perfil…', appsDialog],
      [settings.autoProfiles === false ? 'Ligar perfil automático' : 'Desligar perfil automático', async () => {
        settings = await api.setSettings({ autoProfiles: settings.autoProfiles === false });
        toast(settings.autoProfiles === false ? 'Perfil automático desligado' : 'Perfil automático ligado');
      }],
      ['Renomear perfil', async () => { const pf = profile(); const n = await ask('Nome do perfil', pf.name); if (n) commit(() => { pf.name = n; }); }],
      ['Apagar perfil', () => {
        if (deck.profiles.length < 2) return toast('Precisa existir pelo menos um perfil');
        commit(() => { deck.profiles.splice(deck.profiles.indexOf(profile()), 1); deck.profile = deck.profiles[0].id; pageId = null; selected = null; });
        toast('Perfil apagado · Ctrl+Z desfaz');
      }], '-',
      ['Importar perfil…', async () => {
        try { const d = await api.importProfile(); if (d) { snapshot(); deck = d; deck.profile = d.profiles[d.profiles.length - 1].id; pageId = null; selected = null; save(); render(); toast('Perfil importado'); } }
        catch (err) { toast(String(err.message || err).replace(/^Error invoking remote method '[^']+': (Error: )?/, '')); }
      }],
      ['Exportar perfil…', async () => { if (await api.exportProfile(profile().id)) toast('Perfil exportado'); }], '-',
      ['Desfazer', () => undoDo(undo, redo), 'Ctrl+Z'], ['Refazer', () => undoDo(redo, undo), 'Ctrl+Y'], '-',
      [document.documentElement.dataset.theme === 'light' ? 'Tema escuro' : 'Tema claro', toggleTheme],
    ]);
  };

  // ---------- Teclado ----------
  document.addEventListener('keydown', (e) => {
    if (!$('palette').hidden || $('tab-deck').hidden) return;
    const typing = /INPUT|TEXTAREA|SELECT/.test(document.activeElement?.tagName);
    const ctrl = e.ctrlKey || e.metaKey;
    if (ctrl && e.key.toLowerCase() === 'z' && !typing) { e.preventDefault(); e.shiftKey ? undoDo(redo, undo) : undoDo(undo, redo); return; }
    if (ctrl && e.key.toLowerCase() === 'y' && !typing) { e.preventDefault(); undoDo(redo, undo); return; }
    if (typing) return;
    if (ctrl && e.key.toLowerCase() === 'c') copySel();
    else if (ctrl && e.key.toLowerCase() === 'v') paste(null);
    else if (ctrl && e.key.toLowerCase() === 'd') { e.preventDefault(); duplicate(); }
    else if (e.key === 'Delete' || e.key === 'Backspace') remove();
    else if (e.key === 'Escape') { selected = null; renderGrid(); renderInspector(); }
  });

  // ---------- Aviso ----------
  let toastTimer = null;
  function toast(msg) {
    const t = $('toast'); t.textContent = msg; t.hidden = false;
    clearTimeout(toastTimer); toastTimer = setTimeout(() => { t.hidden = true; }, 2400);
  }

  // ---------- Tema ----------
  function applyTheme(t) { document.documentElement.dataset.theme = t; try { localStorage.setItem('deck-theme', t); } catch {} }
  function toggleTheme() { applyTheme(document.documentElement.dataset.theme === 'light' ? 'dark' : 'light'); render(); }
  try { applyTheme(localStorage.getItem('deck-theme') || 'dark'); } catch { applyTheme('dark'); }

  // ---------- Início ----------
  window.addEventListener('resize', () => { if (deck) renderGrid(); });
  api.onDeck((d) => {      // alguém editou pelo celular
    deck = d;
    if (!button()) selected = null;
    render();
  });
  let settings = {};
  api.getSettings?.().then((s) => { settings = s || {}; });
  api.getDeck().then((d) => { deck = d; render(); });
})();
