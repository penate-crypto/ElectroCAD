import { icon } from '../icons.js';
import { db, uid } from '../db.js';
import { topbar, esc, secStyle, sheet, field, select, confirmSheet, emptyState, dateStr, toast, fmt, num } from '../ui.js';
import { scheduleTotals, newCircuit, refreshCircuit, balancePhases, circuitsFromPlan, BREAKERS, AWG } from '../elec.js';
import { pdfOptions, printPages, loadPage } from '../pdf.js';

export const SYSTEMS = ['1F-3H 120/240V', '1F-2H 120V', '3F-4H 120/208V'];

export function loadForm(s = {}) {
  return `${field('Nombre del cuadro', 'name', s.name || '', { required: true, placeholder: 'Ej. Residencia López' })}
    ${field('Cliente', 'client', s.client || '')}${field('Dirección', 'address', s.address || '')}
    ${select('Sistema', 'system', SYSTEMS, s.system || SYSTEMS[0])}`;
}
export async function newLoad(extra = {}) {
  const v = await sheet({ title: 'Nuevo cuadro de carga', sec: 'loads', confirm: 'Crear', html: loadForm(extra), validate: (x) => (x.name ? '' : 'Escribe un nombre.') });
  if (!v) return null;
  const s = { id: uid(), reserve: 20, demand: 100, circuits: [], ...extra, ...v };
  await db.put('loads', s);
  return s;
}

export async function loadsList(app) {
  const list = await db.all('loads');
  app.innerHTML = `${topbar({ title: 'Cuadros de carga', sub: `${list.length} ${list.length === 1 ? 'cuadro' : 'cuadros'}`, sec: 'loads' })}
  <main class="page" style="${secStyle('loads')}">
    ${list.length ? `<div class="list">${list.map((s) => { const t = scheduleTotals(s); return `
      <a class="card click accent" href="#/loads/${s.id}" style="text-decoration:none;color:inherit">
        <div class="row"><div class="iconbox">${icon('loads')}</div><div style="min-width:0;flex:1"><h3 style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(s.name)}</h3><div class="small muted">${esc(s.client || 'Sin cliente')} · ${dateStr(s.updatedAt)}</div></div></div>
        <div class="grid3" style="margin-top:12px">
          <div class="metric"><div class="v" style="font-size:17px">${s.circuits.length}</div><div class="l">Circuitos</div></div>
          <div class="metric"><div class="v" style="font-size:17px">${fmt(t.demand)}</div><div class="l">VA demanda</div></div>
          <div class="metric"><div class="v" style="font-size:17px">${fmt(t.current, 1)}</div><div class="l">Amperios</div></div></div>
        <div class="row" style="margin-top:10px"><span class="tag">${esc(s.system)}</span>${s.planId ? `<span class="tag">${icon('link', 'ic" style="width:14px;height:14px')} Desde plano</span>` : ''}</div></a>`; }).join('')}</div>`
      : emptyState('loads', 'Sin cuadros de carga', 'Crea uno desde cero o genéralo automáticamente desde un plano.', 'Nuevo cuadro', 'new')}
  </main>
  <button class="btn sec fab" id="fab" style="${secStyle('loads')}">${icon('plus')}Nuevo cuadro</button>`;
  const create = async () => { const s = await newLoad(); if (s) location.hash = `#/loads/${s.id}`; };
  app.querySelector('#fab').onclick = create;
  app.querySelector('[data-action="new"]')?.addEventListener('click', create);
}

export async function loadDetail(app, id, params) {
  const s = await db.get('loads', id);
  if (!s) { location.hash = '#/loads'; return; }
  s.circuits ||= [];
  let tab = params.get('tab') || 'circuits';
  const persist = () => db.put('loads', s);

  const render = () => {
    const t = scheduleTotals(s);
    const pa = t.a + t.b ? t.a / (t.a + t.b) * 100 : 50;
    const ub = t.unbalance <= 5 ? 'ok' : t.unbalance <= 10 ? 'warn' : 'err';
    app.innerHTML = `${topbar({ title: s.name, sub: `${esc(s.client || 'Sin cliente')} · ${esc(s.system)}`, back: '#/loads', sec: 'loads', actions: `
      <button class="icon-btn" id="pdf" aria-label="Exportar PDF">${icon('pdf')}</button><button class="icon-btn" id="more" aria-label="Más opciones">${icon('more')}</button>` })}
    <main class="page stack" style="${secStyle('loads')}">
      <div class="card accent">
        <div class="metrics">
          <div class="metric"><div class="v">${fmt(t.installed)}<small>VA</small></div><div class="l">Carga instalada</div></div>
          <div class="metric em"><div class="v">${fmt(t.demand)}<small>VA</small></div><div class="l">Demanda</div></div>
          <div class="metric"><div class="v">${fmt(t.current, 1)}<small>A</small></div><div class="l">Corriente total</div></div>
          <div class="metric"><div class="v">${fmt(t.unbalance, 1)}<small>%</small></div><div class="l">Desbalance</div></div>
        </div>
        <div class="row small" style="margin-top:12px"><b>Fase A</b><span class="mono muted">${fmt(t.a)} VA · ${fmt(t.ampsA, 1)} A</span><span class="spacer"></span><span class="mono muted">${fmt(t.ampsB, 1)} A · ${fmt(t.b)} VA</span><b>Fase B</b></div>
        <div class="bar" style="margin-top:6px"><div style="width:${pa}%;background:var(--sec)"></div><div style="flex:1;background:var(--primary)"></div></div>
        <div style="margin-top:8px"><span class="tag ${ub}">${ub === 'ok' ? 'Fases equilibradas' : ub === 'warn' ? 'Desbalance moderado' : 'Desbalance alto: equilibra las fases'}</span></div>
      </div>
      <div class="seg" id="tabs">
        <button data-tab="circuits" class="${tab === 'circuits' ? 'on' : ''}">${icon('list')}Circuitos</button>
        <button data-tab="board" class="${tab === 'board' ? 'on' : ''}">${icon('grid')}Tablero</button>
        <button data-tab="analysis" class="${tab === 'analysis' ? 'on' : ''}">${icon('chart')}Análisis</button>
      </div>
      <div id="tab">${tab === 'circuits' ? circuitsTab(t) : tab === 'board' ? boardTab(t) : analysisTab(t)}</div>
    </main>
    ${tab === 'circuits' ? `<button class="btn sec fab" id="add" style="${secStyle('loads')}">${icon('plus')}Agregar circuito</button>` : ''}`;
    bind();
  };

  const circuitsTab = (t) => `
    ${s.circuits.length ? `<div class="table-wrap"><table class="t"><thead><tr><th>Cto.</th><th>Descripción</th><th class="num">VA</th><th class="num">V</th><th class="num">I (A)</th><th>Fase</th><th class="num">Breaker</th><th class="num">AWG</th></tr></thead><tbody>
      ${s.circuits.map((c, i) => `<tr data-edit="${i}"><td class="mono"><b>${esc(c.num)}</b></td><td style="white-space:normal;min-width:160px">${esc(c.desc)}</td><td class="num">${fmt(c.va)}</td><td class="num">${c.volts}</td><td class="num">${fmt(c.va / c.volts, 1)}</td><td><span class="tag">${c.phase}</span></td><td class="num">${c.breaker} A${c.poles > 1 ? ` ${c.poles}P` : ''}</td><td class="num">${esc(c.awg)}</td></tr>`).join('')}
      <tr class="total"><td colspan="2">Total</td><td class="num">${fmt(t.installed)}</td><td></td><td class="num">${fmt(t.current, 1)}</td><td></td><td class="num">${t.mainBreaker} A</td><td class="num">${t.feeder}</td></tr></tbody></table></div>
      <p class="small muted">Toca un circuito para editarlo.</p>`
      : `<div class="card empty" style="${secStyle('loads')}"><b>Sin circuitos</b><p>Agrega circuitos a mano o impórtalos desde un plano eléctrico.</p><button class="btn ghost" id="from-plan">${icon('plan')}Importar desde un plano</button></div>`}
    <div class="card accent" style="margin-top:14px">
      <div class="card-title">Factores de diseño</div>
      <div class="grid2">
        <label class="field"><span>Reserva (%)</span><input class="input mono" id="reserve" inputmode="decimal" value="${s.reserve}"></label>
        <label class="field"><span>Factor de demanda (%)</span><input class="input mono" id="demand" inputmode="decimal" value="${s.demand}"></label>
      </div>
      <div style="margin-top:10px">
        <div class="kv"><span>Subtotal instalado</span><b>${fmt(t.installed)} VA</b></div>
        <div class="kv"><span>Reserva</span><b>${fmt(t.reserve)} VA</b></div>
        <div class="kv"><span>Total con reserva</span><b>${fmt(t.withReserve)} VA</b></div>
        <div class="kv big"><span>Demanda de diseño</span><b>${fmt(t.demand)} VA</b></div>
      </div>
      <div class="row wrap" style="margin-top:10px"><button class="btn ghost small" id="balance">${icon('sync')}Equilibrar fases</button>${s.circuits.length ? `<button class="btn ghost small" id="from-plan">${icon('plan')}Importar de plano</button>` : ''}</div>
    </div>`;

  const boardTab = (t) => {
    const slots = Math.max(t.panel, t.spaces);
    const left = [], right = [];
    let li = 0, ri = 0;
    s.circuits.forEach((c, i) => {
      const cell = `<div class="brk ${c.phase}" data-edit="${i}" style="grid-row:span ${c.poles > 1 && false ? 2 : 1}"><span class="n">${esc(c.num)}</span><span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${esc(c.desc)}</span><span class="a">${c.breaker}A${c.poles > 1 ? `·${c.poles}P` : ''}</span></div>`;
      if (li <= ri) { left.push(cell); li += c.poles; } else { right.push(cell); ri += c.poles; }
    });
    while (left.length + right.length < Math.ceil(slots / 1)) (left.length <= right.length ? left : right).push('<div class="brk free"><span class="n">—</span>Espacio libre</div>');
    const rows = Math.max(left.length, right.length);
    let cells = '';
    for (let i = 0; i < rows; i++) cells += `<div style="grid-column:1">${left[i] || ''}</div><div style="grid-column:3">${right[i] || ''}</div>`;
    return `<div class="card accent stack">
      <div class="row"><b>Tablero de ${t.panel} espacios</b><span class="spacer"></span><span class="tag">Principal ${t.mainBreaker} A</span></div>
      <div class="board"><div class="bus"></div>${cells}</div>
      <div class="row wrap small muted" style="justify-content:center"><span class="tag">A</span> Fase A <span class="tag" style="--sec:var(--primary)">B</span> Fase B <span class="tag warn">AB</span> Bifásico (240 V)</div></div>`;
  };

  const analysisTab = (t) => {
    const warn = [];
    if (t.unbalance > 10) warn.push(['err', `Desbalance de ${fmt(t.unbalance, 1)} %: usa "Equilibrar fases".`]);
    s.circuits.forEach((c) => { const i = c.va / c.volts; if (i > c.breaker * 0.8) warn.push(['warn', `${c.num}: ${fmt(i, 1)} A supera el 80 % del breaker de ${c.breaker} A.`]); });
    if (t.spaces > t.panel) warn.push(['err', 'Los circuitos no caben en el tablero.']);
    const row = (ic, l, v) => `<div class="kv"><span class="row">${icon(ic, 'ic" style="width:18px;height:18px;color:var(--sec)')}${l}</span><b>${v}</b></div>`;
    return `<div class="card accent">
      <div class="card-title">Recomendaciones</div>
      ${row('bolt', 'Breaker principal', `${t.mainBreaker} A`)}
      ${row('conduit', 'Acometida (Cu THHN 75 °C)', `${t.feeder} AWG`)}
      ${row('magnet', 'Conductor de tierra', `${t.ground} AWG`)}
      ${row('grid', 'Tablero sugerido', `${t.panel} espacios`)}
      ${row('list', 'Espacios ocupados', `${t.spaces} de ${t.panel}`)}
      ${row('chart', 'Corriente de diseño', `${fmt(t.current, 1)} A`)}
    </div>
    <div class="card" style="margin-top:12px"><div class="card-title">Revisión</div>
      ${warn.length ? warn.map(([k, m]) => `<div style="margin:6px 0"><span class="tag ${k}">${k === 'err' ? 'Atención' : 'Aviso'}</span> <span class="small">${esc(m)}</span></div>`).join('') : '<span class="tag ok">Sin observaciones</span> <span class="small">El cuadro cumple los criterios básicos.</span>'}
      <p class="small muted" style="margin-bottom:0">Criterios: breaker = I × 1.25 al tamaño comercial siguiente; calibre por ampacidad de cobre THHN a 75 °C. Verifica siempre con la norma local.</p></div>`;
  };

  function bind() {
    const $ = (q) => app.querySelector(q);
    $('#tabs').onclick = (e) => { const b = e.target.closest('[data-tab]'); if (b) { tab = b.dataset.tab; history.replaceState(null, '', `#/loads/${s.id}?tab=${tab}`); render(); } };
    $('#add') && ($('#add').onclick = () => editCircuit(-1));
    app.querySelectorAll('[data-edit]').forEach((r) => { r.onclick = () => editCircuit(+r.dataset.edit); });
    const fac = (sel, key) => { const el = $(sel); if (el) el.onchange = async () => { s[key] = num(el.value, s[key]); await persist(); render(); }; };
    fac('#reserve', 'reserve'); fac('#demand', 'demand');
    $('#balance') && ($('#balance').onclick = async () => { balancePhases(s.circuits); await persist(); toast('Fases equilibradas'); render(); });
    app.querySelectorAll('#from-plan').forEach((b) => { b.onclick = importFromPlan; });
    $('#pdf').onclick = async () => { const o = await pdfOptions('PDF del cuadro de carga', 'loads'); if (o) printPages(s.name, [loadPage(s, o)], o); };
    $('#more').onclick = async () => {
      const act = await sheet({ title: s.name, sec: 'loads', confirm: '', cancel: 'Cerrar', html: `
        <button type="button" class="btn ghost block" data-a="edit">${icon('edit')}Editar datos</button>
        <button type="button" class="btn ghost block" data-a="plan">${icon('plan')}Importar circuitos desde un plano</button>
        <button type="button" class="btn ghost block" data-a="dup">${icon('copy')}Duplicar</button>
        <button type="button" class="btn ghost block" data-a="del" style="color:var(--danger)">${icon('trash')}Eliminar</button>`,
        onMount: (f, close) => f.addEventListener('click', (ev) => { const b = ev.target.closest('[data-a]'); if (b) close(b.dataset.a); }) });
      if (act === 'edit') { const v = await sheet({ title: 'Datos del cuadro', sec: 'loads', html: loadForm(s) }); if (v) { Object.assign(s, v); await persist(); render(); } }
      if (act === 'plan') importFromPlan();
      if (act === 'dup') { const c = { ...structuredClone(s), id: uid(), name: `${s.name} (copia)` }; await db.put('loads', c); location.hash = `#/loads/${c.id}`; }
      if (act === 'del' && await confirmSheet('Eliminar cuadro', `¿Eliminar "${s.name}"?`)) { await db.del('loads', s.id); location.hash = '#/loads'; }
    };
  }

  async function importFromPlan() {
    const plans = await db.all('plans');
    if (!plans.length) { toast('No hay planos guardados'); return; }
    const v = await sheet({ title: 'Importar desde plano', sec: 'loads', confirm: 'Importar', html: `${select('Plano', 'plan', plans.map((p) => [p.id, p.name]), s.planId || plans[0].id)}
      <label class="row small"><input type="checkbox" name="replace" checked> Reemplazar los circuitos actuales</label>
      <p class="small muted" style="margin:0">Se agrupan por el circuito asignado a cada símbolo; los que no tienen circuito se agrupan automáticamente (iluminación ≤ 1 500 VA, tomacorrientes ≤ 1 440 VA).</p>` });
    if (!v) return;
    const p = plans.find((x) => x.id === v.plan);
    const cs = circuitsFromPlan(p.elements);
    if (!cs.length) { toast('Ese plano no tiene cargas con potencia'); return; }
    s.circuits = v.replace ? cs : [...s.circuits, ...cs];
    s.planId = p.id;
    await persist();
    toast(`${cs.length} circuitos importados`);
    render();
  }

  async function editCircuit(i) {
    const isNew = i < 0;
    const c = isNew ? newCircuit(`C-${s.circuits.length + 1}`, '', 0, 120) : s.circuits[i];
    const v = await sheet({
      title: isNew ? 'Nuevo circuito' : `Circuito ${c.num}`, sec: 'loads', confirm: isNew ? 'Agregar' : 'Guardar',
      extra: isNew ? '' : `<button type="button" class="btn ghost" data-del style="color:var(--danger)">${icon('trash')}</button>`,
      html: `<div class="grid2">${field('Número', 'num', c.num, { mono: true })}${select('Voltaje', 'volts', [[120, '120 V (1 polo)'], [240, '240 V (2 polos)'], [208, '208 V (2 polos)']], c.volts)}</div>
        ${field('Descripción', 'desc', c.desc, { placeholder: 'Ej. Iluminación sala y comedor' })}
        ${field('Carga (VA)', 'va', c.va || '', { type: 'number', step: '1' })}
        <div class="formula" id="calc-i"></div>
        <label class="row small"><input type="checkbox" name="auto" ${c.autoBreaker !== false ? 'checked' : ''}> Breaker y calibre automáticos</label>
        <div class="grid2">${select('Breaker', 'breaker', BREAKERS.map((b) => [b, `${b} A`]), c.breaker)}${select('Calibre (AWG)', 'awg', AWG.map((a) => [a.awg, `${a.awg} AWG`]), c.awg)}</div>
        ${select('Fase', 'phase', [['A', 'Fase A'], ['B', 'Fase B'], ['AB', 'A + B (bifásico)']], c.phase)}`,
      validate: (x) => (x.va > 0 ? '' : 'La carga debe ser mayor que 0.'),
      onMount(form, close) {
        const upd = () => {
          const va = num(form.elements.va.value), vv = num(form.elements.volts.value, 120);
          const tmp = refreshCircuit({ va, volts: vv });
          form.querySelector('#calc-i').textContent = va ? `I = ${fmt(va / vv, 2)} A  →  breaker ${tmp.breaker} A · ${tmp.awg} AWG` : 'Escribe la carga para calcular la corriente.';
          if (form.elements.auto.checked) { form.elements.breaker.value = tmp.breaker; form.elements.awg.value = tmp.awg; }
          if (vv >= 208) form.elements.phase.value = 'AB';
        };
        form.addEventListener('input', upd); upd();
        form.querySelector('[data-del]')?.addEventListener('click', () => close({ __del: true }));
      }
    });
    if (!v) return;
    if (v.__del) { s.circuits.splice(i, 1); await persist(); render(); return; }
    Object.assign(c, { num: v.num || c.num, desc: v.desc, va: v.va, volts: num(v.volts, 120), autoBreaker: v.auto, breaker: num(v.breaker), awg: v.awg, phase: v.phase });
    c.poles = c.volts >= 208 ? 2 : 1;
    if (v.auto) refreshCircuit(c);
    if (isNew) s.circuits.push(c);
    await persist();
    render();
  }

  render();
}
