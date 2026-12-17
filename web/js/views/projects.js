import { icon } from '../icons.js';
import { db, uid } from '../db.js';
import { topbar, esc, secStyle, sheet, field, confirmSheet, emptyState, dateStr, toast, fmt, money } from '../ui.js';
import { scheduleTotals, budgetTotals, circuitsFromPlan, materialsFromPlan } from '../elec.js';
import { pdfOptions, printPages, planPage, loadPage, budgetPage } from '../pdf.js';

const projForm = (p = {}) => `${field('Nombre del proyecto', 'name', p.name || '', { required: true, placeholder: 'Ej. Residencia familia López' })}
  ${field('Cliente', 'client', p.client || '')}${field('Dirección', 'address', p.address || '')}`;

async function loadLinked(p) {
  const [plan, load, budget] = await Promise.all([p.planId && db.get('plans', p.planId), p.loadId && db.get('loads', p.loadId), p.budgetId && db.get('budgets', p.budgetId)]);
  return { plan: plan || null, load: load || null, budget: budget || null };
}

export async function projectsList(app) {
  const list = await db.all('projects');
  const rows = await Promise.all(list.map(async (p) => ({ p, l: await loadLinked(p) })));
  app.innerHTML = `${topbar({ title: 'Proyectos', sub: 'Plano → cuadro de carga → presupuesto', sec: 'projects' })}
  <main class="page" style="${secStyle('projects')}">
    ${rows.length ? `<div class="list">${rows.map(({ p, l }) => { const done = [l.plan, l.load, l.budget].filter(Boolean).length; return `
      <a class="card click accent" href="#/projects/${p.id}" style="text-decoration:none;color:inherit">
        <div class="row"><div class="iconbox">${icon('project')}</div><div style="min-width:0;flex:1"><h3 style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(p.name)}</h3><div class="small muted">${esc(p.client || 'Sin cliente')} · ${dateStr(p.updatedAt)}</div></div><span class="tag ${done === 3 ? 'ok' : ''}">${done}/3</span></div>
        <div class="bar" style="margin-top:12px"><div style="width:${done / 3 * 100}%;background:var(--sec)"></div></div>
        <div class="row small muted" style="margin-top:8px"><span>${l.plan ? '✓' : '○'} Plano</span><span>${l.load ? '✓' : '○'} Cuadro</span><span>${l.budget ? '✓' : '○'} Presupuesto</span></div></a>`; }).join('')}</div>`
      : emptyState('projects', 'Sin proyectos', 'Un proyecto reúne el plano, el cuadro de carga y el presupuesto para entregarlos juntos.', 'Nuevo proyecto', 'new')}
  </main>
  <button class="btn sec fab" id="fab" style="${secStyle('projects')}">${icon('plus')}Nuevo proyecto</button>`;
  const create = async () => {
    const v = await sheet({ title: 'Nuevo proyecto', sec: 'projects', confirm: 'Crear', html: projForm(), validate: (x) => (x.name ? '' : 'Escribe un nombre.') });
    if (!v) return;
    const p = { id: uid(), ...v };
    await db.put('projects', p);
    location.hash = `#/projects/${p.id}`;
  };
  app.querySelector('#fab').onclick = create;
  app.querySelector('[data-action="new"]')?.addEventListener('click', create);
}

export async function projectDetail(app, id) {
  const p = await db.get('projects', id);
  if (!p) { location.hash = '#/projects'; return; }
  const l = await loadLinked(p);
  const base = { client: p.client || '', address: p.address || '', projectId: p.id };
  const lt = l.load && scheduleTotals(l.load), bt = l.budget && budgetTotals(l.budget);
  const step = (n, done, locked, title, body) => `<div class="card accent step ${done ? 'done' : ''}" style="opacity:${locked ? 0.6 : 1}">
    <div class="num">${done ? '✓' : n}</div><div style="flex:1;min-width:0"><h3>${title}</h3>${body}</div></div>`;

  app.innerHTML = `${topbar({ title: p.name, sub: esc(p.client || 'Sin cliente'), back: '#/projects', sec: 'projects', actions: `<button class="icon-btn" id="more" aria-label="Más opciones">${icon('more')}</button>` })}
  <main class="page stack" style="${secStyle('projects')};max-width:760px">
    ${step(1, l.plan, false, 'Plano eléctrico', l.plan
      ? `<div class="small muted">${esc(l.plan.name)} · ${l.plan.elements.filter((e) => e.type === 'symbol').length} símbolos</div><div class="row wrap" style="margin-top:10px"><a class="btn sec small" href="#/plans/${l.plan.id}">${icon('edit')}Abrir plano</a></div>`
      : `<div class="small muted">Dibuja los muros, coloca luminarias, apagadores y tomacorrientes, y traza la tubería.</div><div class="row wrap" style="margin-top:10px"><button class="btn sec small" id="mk-plan">${icon('plus')}Crear plano</button><button class="btn ghost small" id="ln-plan">${icon('link')}Vincular existente</button></div>`)}
    ${step(2, l.load, !l.plan, 'Cuadro de carga', l.load
      ? `<div class="small muted mono">${l.load.circuits.length} circuitos · ${fmt(lt.demand)} VA · ${fmt(lt.current, 1)} A · principal ${lt.mainBreaker} A</div><div class="row wrap" style="margin-top:10px"><a class="btn sec small" href="#/loads/${l.load.id}">${icon('edit')}Abrir cuadro</a><button class="btn ghost small" id="regen-load">${icon('sync')}Regenerar desde el plano</button></div>`
      : `<div class="small muted">${l.plan ? 'Se genera con los circuitos y potencias del plano.' : 'Completa primero el plano.'}</div><div class="row wrap" style="margin-top:10px"><button class="btn sec small" id="mk-load" ${l.plan ? '' : 'disabled'}>${icon('bolt')}Generar desde el plano</button><button class="btn ghost small" id="mk-load-empty">${icon('plus')}Crear vacío</button></div>`)}
    ${step(3, l.budget, !l.load, 'Presupuesto', l.budget
      ? `<div class="small muted mono">${l.budget.items.length} líneas · total ${money(bt.total)}</div><div class="row wrap" style="margin-top:10px"><a class="btn sec small" href="#/budgets/${l.budget.id}">${icon('edit')}Abrir presupuesto</a></div>`
      : `<div class="small muted">Materiales y mano de obra calculados desde el plano.</div><div class="row wrap" style="margin-top:10px"><button class="btn sec small" id="mk-budget" ${l.plan ? '' : 'disabled'}>${icon('bolt')}Generar desde el plano</button><button class="btn ghost small" id="mk-budget-empty">${icon('plus')}Crear vacío</button></div>`)}
    <div class="card" style="text-align:center">
      <h3>Entregar todo junto</h3><p class="small muted">Un solo PDF con el plano, el cuadro de carga y el presupuesto, con tu nombre y tu estilo.</p>
      <button class="btn sec" id="deliver" ${l.plan || l.load || l.budget ? '' : 'disabled'}>${icon('pdf')}Generar PDF del proyecto</button>
    </div>
  </main>`;

  const $ = (q) => app.querySelector(q);
  const link = async (key, val) => { p[key] = val; await db.put('projects', p); };
  $('#mk-plan')?.addEventListener('click', async () => {
    const plan = { id: uid(), name: p.name, scale: '1:50', level: 'Planta baja', elements: [], ...base };
    await db.put('plans', plan); await link('planId', plan.id); location.hash = `#/plans/${plan.id}`;
  });
  $('#ln-plan')?.addEventListener('click', async () => {
    const plans = await db.all('plans');
    if (!plans.length) { toast('No hay planos guardados'); return; }
    const v = await sheet({ title: 'Vincular plano', sec: 'projects', confirm: 'Vincular', html: `<label class="field"><span>Plano</span><select class="input" name="id">${plans.map((x) => `<option value="${x.id}">${esc(x.name)}</option>`).join('')}</select></label>` });
    if (v) { const pl = plans.find((x) => x.id === v.id); pl.projectId = p.id; await db.put('plans', pl); await link('planId', v.id); projectDetail(app, id); }
  });
  const genLoad = async () => {
    const circuits = circuitsFromPlan(l.plan.elements);
    if (!circuits.length) { toast('El plano aún no tiene cargas con potencia'); return; }
    const s = { id: l.load?.id || uid(), name: `Cuadro — ${p.name}`, system: '1F-3H 120/240V', reserve: 20, demand: 100, ...(l.load || {}), circuits, planId: l.plan.id, ...base };
    await db.put('loads', s); await link('loadId', s.id); toast(`${circuits.length} circuitos generados`); projectDetail(app, id);
  };
  $('#mk-load')?.addEventListener('click', genLoad);
  $('#regen-load')?.addEventListener('click', genLoad);
  $('#mk-load-empty')?.addEventListener('click', async () => {
    const s = { id: uid(), name: `Cuadro — ${p.name}`, system: '1F-3H 120/240V', reserve: 20, demand: 100, circuits: [], ...base };
    await db.put('loads', s); await link('loadId', s.id); location.hash = `#/loads/${s.id}`;
  });
  $('#mk-budget')?.addEventListener('click', async () => {
    const items = materialsFromPlan(l.plan.elements);
    const b = { id: uid(), name: `Presupuesto — ${p.name}`, items, contingency: 5, profit: 10, tax: 12, planId: l.plan.id, ...base };
    await db.put('budgets', b); await link('budgetId', b.id); location.hash = `#/budgets/${b.id}`;
  });
  $('#mk-budget-empty')?.addEventListener('click', async () => {
    const b = { id: uid(), name: `Presupuesto — ${p.name}`, items: [], contingency: 5, profit: 10, tax: 12, ...base };
    await db.put('budgets', b); await link('budgetId', b.id); location.hash = `#/budgets/${b.id}`;
  });
  $('#deliver').addEventListener('click', async () => {
    const o = await pdfOptions('PDF del proyecto completo', 'projects');
    if (!o) return;
    const pages = [];
    if (l.plan) pages.push(planPage(l.plan, o));
    if (l.load) pages.push(loadPage(l.load, o));
    if (l.budget) pages.push(budgetPage(l.budget, o));
    printPages(p.name, pages, o);
  });
  $('#more').onclick = async () => {
    const act = await sheet({ title: p.name, sec: 'projects', confirm: '', cancel: 'Cerrar', html: `
      <button type="button" class="btn ghost block" data-a="edit">${icon('edit')}Editar datos</button>
      <button type="button" class="btn ghost block" data-a="del" style="color:var(--danger)">${icon('trash')}Eliminar proyecto (conserva los documentos)</button>`,
      onMount: (f, close) => f.addEventListener('click', (ev) => { const x = ev.target.closest('[data-a]'); if (x) close(x.dataset.a); }) });
    if (act === 'edit') { const v = await sheet({ title: 'Datos del proyecto', sec: 'projects', html: projForm(p) }); if (v) { Object.assign(p, v); await db.put('projects', p); projectDetail(app, id); } }
    if (act === 'del' && await confirmSheet('Eliminar proyecto', `¿Eliminar "${p.name}"? El plano, el cuadro y el presupuesto se conservan.`)) { await db.del('projects', p.id); location.hash = '#/projects'; }
  };
}
