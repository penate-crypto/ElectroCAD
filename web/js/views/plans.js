import { icon } from '../icons.js';
import { db, uid } from '../db.js';
import { topbar, esc, secStyle, sheet, field, select, confirmSheet, emptyState, dateStr, toast, download, slug, refresh } from '../ui.js';
import { standaloneSvg } from '../render.js';

export const SCALES = ['1:25', '1:50', '1:75', '1:100', '1:200'];

export function planForm(p = {}) {
  return `${field('Nombre del plano', 'name', p.name || '', { required: true, placeholder: 'Ej. Casa familia López — Planta baja' })}
    ${field('Cliente', 'client', p.client || '')}
    ${field('Dirección', 'address', p.address || '')}
    <div class="grid2">${select('Escala', 'scale', SCALES, p.scale || '1:50')}${field('Nivel / hoja', 'level', p.level || 'Planta baja')}</div>`;
}

export async function newPlan(extra = {}) {
  const v = await sheet({ title: 'Nuevo plano eléctrico', sec: 'plans', confirm: 'Crear plano', html: planForm(extra), validate: (x) => (x.name ? '' : 'Escribe un nombre para el plano.') });
  if (!v) return null;
  const plan = { id: uid(), ...extra, ...v, elements: [] };
  await db.put('plans', plan);
  return plan;
}

export async function plansList(app, params) {
  const plans = await db.all('plans');
  app.innerHTML = `${topbar({ title: 'Planos eléctricos', sub: `${plans.length} ${plans.length === 1 ? 'plano guardado' : 'planos guardados'}`, sec: 'plans',
    actions: `<label class="icon-btn" title="Importar plano (.json)" aria-label="Importar plano">${icon('upload')}<input type="file" accept=".json,application/json" id="imp" hidden></label>` })}
  <main class="page" style="${secStyle('plans')}">
    ${plans.length ? `<div class="search">${icon('search')}<input class="input" id="q" placeholder="Buscar por nombre, cliente o dirección…"></div><div class="list" id="list"></div>`
      : emptyState('plans', 'Sin planos todavía', 'Crea tu primer plano eléctrico unifilar.', 'Nuevo plano', 'new')}
  </main>
  <button class="btn sec fab" id="fab" style="${secStyle('plans')}" data-testid="new-plan">${icon('plus')}Nuevo plano</button>`;

  const draw = (q = '') => {
    const ql = q.toLowerCase();
    const list = app.querySelector('#list');
    if (!list) return;
    const items = plans.filter((p) => !ql || `${p.name} ${p.client} ${p.address}`.toLowerCase().includes(ql));
    list.innerHTML = items.map((p) => {
      const syms = p.elements.filter((e) => e.type === 'symbol').length;
      return `<div class="card click accent" data-open="${p.id}" style="padding:0">
        <div style="height:130px;background:var(--canvas);border-bottom:1px solid var(--border);display:flex">${p.elements.length ? standaloneSvg(p.elements, { pad: 20 }).replace('<svg ', '<svg style="width:100%;height:100%" ') : `<div class="muted small" style="margin:auto">${icon('plan')} Lienzo vacío · toca para diseñar</div>`}</div>
        <div style="padding:12px 14px" class="row">
          <div style="min-width:0;flex:1"><h3 style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(p.name)}</h3>
          <div class="small muted">${esc(p.client || 'Sin cliente')} · ${esc(p.scale || '1:50')} · ${syms} símbolos · ${dateStr(p.updatedAt)}</div></div>
          <button class="icon-btn" data-more="${p.id}" aria-label="Opciones">${icon('more')}</button>
        </div></div>`;
    }).join('') || '<p class="muted">Sin resultados.</p>';
  };
  draw();
  app.querySelector('#q')?.addEventListener('input', (e) => draw(e.target.value));

  const create = async () => { const p = await newPlan(); if (p) location.hash = `#/plans/${p.id}`; };
  app.querySelector('#fab').onclick = create;
  app.querySelector('[data-action="new"]')?.addEventListener('click', create);
  if (params.get('new')) { history.replaceState(null, '', '#/plans'); create(); }

  app.addEventListener('click', async (e) => {
    const more = e.target.closest('[data-more]');
    if (more) {
      e.stopPropagation();
      const p = plans.find((x) => x.id === more.dataset.more);
      const act = await sheet({ title: p.name, sec: 'plans', confirm: '', cancel: 'Cerrar', html: `
        <button type="button" class="btn ghost block" data-a="dup">${icon('copy')}Duplicar</button>
        <button type="button" class="btn ghost block" data-a="exp">${icon('download')}Exportar archivo (.json)</button>
        <button type="button" class="btn ghost block" data-a="del" style="color:var(--danger)">${icon('trash')}Eliminar</button>`,
        onMount: (f, close) => f.addEventListener('click', (ev) => { const b = ev.target.closest('[data-a]'); if (b) close(b.dataset.a); }) });
      if (act === 'dup') { await db.put('plans', { ...structuredClone(p), id: uid(), name: `${p.name} (copia)` }); refresh(); }
      if (act === 'exp') download(`${slug(p.name)}.electrocad.json`, JSON.stringify({ app: 'ElectroCAD', kind: 'plan', plan: p }, null, 1), 'application/json');
      if (act === 'del' && await confirmSheet('Eliminar plano', `¿Eliminar "${p.name}"? No se puede deshacer.`)) { await db.del('plans', p.id); toast('Plano eliminado'); refresh(); }
      return;
    }
    const open = e.target.closest('[data-open]');
    if (open) location.hash = `#/plans/${open.dataset.open}`;
  });

  app.querySelector('#imp').addEventListener('change', async (e) => {
    const file = e.target.files[0];
    if (!file) return;
    try {
      const data = JSON.parse(await file.text());
      const p = data.plan || data;
      if (!Array.isArray(p.elements)) throw new Error();
      await db.put('plans', { ...p, id: uid() });
      toast('Plano importado');
      refresh();
    } catch { toast('El archivo no es un plano de ElectroCAD'); }
  });
}
