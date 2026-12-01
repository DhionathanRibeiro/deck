// Operações no deck usadas pelo servidor (edições vindas do celular).
function locate(deck, id) {
  for (const profile of deck.profiles) for (const page of profile.pages) {
    const i = page.buttons.findIndex((b) => b.id === id);
    if (i >= 0) return { profile, page, i, button: page.buttons[i] };
  }
  return null;
}

function findPage(deck, pageId) {
  for (const profile of deck.profiles) for (const page of profile.pages) if (page.id === pageId) return page;
  return null;
}

const EDITABLE = ['label', 'color', 'iconColor', 'icon'];

function apply(deck, m) {
  const d = structuredClone(deck);
  const at = locate(d, m.b);
  if (!at) throw new Error('Botão não existe');
  if (m.op === 'update') {
    for (const k of EDITABLE) if (typeof m.patch?.[k] === 'string') at.button[k] = m.patch[k].slice(0, 200);
  } else if (m.op === 'delete') {
    at.page.buttons.splice(at.i, 1);
  } else if (m.op === 'move') {
    const page = findPage(d, m.page) || at.page;
    const pos = Math.max(0, Math.min(page.cols * page.rows - 1, Number(m.pos) || 0));
    const other = page.buttons.find((b) => b.pos === pos && b.id !== at.button.id);
    if (other) {                      // troca de lugar
      other.pos = at.button.pos;
      if (page !== at.page) { page.buttons.splice(page.buttons.indexOf(other), 1); at.page.buttons.push(other); }
    }
    if (page !== at.page) { at.page.buttons.splice(at.page.buttons.indexOf(at.button), 1); page.buttons.push(at.button); }
    at.button.pos = pos;
  } else throw new Error('Edição inválida');
  return d;
}

module.exports = { apply, locate };
