import { icon } from '../icons.js';
import { db, uid, getSettings, saveSettings } from '../db.js';
import { topbar, esc, secStyle, sheet, field, select, confirmSheet, emptyState, dateStr, toast, fmt, num, money } from '../ui.js';
import { budgetTotals, materialsFromPlan, CATALOG } from '../elec.js';
import { pdfOptions, printPages, budgetPage } from '../pdf.js';

export function budgetForm(b = {}) {
  return `${field('Nombre del presupuesto', 'name', b.name || '', { required: true, placeholder: 'Ej. Instalación eléctrica casa López' })}
    ${field('Cliente', 'client', b.client || '')}${field('Dirección', 'address', b.address || '')}`;
}
export async function newBudget(extra = {}) {
  const v = await sheet({ title: 'Nuevo presupuesto', sec: 'budgets', confirm: 'Crear', html: budgetForm(extra), validate: (x) => (x.name ? '' : 'Escribe un nombre.') });
  if (!v) return null;
  const b = { id: uid(), items: [], contingency: 5, profit: 10, tax: 12, notes: '', ...extra, ...v };
  await db.put('budgets', b);
  return b;
}

export async function budgetsList(app) {
  const list = await db.all('budgets');
  app.innerHTML = `${topbar({ title: 'Presupuestos', sub: `${list.length} ${list.length === 1 ? 'presupuesto' : 'presupuestos'}`, sec: 'budgets' })}
  <main class="page" style="${secStyle('budgets')}">
    ${list.length ? `<div class="list">${list.map((b) => { const t = budgetTotals(b); return `
      <a class="card click accent" href="#/budgets/${b.id}" style="text-decoration:none;color:inherit">
        <div class="row"><div class="iconbox">${icon('budget')}</div><div style="min-width:0;flex:1"><h3 style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(b.name)}</h3><div class="small muted">${esc(b.client || 'Sin cliente')} · ${dateStr(b.updatedAt)}</div></div></div>
        <div class="mono" style="font-size:24px;font-weight:600;color:var(--sec);margin-top:12px">${money(t.total)}</div>
        <div class="row small muted mono"><span>Materiales ${money(t.mat)}</span><span>·</span><span>M. obra ${money(t.lab)}</span></div></a>`; }).join('')}</div>`
      : emptyState('budgets', 'Sin presupuestos', 'Crea un presupuesto o genéralo desde un plano eléctrico.', 'Nuevo presupuesto', 'new')}
  </main>
  <button class="btn sec fab" id="fab" style="${secStyle('budgets')}">${icon('plus')}Nuevo presupuesto</button>`;
  const create = async () => { const b = await newBudget(); if (b) location.hash = `#/budgets/${b.id}`; };
  app.querySelector('#fab').onclick = create;
  app.querySelector('[data-action="new"]')?.addEventListener('click', create);
}

export async function budgetDetail(app, id, params) {
  const b = await db.get('budgets', id);
  if (!b) { location.hash = '#/budgets'; return; }
  b.items ||= [];
  let tab = params.get('tab') || 'summary';
  const persist = () => db.put('budgets', b);
  const cur = getSettings().currency;

  const render = () => {
    const t = budgetTotals(b);
    const pm = t.sub ? t.mat / t.sub * 100 : 50;
    app.innerHTML = `${topbar({ title: b.name, sub: esc(b.client || 'Sin cliente'), back: '#/budgets', sec: 'budgets', actions: `
      <button class="icon-btn" id="pdf" aria-label="Exportar PDF">${icon('pdf')}</button><button class="icon-btn" id="more" aria-label="Más opciones">${icon('more')}</button>` })}
    <main class="page stack" style="${secStyle('budgets')}">
      <div class="card accent">
        <div class="small muted" style="text-transform:uppercase;font-weight:700;letter-spacing:.06em">Total general</div>
        <div class="mono" style="font-size:34px;font-weight:600;color:var(--sec);line-height:1.15">${money(t.total)}</div>
        <div class="bar" style="margin-top:12px"><div style="width:${pm}%;background:var(--sec)"></div><div style="flex:1;background:var(--sec-loads)"></div></div>
        <div class="row small" style="margin-top:6px"><span><b style="color:var(--sec)">■</b> Materiales <span class="mono">${money(t.mat)}</span></span><span class="spacer"></span><span><b style="color:var(--sec-loads)">■</b> Mano de obra <span class="mono">${money(t.lab)}</span></span></div>
      </div>
      <div class="seg" id="tabs">
        <button data-tab="summary" class="${tab === 'summary' ? 'on' : ''}">${icon('chart')}Resumen</button>
        <button data-tab="mat" class="${tab === 'mat' ? 'on' : ''}">${icon('list')}Materiales</button>
        <button data-tab="lab" class="${tab === 'lab' ? 'on' : ''}">${icon('user')}Mano de obra</button>
      </div>
      <div>${tab === 'summary' ? summaryTab(t) : itemsTab(tab)}</div>
    </main>
    ${tab !== 'summary' ? `<button class="btn sec fab" id="add" style="${secStyle('budgets')}">${icon('plus')}Agregar</button>` : ''}`;
    bind();
  };

  const summaryTab = (t) => `<div class="card accent">
      <div class="card-title">Ajustes</div>
      <div class="grid3">
        <label class="field"><span>Imprevistos %</span><input class="input mono" data-f="contingency" inputmode="decimal" value="${b.contingency}"></label>
        <label class="field"><span>Utilidad %</span><input class="input mono" data-f="profit" inputmode="decimal" value="${b.profit}"></label>
        <label class="field"><span>IVA / impuesto %</span><input class="input mono" data-f="tax" inputmode="decimal" value="${b.tax}"></label>
      </div>
      <div class="field" style="margin-top:10px"><span>Moneda</span><div class="row wrap" id="cur">${['Q', '$', '€', 'MXN', 'L', 'C$', '₡', 'S/'].map((c) => `<button class="chip ${c === cur ? 'on' : ''}" data-cur="${c}">${c}</button>`).join('')}</div></div>
    </div>
    <div class="table-wrap" style="margin-top:12px"><table class="t"><tbody>
      <tr><td>Materiales</td><td class="num">${money(t.mat)}</td></tr><tr><td>Mano de obra</td><td class="num">${money(t.lab)}</td></tr>
      <tr><td><b>Subtotal</b></td><td class="num"><b>${money(t.sub)}</b></td></tr>
      <tr><td>Imprevistos (${b.contingency} %)</td><td class="num">${money(t.cont)}</td></tr><tr><td>Utilidad (${b.profit} %)</td><td class="num">${money(t.profit)}</td></tr>
      <tr><td>IVA / impuesto (${b.tax} %)</td><td class="num">${money(t.tax)}</td></tr>
      <tr class="total"><td>TOTAL</td><td class="num">${money(t.total)}</td></tr></tbody></table></div>
    <label class="field" style="margin-top:12px"><span>Observaciones (aparecen en el PDF)</span><textarea class="input" id="notes" placeholder="Validez de la oferta, forma de pago, garantía…">${esc(b.notes || '')}</textarea></label>
    <div class="row wrap" style="margin-top:12px"><button class="btn ghost" id="from-plan">${icon('plan')}Generar desde un plano</button><button class="btn sec" id="pdf2">${icon('pdf')}Exportar PDF</button></div>`;

  const itemsTab = (kind) => {
    const items = b.items.filter((i) => i.kind === kind);
    const total = items.reduce((s, i) => s + i.qty * i.price, 0);
    const quick = CATALOG.filter((c) => c[0] === kind).slice(0, kind === 'lab' ? 7 : 10);
    return `<div class="row wrap" style="margin-bottom:10px">${quick.map((c, i) => `<button class="chip" data-quick="${CATALOG.indexOf(c)}">+ ${esc(c[1])}</button>`).join('')}</div>
    ${items.length ? `<div class="table-wrap"><table class="t"><thead><tr><th>Descripción</th><th>Unidad</th><th class="num">Cant.</th><th class="num">Precio</th><th class="num">Subtotal</th></tr></thead><tbody>
      ${items.map((i) => `<tr data-item="${i.id}"><td style="white-space:normal;min-width:170px">${esc(i.desc)}</td><td>${esc(i.unit)}</td><td class="num">${fmt(i.qty, 2)}</td><td class="num">${money(i.price)}</td><td class="num">${money(i.qty * i.price)}</td></tr>`).join('')}
      <tr class="total"><td colspan="4">Subtotal ${kind === 'mat' ? 'materiales' : 'mano de obra'}</td><td class="num">${money(total)}</td></tr></tbody></table></div>
      <p class="small muted">Toca una línea para editarla. Los atajos de arriba agregan precios de referencia que puedes ajustar.</p>`
      : `<div class="card empty"><b>Sin ${kind === 'mat' ? 'materiales' : 'actividades'}</b><p>Usa los atajos de arriba, el botón Agregar o genera la lista desde un plano.</p></div>`}`;
  };

  function bind() {
    const $ = (q) => app.querySelector(q);
    $('#tabs').onclick = (e) => { const x = e.target.closest('[data-tab]'); if (x) { tab = x.dataset.tab; history.replaceState(null, '', `#/budgets/${b.id}?tab=${tab}`); render(); } };
    app.querySelectorAll('[data-f]').forEach((inp) => { inp.onchange = async () => { b[inp.dataset.f] = num(inp.value, b[inp.dataset.f]); await persist(); render(); }; });
    $('#cur')?.addEventListener('click', (e) => { const c = e.target.closest('[data-cur]'); if (c) { saveSettings({ currency: c.dataset.cur }); render(); } });
    $('#notes')?.addEventListener('change', async (e) => { b.notes = e.target.value; await persist(); });
    $('#add') && ($('#add').onclick = () => editItem(null, tab));
    app.querySelectorAll('[data-item]').forEach((r) => { r.onclick = () => editItem(b.items.find((i) => i.id === r.dataset.item), tab); });
    app.querySelectorAll('[data-quick]').forEach((q) => { q.onclick = async () => {
      const [kind, desc, unit, price, cat] = CATALOG[+q.dataset.quick];
      const ex = b.items.find((i) => i.desc === desc && i.kind === kind);
      if (ex) ex.qty += 1; else b.items.push({ id: uid(), kind, desc, unit, qty: 1, price, cat });
      await persist(); toast(`${desc} agregado`); render();
    }; });
    $('#from-plan') && ($('#from-plan').onclick = fromPlan);
    const doPdf = async () => { const o = await pdfOptions('PDF del presupuesto', 'budgets'); if (o) printPages(b.name, [budgetPage(b, o)], o); };
    $('#pdf').onclick = doPdf; $('#pdf2') && ($('#pdf2').onclick = doPdf);
    $('#more').onclick = async () => {
      const act = await sheet({ title: b.name, sec: 'budgets', confirm: '', cancel: 'Cerrar', html: `
        <button type="button" class="btn ghost block" data-a="edit">${icon('edit')}Editar datos</button>
        <button type="button" class="btn ghost block" data-a="plan">${icon('plan')}Generar desde un plano</button>
        <button type="button" class="btn ghost block" data-a="dup">${icon('copy')}Duplicar</button>
        <button type="button" class="btn ghost block" data-a="del" style="color:var(--danger)">${icon('trash')}Eliminar</button>`,
        onMount: (f, close) => f.addEventListener('click', (ev) => { const x = ev.target.closest('[data-a]'); if (x) close(x.dataset.a); }) });
      if (act === 'edit') { const v = await sheet({ title: 'Datos del presupuesto', sec: 'budgets', html: budgetForm(b) }); if (v) { Object.assign(b, v); await persist(); render(); } }
      if (act === 'plan') fromPlan();
      if (act === 'dup') { const c = { ...structuredClone(b), id: uid(), name: `${b.name} (copia)` }; await db.put('budgets', c); location.hash = `#/budgets/${c.id}`; }
      if (act === 'del' && await confirmSheet('Eliminar presupuesto', `¿Eliminar "${b.name}"?`)) { await db.del('budgets', b.id); location.hash = '#/budgets'; }
    };
  }

  async function fromPlan() {
    const plans = await db.all('plans');
    if (!plans.length) { toast('No hay planos guardados'); return; }
    const v = await sheet({ title: 'Generar desde plano', sec: 'budgets', confirm: 'Generar', html: `${select('Plano', 'plan', plans.map((p) => [p.id, p.name]), b.planId || plans[0].id)}
      <label class="row small"><input type="checkbox" name="replace" checked> Reemplazar las líneas actuales</label>
      <p class="small muted" style="margin:0">Cuenta cajas, apagadores, tomacorrientes, tubería y cable del plano, más la mano de obra por salida. Los precios son de referencia: ajústalos a tu zona.</p>` });
    if (!v) return;
    const p = plans.find((x) => x.id === v.plan);
    const items = materialsFromPlan(p.elements);
    if (!items.length) { toast('Ese plano no tiene elementos para presupuestar'); return; }
    b.items = v.replace ? items : [...b.items, ...items];
    b.planId = p.id;
    await persist();
    toast(`${items.length} líneas generadas`);
    tab = 'mat'; render();
  }

  async function editItem(item, kind) {
    const isNew = !item;
    const it = item || { id: uid(), kind, desc: '', unit: kind === 'lab' ? 'punto' : 'u', qty: 1, price: 0 };
    const catalog = CATALOG.filter((c) => c[0] === it.kind);
    const v = await sheet({
      title: isNew ? (kind === 'lab' ? 'Nueva actividad' : 'Nuevo material') : 'Editar línea', sec: 'budgets', confirm: isNew ? 'Agregar' : 'Guardar',
      extra: isNew ? '' : `<button type="button" class="btn ghost" data-del style="color:var(--danger)">${icon('trash')}</button>`,
      html: `${field('Descripción', 'desc', it.desc, { list: 'cat-list', placeholder: 'Escribe o elige del catálogo' })}
        <datalist id="cat-list">${catalog.map((c) => `<option value="${esc(c[1])}">`).join('')}</datalist>
        <div class="grid3">${field('Unidad', 'unit', it.unit)}${field('Cantidad', 'qty', it.qty, { type: 'number' })}${field(`Precio (${cur})`, 'price', it.price, { type: 'number' })}</div>
        <div class="formula" id="sub"></div>`,
      validate: (x) => (!x.desc ? 'Escribe una descripción.' : x.qty <= 0 ? 'La cantidad debe ser mayor que 0.' : x.price < 0 ? 'El precio no puede ser negativo.' : ''),
      onMount(form, close) {
        const upd = () => { form.querySelector('#sub').textContent = `Subtotal: ${money(num(form.elements.qty.value) * num(form.elements.price.value))}`; };
        form.elements.desc.addEventListener('change', () => {
          const c = catalog.find((x) => x[1] === form.elements.desc.value);
          if (c) { form.elements.unit.value = c[2]; if (!num(form.elements.price.value)) form.elements.price.value = c[3]; upd(); }
        });
        form.addEventListener('input', upd); upd();
        form.querySelector('[data-del]')?.addEventListener('click', () => close({ __del: true }));
      }
    });
    if (!v) return;
    if (v.__del) b.items = b.items.filter((i) => i.id !== it.id);
    else { Object.assign(it, { desc: v.desc, unit: v.unit, qty: v.qty, price: v.price }); if (isNew) b.items.push(it); }
    await persist();
    render();
  }

  render();
}
