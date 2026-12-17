// Editor de planos eléctricos unifilares (SVG + Pointer Events: ratón, lápiz y táctil).
import { icon } from '../icons.js';
import { db, uid, getSettings, saveSettings } from '../db.js';
import { topbar, esc, secStyle, sheet, toast, download, slug, fmt, num, emptyState } from '../ui.js';
import { SYMBOLS, CATEGORIES, getSymbol, symbolPreview, nextControlLetter } from '../symbols.js';
import { sceneSvg, SEGMENT_TYPES, bounds, len, standaloneSvg, resolveVars, conduitCtrl, layerOf } from '../render.js';
import { pdfOptions, printPages, planPage } from '../pdf.js';
import { planForm } from './plans.js';
import { circuitsFromPlan, materialsFromPlan, scheduleTotals } from '../elec.js';

const TOOLS = [
  ['select', 'Selec.', 'select', 'Toca un elemento para seleccionarlo y arrástralo para moverlo. Arrastra en vacío para desplazar el plano.'],
  ['wall', 'Muro', 'wall', 'Arrastra para dibujar un muro. Se alinea solo en horizontal/vertical y se une a los extremos cercanos.'],
  ['door', 'Puerta', 'door', 'Arrastra sobre un muro, del marco al otro lado de la puerta.'],
  ['window', 'Ventana', 'window', 'Arrastra sobre un muro para colocar una ventana.'],
  ['conduit', 'Tubo', 'conduit', 'Arrastra de un símbolo a otro para trazar la tubería (se pega a los símbolos).'],
  ['dim', 'Cota', 'hash', 'Arrastra para acotar una distancia (1 cuadro = 25 cm).'],
  ['text', 'Texto', 'text', 'Toca donde quieras escribir el nombre de un cuarto o una nota.'],
  ['symbol', 'Símbolo', 'symbols', 'Elige un símbolo abajo y toca el plano para colocarlo.']
];

export async function editor(app, id) {
  const plan = await db.get('plans', id);
  if (!plan) {
    app.innerHTML = `${topbar({ title: 'Plano no encontrado', back: '#/plans', sec: 'plans' })}<main class="page">${emptyState('plans', 'Plano no encontrado', 'Puede que se haya eliminado.', '', '')}<div style="text-align:center"><a class="btn" href="#/plans">Volver a planos</a></div></main>`;
    return;
  }
  plan.elements = Array.isArray(plan.elements) ? plan.elements.filter((e) => e && e.id && e.type) : [];
  const S = getSettings();
  const st = {
    tool: 'select', sym: 'LAMP', mount: 'ceiling', homeRun: false, curve: true, wallThick: 15, textStyle: 'room', circuit: '',
    sel: null, temp: null, view: { x: 60, y: 60, k: 1 }, hidden: {}, snap: S.snap !== false, grid: S.gridSize || 25, showGrid: true,
    drag: null, pinch: null, draft: null, snapMark: null, undo: [], redo: [], dirty: false, editingSnapshot: false
  };

  app.innerHTML = `<div class="editor" style="${secStyle('plans')}">
    ${topbar({ title: plan.name, sub: `<span id="status">${esc(plan.client || 'Plano eléctrico')} · ${esc(plan.scale || '1:50')}</span>`, back: '#/plans', sec: 'plans', actions: `
      <button class="icon-btn" id="undo" aria-label="Deshacer" title="Deshacer (Ctrl+Z)">${icon('undo')}</button>
      <button class="icon-btn" id="redo" aria-label="Rehacer" title="Rehacer (Ctrl+Y)">${icon('redo')}</button>
      <button class="icon-btn" id="export" aria-label="Exportar" title="Exportar PDF / imagen">${icon('pdf')}</button>
      <button class="icon-btn" id="more" aria-label="Más opciones">${icon('more')}</button>` })}
    <div class="ed-body">
      <div class="ed-canvas-wrap" id="wrap">
        <svg id="plan-svg" xmlns="http://www.w3.org/2000/svg" role="application" aria-label="Lienzo del plano" data-testid="plan-canvas">
          <defs>
            <pattern id="gmin" width="${st.grid}" height="${st.grid}" patternUnits="userSpaceOnUse"><path d="M${st.grid} 0H0V${st.grid}" fill="none" stroke="var(--grid)" stroke-width="1"/></pattern>
            <pattern id="gmaj" width="${st.grid * 4}" height="${st.grid * 4}" patternUnits="userSpaceOnUse"><rect width="${st.grid * 4}" height="${st.grid * 4}" fill="url(#gmin)"/><path d="M${st.grid * 4} 0H0V${st.grid * 4}" fill="none" stroke="var(--grid-major)" stroke-width="1.2"/></pattern>
          </defs>
          <g id="scene"><rect id="gridrect" x="-20000" y="-20000" width="40000" height="40000" fill="url(#gmaj)"/><g id="els"></g><g id="overlay" pointer-events="none"></g><g id="handles"></g></g>
        </svg>
        <div class="ed-rail" id="rail">${TOOLS.map(([k, label, ic]) => `<button class="icon-btn" data-tool="${k}" title="${label}" aria-label="${label}" data-testid="tool-${k}">${icon(ic)}<span>${label}</span></button>`).join('')}</div>
        <div class="ed-opts" id="opts"></div>
        <div class="ed-zoom"><button class="icon-btn" id="zout" aria-label="Alejar" style="background:var(--surface);border:1px solid var(--border)">${icon('zoomOut')}</button>
          <span class="pill" id="zpill">100%</span>
          <button class="icon-btn" id="zin" aria-label="Acercar" style="background:var(--surface);border:1px solid var(--border)">${icon('zoomIn')}</button>
          <button class="icon-btn" id="zfit" aria-label="Ajustar a pantalla" style="background:var(--surface);border:1px solid var(--border)">${icon('fit')}</button></div>
        <div class="ed-palette hidden" id="palette"></div>
        <div id="hint" class="card small" style="position:absolute;left:50%;top:50%;transform:translate(-50%,-50%);max-width:300px;text-align:center;pointer-events:none;opacity:.95"></div>
      </div>
      <aside class="ed-props hidden" id="props"></aside>
    </div></div>`;

  const $ = (q) => app.querySelector(q);
  const svg = $('#plan-svg'), scene = $('#scene'), elsG = $('#els'), overlay = $('#overlay'), handlesG = $('#handles'), props = $('#props');
  const byId = (i) => plan.elements.find((e) => e.id === i);

  // ---------- Vista ----------
  const applyView = () => {
    scene.setAttribute('transform', `translate(${st.view.x} ${st.view.y}) scale(${st.view.k})`);
    $('#zpill').textContent = `${Math.round(st.view.k * 100)}%`;
    drawOverlay();
  };
  const toWorld = (cx, cy) => { const r = svg.getBoundingClientRect(); return { x: (cx - r.left - st.view.x) / st.view.k, y: (cy - r.top - st.view.y) / st.view.k }; };
  const zoomAt = (cx, cy, factor) => {
    const r = svg.getBoundingClientRect(), v = st.view;
    const k = Math.min(8, Math.max(0.1, v.k * factor));
    const wx = (cx - r.left - v.x) / v.k, wy = (cy - r.top - v.y) / v.k;
    v.x = cx - r.left - wx * k; v.y = cy - r.top - wy * k; v.k = k;
    applyView();
  };
  const fit = () => {
    const r = svg.getBoundingClientRect();
    if (!plan.elements.length) { st.view = { x: r.width * 0.15, y: r.height * 0.15, k: r.width < 600 ? 0.8 : 1 }; applyView(); return; }
    const b = bounds(plan.elements, 60);
    const k = Math.min(r.width / b.w, r.height / b.h, 2.5);
    st.view = { k, x: (r.width - b.w * k) / 2 - b.x * k, y: (r.height - b.h * k) / 2 - b.y * k };
    applyView();
  };

  // ---------- Dibujo ----------
  let raf = 0;
  const draw = () => { cancelAnimationFrame(raf); raf = requestAnimationFrame(() => { drawEls(); drawOverlay(); }); };
  const displayEls = () => (st.temp ? plan.elements.map((e) => (e.id === st.temp.id ? st.temp : e)) : plan.elements);
  function drawEls() {
    elsG.innerHTML = sceneSvg(displayEls(), { interactive: true, hidden: st.hidden });
    $('#hint').classList.toggle('hidden', plan.elements.length > 0 || st.tool !== 'select');
    $('#hint').innerHTML = `<b>Plano vacío</b><br>Usa <b>Muro</b> para dibujar las paredes y <b>Símbolo</b> para colocar focos, apagadores y tomacorrientes.`;
  }
  function drawOverlay() {
    const k = st.view.k;
    let o = '', h = '';
    const el = st.sel ? (st.temp?.id === st.sel ? st.temp : byId(st.sel)) : null;
    if (el) {
      if (SEGMENT_TYPES.includes(el.type)) {
        if (el.type === 'conduit') { const c = conduitCtrl(el); o += `<path d="M${el.x1} ${el.y1}Q${c.x} ${c.y} ${el.x2} ${el.y2}" fill="none" stroke="var(--c-sel)" stroke-opacity=".35" stroke-width="${12 / k}"/>`; }
        else o += `<line x1="${el.x1}" y1="${el.y1}" x2="${el.x2}" y2="${el.y2}" stroke="var(--c-sel)" stroke-opacity=".3" stroke-width="${(el.thick || 6) + 12 / k}" stroke-linecap="round"/>`;
        [1, 2].forEach((n) => { h += `<circle data-handle="${n}" cx="${el['x' + n]}" cy="${el['y' + n]}" r="${9 / k}" fill="var(--surface)" stroke="var(--c-sel)" stroke-width="${2.5 / k}" style="cursor:grab"/>`; });
        if (['wall', 'door', 'window'].includes(el.type)) o += lenLabel(el, k);
      } else {
        o += `<circle cx="${el.x1}" cy="${el.y1}" r="${(el.type === 'text' ? 34 : 26) * (el.scale || 1)}" fill="var(--c-sel)" fill-opacity=".08" stroke="var(--c-sel)" stroke-width="${2 / k}" stroke-dasharray="${6 / k} ${4 / k}"/>`;
      }
    }
    if (st.draft) {
      const d = st.draft;
      o += `<line x1="${d.x1}" y1="${d.y1}" x2="${d.x2}" y2="${d.y2}" stroke="var(--c-sel)" stroke-width="${st.tool === 'wall' ? st.wallThick : 2.5}" stroke-opacity="${st.tool === 'wall' ? 0.45 : 0.9}" stroke-linecap="square" ${st.tool === 'conduit' && st.mount === 'floor' ? `stroke-dasharray="${12} ${7}"` : ''}/>`;
      o += lenLabel(d, k);
      o += `<circle cx="${d.x1}" cy="${d.y1}" r="${4 / k}" fill="var(--c-sel)"/>`;
    }
    if (st.snapMark) o += `<circle cx="${st.snapMark.x}" cy="${st.snapMark.y}" r="${10 / k}" fill="none" stroke="var(--success)" stroke-width="${2.5 / k}"/>`;
    overlay.innerHTML = o;
    handlesG.innerHTML = h;
  }
  function lenLabel(e, k) {
    const L = len(e), mx = (e.x1 + e.x2) / 2, my = (e.y1 + e.y2) / 2;
    if (L < 5) return '';
    return `<g transform="translate(${mx} ${my}) scale(${1 / k})"><rect x="-34" y="-30" width="68" height="20" rx="6" fill="var(--text)" opacity=".85"/><text y="-16" text-anchor="middle" font-size="12" font-family="JetBrains Mono, monospace" fill="var(--bg)">${(L / 100).toFixed(2)} m</text></g>`;
  }

  // ---------- Historial y guardado ----------
  let saveTimer = 0;
  const status = $('#status');
  const save = async () => {
    clearTimeout(saveTimer);
    if (!st.dirty) return;
    st.dirty = false;
    try { await db.put('plans', plan); status.textContent = `Guardado · ${plan.elements.length} elementos`; }
    catch (e) { status.textContent = 'Error al guardar'; toast('No se pudo guardar: ' + e.message); }
  };
  const scheduleSave = () => { st.dirty = true; status.textContent = 'Guardando…'; clearTimeout(saveTimer); saveTimer = setTimeout(save, 450); };
  const snapshot = () => { st.undo.push(JSON.stringify(plan.elements)); if (st.undo.length > 100) st.undo.shift(); st.redo = []; };
  const changed = () => { draw(); renderProps(); updateHistoryBtns(); scheduleSave(); };
  const commit = (fn) => { snapshot(); fn(); changed(); };
  const restore = (json) => { plan.elements = JSON.parse(json); if (st.sel && !byId(st.sel)) st.sel = null; changed(); };
  const undo = () => { if (!st.undo.length) return; st.redo.push(JSON.stringify(plan.elements)); restore(st.undo.pop()); };
  const redo = () => { if (!st.redo.length) return; st.undo.push(JSON.stringify(plan.elements)); restore(st.redo.pop()); };
  const updateHistoryBtns = () => { $('#undo').disabled = !st.undo.length; $('#redo').disabled = !st.redo.length; };

  // ---------- Imán (snap) ----------
  function snapPt(p, excludeId) {
    const r = 16 / st.view.k;
    let best = null, bd = r;
    plan.elements.forEach((e) => {
      if (e.id === excludeId || st.hidden[layerOf(e)]) return;
      const pts = SEGMENT_TYPES.includes(e.type) ? [[e.x1, e.y1], [e.x2, e.y2]] : e.type === 'symbol' ? [[e.x1, e.y1]] : [];
      pts.forEach(([x, y]) => { const d = Math.hypot(p.x - x, p.y - y); if (d < bd) { bd = d; best = { x, y, hit: true }; } });
    });
    if (best) return best;
    if (st.snap) { const g = st.grid / 2; return { x: Math.round(p.x / g) * g, y: Math.round(p.y / g) * g }; }
    return { x: p.x, y: p.y };
  }
  const ortho = (a, b) => {
    const dx = b.x - a.x, dy = b.y - a.y, ang = Math.abs(Math.atan2(dy, dx) * 180 / Math.PI);
    if (ang < 7 || ang > 173) return { x: b.x, y: a.y };
    if (Math.abs(ang - 90) < 7) return { x: a.x, y: b.y };
    return b;
  };

  // ---------- Selección y herramientas ----------
  const select = (i) => { st.sel = i; drawOverlay(); renderProps(); };
  const setTool = (t) => {
    st.tool = t; st.draft = null;
    app.querySelectorAll('[data-tool]').forEach((b) => b.classList.toggle('active', b.dataset.tool === t));
    svg.classList.toggle('tool-select', t === 'select');
    $('#palette').classList.toggle('hidden', t !== 'symbol');
    renderOpts(); drawEls(); renderProps();
  };

  function renderOpts() {
    const chip = (on, a, label) => `<button class="chip ${on ? 'on' : ''}" data-opt="${a}">${label}</button>`;
    let h = chip(st.snap, 'snap', `${icon('magnet', 'ic" style="width:15px;height:15px')}Imán`);
    if (st.tool === 'wall') h += [10, 15, 20, 25].map((t) => chip(st.wallThick === t, `thick:${t}`, `${t} cm`)).join('');
    if (st.tool === 'conduit') h += chip(st.mount === 'ceiling', 'mount:ceiling', 'Techo') + chip(st.mount === 'floor', 'mount:floor', 'Piso') + chip(st.homeRun, 'home', 'Retorno ▸') + chip(st.curve, 'curve', 'Curvo') + `<input class="input mono" id="optcirc" placeholder="Circuito" value="${esc(st.circuit)}" style="width:96px;min-height:30px;height:30px;padding:4px 10px;font-size:13px">`;
    if (st.tool === 'text') h += chip(st.textStyle === 'room', 'tstyle:room', 'Cuarto') + chip(st.textStyle === 'note', 'tstyle:note', 'Nota');
    $('#opts').innerHTML = h;
    $('#optcirc')?.addEventListener('input', (e) => { st.circuit = e.target.value.trim(); });
  }
  $('#opts').addEventListener('click', (e) => {
    const b = e.target.closest('[data-opt]'); if (!b) return;
    const [k, v] = b.dataset.opt.split(':');
    if (k === 'snap') { st.snap = !st.snap; saveSettings({ snap: st.snap }); }
    if (k === 'thick') st.wallThick = +v;
    if (k === 'mount') st.mount = v;
    if (k === 'home') st.homeRun = !st.homeRun;
    if (k === 'curve') st.curve = !st.curve;
    if (k === 'tstyle') st.textStyle = v;
    renderOpts();
  });

  function renderPalette() {
    $('#palette').innerHTML = Object.entries(CATEGORIES).map(([ck, c]) =>
      `<div style="writing-mode:vertical-rl;transform:rotate(180deg);font-size:9.5px;font-weight:700;text-transform:uppercase;color:var(--muted);letter-spacing:.06em;flex:none;text-align:center">${c.name}</div>` +
      SYMBOLS.filter((s) => s.cat === ck).map((s) => `<button class="sym-btn ${st.sym === s.type ? 'on' : ''}" data-sym="${s.type}" title="${esc(s.name)}" data-testid="sym-${s.type}">${symbolPreview(s.type, 34)}<span>${esc(s.short)}</span></button>`).join('')).join('');
  }
  $('#palette').addEventListener('click', (e) => {
    const b = e.target.closest('[data-sym]'); if (!b) return;
    st.sym = b.dataset.sym;
    app.querySelectorAll('[data-sym]').forEach((x) => x.classList.toggle('on', x === b));
  });
  $('#rail').addEventListener('click', (e) => { const b = e.target.closest('[data-tool]'); if (b) setTool(b.dataset.tool); });

  function addElement(el) { commit(() => { plan.elements.push(el); }); select(el.id); }

  async function placeText(p) {
    const v = await sheet({ title: st.textStyle === 'room' ? 'Nombre del cuarto' : 'Nota', sec: 'plans', confirm: 'Agregar',
      html: `<input class="input" name="text" placeholder="${st.textStyle === 'room' ? 'Ej. Sala, Cocina, Dormitorio 1' : 'Texto'}" list="rooms"><datalist id="rooms">${['Sala', 'Comedor', 'Cocina', 'Dormitorio 1', 'Dormitorio 2', 'Baño', 'Lavandería', 'Garaje', 'Pasillo', 'Estudio', 'Patio'].map((x) => `<option value="${x}">`).join('')}</datalist>`,
      validate: (x) => (x.text ? '' : 'Escribe el texto.') });
    if (v) addElement({ id: uid(), type: 'text', x1: p.x, y1: p.y, text: v.text, style: st.textStyle });
  }
  function placeSymbol(p) {
    const s = getSymbol(st.sym);
    addElement({ id: uid(), type: 'symbol', sym: s.type, x1: p.x, y1: p.y, rot: 0, watts: s.watts || 0, ctrl: s.isSwitch ? nextControlLetter(plan.elements.filter((e) => getSymbol(e.sym).isSwitch)) : '', circuit: '', label: s.label || '' });
  }

  // ---------- Gestos ----------
  const pointers = new Map();
  const cancelDrag = () => { st.drag = null; st.temp = null; st.draft = null; st.snapMark = null; svg.classList.remove('panning'); draw(); };
  svg.addEventListener('pointerdown', (e) => {
    svg.setPointerCapture?.(e.pointerId);
    pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
    if (pointers.size === 2) {
      cancelDrag();
      const [a, b] = [...pointers.values()];
      st.pinch = { d: Math.hypot(a.x - b.x, a.y - b.y) || 1, cx: (a.x + b.x) / 2, cy: (a.y + b.y) / 2, v: { ...st.view } };
      return;
    }
    if (pointers.size > 2) return;
    const w = toWorld(e.clientX, e.clientY);
    const base = { sx: e.clientX, sy: e.clientY, vx: st.view.x, vy: st.view.y };
    if (e.button === 1 || e.button === 2) { st.drag = { mode: 'pan', ...base }; return; }
    if (st.tool === 'select') {
      const hd = e.target.closest('[data-handle]');
      if (hd && st.sel) { st.drag = { mode: 'handle', n: hd.dataset.handle, ...base }; return; }
      const g = e.target.closest('[data-id]');
      if (g) { select(g.dataset.id); st.drag = { mode: 'move', start: w, orig: { ...byId(g.dataset.id) }, moved: false, ...base }; return; }
      select(null);
      st.drag = { mode: 'pan', ...base };
      return;
    }
    if (SEGMENT_TYPES.includes(st.tool)) {
      const p = snapPt(w);
      st.draft = { x1: p.x, y1: p.y, x2: p.x, y2: p.y };
      st.drag = { mode: 'draft', ...base };
      drawOverlay();
      return;
    }
    st.drag = { mode: 'tap', w, ...base };
  });

  svg.addEventListener('pointermove', (e) => {
    if (!pointers.has(e.pointerId)) return;
    pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
    if (st.pinch && pointers.size >= 2) {
      const [a, b] = [...pointers.values()];
      const d = Math.hypot(a.x - b.x, a.y - b.y), cx = (a.x + b.x) / 2, cy = (a.y + b.y) / 2;
      const r = svg.getBoundingClientRect(), v0 = st.pinch.v;
      const k = Math.min(8, Math.max(0.1, v0.k * d / st.pinch.d));
      const wx = (st.pinch.cx - r.left - v0.x) / v0.k, wy = (st.pinch.cy - r.top - v0.y) / v0.k;
      st.view = { k, x: cx - r.left - wx * k, y: cy - r.top - wy * k };
      applyView();
      return;
    }
    const dr = st.drag; if (!dr) return;
    const dist = Math.hypot(e.clientX - dr.sx, e.clientY - dr.sy);
    const w = toWorld(e.clientX, e.clientY);
    if (dr.mode === 'tap' && dist > 8) dr.mode = 'pan';
    if (dr.mode === 'pan') { svg.classList.add('panning'); st.view.x = dr.vx + e.clientX - dr.sx; st.view.y = dr.vy + e.clientY - dr.sy; applyView(); return; }
    if (dr.mode === 'move') {
      if (!dr.moved && dist < 5) return;
      dr.moved = true;
      const o = dr.orig;
      let dx = w.x - dr.start.x, dy = w.y - dr.start.y;
      if (SEGMENT_TYPES.includes(o.type)) {
        if (st.snap) { const g = st.grid / 2; dx = Math.round(dx / g) * g; dy = Math.round(dy / g) * g; }
        st.temp = { ...o, x1: o.x1 + dx, y1: o.y1 + dy, x2: o.x2 + dx, y2: o.y2 + dy };
      } else {
        const p = st.snap ? snapPt({ x: o.x1 + dx, y: o.y1 + dy }, o.id) : { x: o.x1 + dx, y: o.y1 + dy };
        st.temp = { ...o, x1: p.x, y1: p.y };
      }
      draw();
      return;
    }
    if (dr.mode === 'handle') {
      const el = byId(st.sel); if (!el) return;
      const other = dr.n === '1' ? { x: el.x2, y: el.y2 } : { x: el.x1, y: el.y1 };
      let p = snapPt(w, el.id);
      st.snapMark = p.hit ? p : null;
      if (!p.hit) p = ortho(other, p);
      st.temp = { ...el, ['x' + dr.n]: p.x, ['y' + dr.n]: p.y };
      draw();
      return;
    }
    if (dr.mode === 'draft' && st.draft) {
      let p = snapPt(w);
      st.snapMark = p.hit ? p : null;
      if (!p.hit) p = ortho({ x: st.draft.x1, y: st.draft.y1 }, p);
      st.draft.x2 = p.x; st.draft.y2 = p.y;
      drawOverlay();
    }
  });

  const endPointer = (e, cancelled = false) => {
    pointers.delete(e.pointerId);
    if (st.pinch) { if (pointers.size < 2) st.pinch = null; return; }
    const dr = st.drag; st.drag = null;
    svg.classList.remove('panning');
    if (!dr || cancelled) { cancelDrag(); return; }
    if (dr.mode === 'move' || dr.mode === 'handle') {
      const t = st.temp; st.temp = null; st.snapMark = null;
      if (t && (dr.mode === 'handle' || dr.moved)) commit(() => Object.assign(byId(t.id), t)); else draw();
    } else if (dr.mode === 'draft') {
      const d = st.draft; st.draft = null; st.snapMark = null;
      if (d && len(d) >= 10) {
        const el = { id: uid(), type: st.tool, x1: d.x1, y1: d.y1, x2: d.x2, y2: d.y2 };
        if (st.tool === 'wall') el.thick = st.wallThick;
        if (st.tool === 'conduit') Object.assign(el, { mount: st.mount, homeRun: st.homeRun, curve: st.curve, wires: 'F,N,T', circuit: st.circuit });
        addElement(el);
      } else drawOverlay();
    } else if (dr.mode === 'tap') {
      const p = snapPt(dr.w);
      if (st.tool === 'symbol') placeSymbol(p);
      if (st.tool === 'text') placeText(p);
    }
  };
  svg.addEventListener('pointerup', (e) => endPointer(e));
  svg.addEventListener('pointercancel', (e) => endPointer(e, true));
  svg.addEventListener('contextmenu', (e) => e.preventDefault());
  svg.addEventListener('wheel', (e) => {
    e.preventDefault();
    const mouseWheel = e.deltaMode === 1 || (Math.abs(e.deltaY) >= 40 && e.deltaX === 0 && Number.isInteger(e.deltaY));
    if (e.ctrlKey || mouseWheel) zoomAt(e.clientX, e.clientY, Math.exp(-e.deltaY * (e.ctrlKey ? 0.01 : 0.0015)));
    else { st.view.x -= e.deltaX; st.view.y -= e.deltaY; applyView(); }
  }, { passive: false });
  svg.addEventListener('dblclick', (e) => {
    const g = e.target.closest('[data-id]');
    if (g && byId(g.dataset.id)?.type === 'text') editProp('text');
  });

  // ---------- Panel de propiedades ----------
  const LABELS = { wall: 'Muro', door: 'Puerta', window: 'Ventana', conduit: 'Tubería', dim: 'Cota', text: 'Texto' };
  function renderProps() {
    const el = st.sel ? byId(st.sel) : null;
    const wide = matchMedia('(min-width: 861px)').matches;
    // En pantallas angostas el panel inferior solo aparece al seleccionar con la herramienta Selec.,
    // así no tapa la paleta mientras se colocan símbolos uno tras otro.
    if (!wide && (!el || st.tool !== 'select')) { props.classList.add('hidden'); return; }
    if (!el) {
      const t = TOOLS.find((x) => x[0] === st.tool);
      const syms = plan.elements.filter((e) => e.type === 'symbol');
      const watts = syms.reduce((a, e) => a + (e.watts || 0), 0);
      props.classList.remove('hidden');
      props.innerHTML = `<h3>${esc(t[1] === 'Selec.' ? 'Seleccionar' : t[1])}</h3><p class="small muted" style="margin-top:0">${esc(t[3])}</p>
        <div class="card-title" style="margin-top:18px">Resumen del plano</div>
        <div class="kv"><span>Símbolos</span><b>${syms.length}</b></div>
        <div class="kv"><span>Luminarias</span><b>${syms.filter((e) => getSymbol(e.sym).cat === 'lighting').length}</b></div>
        <div class="kv"><span>Apagadores</span><b>${syms.filter((e) => getSymbol(e.sym).cat === 'switches').length}</b></div>
        <div class="kv"><span>Tomacorrientes</span><b>${syms.filter((e) => getSymbol(e.sym).cat === 'outlets').length}</b></div>
        <div class="kv"><span>Carga estimada</span><b>${fmt(watts)} W</b></div>
        <div class="kv"><span>Tubería</span><b>${fmt(plan.elements.filter((e) => e.type === 'conduit').reduce((a, e) => a + len(e), 0) / 100, 1)} m</b></div>
        <button class="btn ghost block small" id="gen-load" style="margin-top:14px">${icon('loads')}Generar cuadro de carga</button>
        <button class="btn ghost block small" id="gen-budget" style="margin-top:8px">${icon('budget')}Generar presupuesto</button>
        <p class="small muted" style="margin-top:18px">Atajos: <span class="mono">Supr</span> borrar · <span class="mono">Ctrl+Z</span> deshacer · <span class="mono">R</span> rotar · <span class="mono">Ctrl+D</span> duplicar · rueda = zoom</p>`;
      props.querySelector('#gen-load').onclick = genLoad;
      props.querySelector('#gen-budget').onclick = genBudget;
      return;
    }
    props.classList.remove('hidden');
    const circuits = [...new Set(plan.elements.map((e) => e.circuit).filter(Boolean))].sort();
    const circList = `<datalist id="circs">${[...circuits, ...Array.from({ length: 12 }, (_, i) => `C-${i + 1}`)].filter((v, i, a) => a.indexOf(v) === i).map((c) => `<option value="${esc(c)}">`).join('')}</datalist>`;
    let h = '';
    if (el.type === 'symbol') {
      const s = getSymbol(el.sym);
      const letters = [...new Set(plan.elements.flatMap((e) => String(e.ctrl || '').split(/[\s,;]+/)).filter(Boolean))].sort();
      h += `<div class="row" style="margin-bottom:12px">${symbolPreview(el.sym, 40)}<div><h3 style="margin:0">${esc(s.name)}</h3><div class="small muted">${esc(CATEGORIES[s.cat].name)}</div></div></div>`;
      if (s.control) h += `<label class="field"><span>${s.isSwitch ? 'Letras que controla (a, b…)' : 'Letra de control (apagador que la enciende)'}</span><input class="input mono" data-prop="ctrl" value="${esc(el.ctrl || '')}" placeholder="a"></label>
        <div class="row wrap" style="margin:-4px 0 10px">${letters.map((l) => `<button class="chip" data-letter="${esc(l)}">${esc(l)}</button>`).join('')}<button class="chip" data-letter="+">+ nueva</button></div>`;
      h += `<div class="grid2"><label class="field"><span>Circuito</span><input class="input mono" data-prop="circuit" value="${esc(el.circuit || '')}" placeholder="C-1" list="circs"></label>
        <label class="field"><span>Potencia (W/VA)</span><input class="input mono" data-prop="watts" data-num value="${esc(el.watts ?? '')}" inputmode="decimal"></label></div>`;
      if (s.cat === 'panels') h += `<label class="field"><span>Etiqueta</span><input class="input" data-prop="label" value="${esc(el.label || '')}"></label>`;
      h += `<label class="field"><span>Cambiar símbolo</span><select class="input" data-prop="sym">${SYMBOLS.map((x) => `<option value="${x.type}" ${x.type === el.sym ? 'selected' : ''}>${esc(x.name)}</option>`).join('')}</select></label>
        <label class="field"><span>Tamaño</span><select class="input" data-prop="scale" data-num>${[0.75, 1, 1.25, 1.5, 2].map((v) => `<option value="${v}" ${(el.scale || 1) === v ? 'selected' : ''}>${v * 100}%</option>`).join('')}</select></label>`;
    } else if (el.type === 'conduit') {
      const wires = String(el.wires || '').split(',');
      h += `<h3>Tubería</h3>
        <div class="field"><span>Canalización</span><div class="seg"><button data-set="mount:ceiling" class="${el.mount !== 'floor' ? 'on' : ''}">Techo / pared</button><button data-set="mount:floor" class="${el.mount === 'floor' ? 'on' : ''}">Piso</button></div></div>
        <div class="field" style="margin-top:10px"><span>Conductores</span><div class="row wrap">${[['F', 'Fase'], ['N', 'Neutro'], ['R', 'Retorno'], ['T', 'Tierra']].map(([k, n]) => `<button class="chip ${wires.includes(k) ? 'on' : ''}" data-wire="${k}">${n}</button>`).join('')}</div></div>
        <label class="field" style="margin-top:10px"><span>Circuito</span><input class="input mono" data-prop="circuit" value="${esc(el.circuit || '')}" placeholder="C-1" list="circs"></label>
        <div class="row wrap" style="margin-bottom:10px"><button class="chip ${el.homeRun ? 'on' : ''}" data-set="homeRun:toggle">Retorno al tablero ▸</button><button class="chip ${el.curve !== false ? 'on' : ''}" data-set="curve:toggle">Curvo</button><button class="chip" data-set="bend:flip">Invertir curva</button></div>
        <div class="kv"><span>Longitud</span><b>${(len(el) / 100).toFixed(2)} m</b></div>`;
    } else if (el.type === 'text') {
      h += `<h3>Texto</h3><label class="field"><span>Texto</span><input class="input" data-prop="text" value="${esc(el.text || '')}"></label>
        <div class="field"><span>Estilo</span><div class="seg"><button data-set="style:room" class="${el.style !== 'note' ? 'on' : ''}">Cuarto</button><button data-set="style:note" class="${el.style === 'note' ? 'on' : ''}">Nota</button></div></div>
        <label class="field" style="margin-top:10px"><span>Tamaño de letra</span><input class="input mono" data-prop="size" data-num value="${esc(el.size || (el.style === 'note' ? 12 : 16))}" inputmode="decimal"></label>`;
    } else {
      h += `<h3>${LABELS[el.type]}</h3>
        <label class="field"><span>Longitud (m)</span><input class="input mono" data-prop="length" data-num value="${(len(el) / 100).toFixed(2)}" inputmode="decimal"></label>`;
      if (el.type === 'wall') h += `<label class="field"><span>Grosor</span><select class="input" data-prop="thick" data-num>${[10, 15, 20, 25, 30].map((t) => `<option value="${t}" ${(el.thick || 15) === t ? 'selected' : ''}>${t} cm</option>`).join('')}</select></label>`;
      if (el.type === 'door') h += `<button class="btn ghost small block" data-set="flip:toggle" style="margin-bottom:10px">${icon('rotate')}Cambiar sentido de apertura</button>`;
    }
    h += `<div class="row" style="margin-top:12px">
      ${el.type === 'symbol' || el.type === 'text' ? `<button class="btn ghost small" data-act="rotate" title="Rotar 90° (R)">${icon('rotate')}</button>` : ''}
      <button class="btn ghost small" data-act="dup" title="Duplicar (Ctrl+D)">${icon('copy')}</button>
      <button class="btn ghost small" data-act="del" style="color:var(--danger)" title="Eliminar (Supr)">${icon('trash')}</button>
      <span class="spacer"></span><button class="btn small sec" data-act="close">Listo</button></div>${circList}`;
    props.innerHTML = h;
  }
  function editProp(p) { const inp = props.querySelector(`[data-prop="${p}"]`); inp?.focus(); inp?.select?.(); }

  props.addEventListener('focusin', (e) => { if (e.target.matches('[data-prop]')) st.editingSnapshot = false; });
  props.addEventListener('input', (e) => {
    const inp = e.target.closest('[data-prop]'); if (!inp || inp.tagName === 'SELECT') return;
    const el = byId(st.sel); if (!el) return;
    if (!st.editingSnapshot) { snapshot(); st.editingSnapshot = true; updateHistoryBtns(); }
    applyProp(el, inp.dataset.prop, inp.dataset.num !== undefined ? num(inp.value, NaN) : inp.value);
    draw(); scheduleSave();
  });
  props.addEventListener('change', (e) => {
    const inp = e.target.closest('select[data-prop]'); if (!inp) return;
    const el = byId(st.sel); if (!el) return;
    commit(() => applyProp(el, inp.dataset.prop, inp.dataset.num !== undefined ? num(inp.value) : inp.value));
  });
  function applyProp(el, p, v) {
    if (typeof v === 'number' && !Number.isFinite(v)) return;
    if (p === 'length') {
      const L = len(el) || 1, nl = Math.max(0.05, v) * 100;
      el.x2 = el.x1 + (el.x2 - el.x1) / L * nl; el.y2 = el.y1 + (el.y2 - el.y1) / L * nl;
      return;
    }
    if (p === 'sym') { const s = getSymbol(v); el.watts = s.watts || 0; el.label = s.label || ''; }
    el[p] = v;
  }
  props.addEventListener('click', (e) => {
    const el = byId(st.sel);
    const b = e.target.closest('button'); if (!b || !el) return;
    if (b.dataset.letter) {
      const l = b.dataset.letter === '+' ? nextControlLetter(plan.elements) : b.dataset.letter;
      commit(() => {
        const cur = String(el.ctrl || '').split(/[\s,;]+/).filter(Boolean);
        el.ctrl = getSymbol(el.sym).isSwitch && !cur.includes(l) && cur.length ? [...cur, l].join(',') : l;
      });
    }
    if (b.dataset.wire) commit(() => {
      const w = new Set(String(el.wires || '').split(',').filter(Boolean));
      w.has(b.dataset.wire) ? w.delete(b.dataset.wire) : w.add(b.dataset.wire);
      el.wires = ['F', 'N', 'R', 'T'].filter((x) => w.has(x)).join(',');
    });
    if (b.dataset.set) {
      const [k, v] = b.dataset.set.split(':');
      commit(() => {
        if (v === 'toggle') el[k] = k === 'curve' ? el.curve === false : !el[k];
        else if (k === 'bend') el.bend = -(el.bend || 1);
        else el[k] = v;
      });
    }
    const act = b.dataset.act;
    if (act === 'rotate') rotateSel();
    if (act === 'dup') duplicateSel();
    if (act === 'del') deleteSel();
    if (act === 'close') select(null);
  });

  const rotateSel = () => { const el = byId(st.sel); if (el && (el.type === 'symbol' || el.type === 'text')) commit(() => { el.rot = ((el.rot || 0) + 90) % 360; }); };
  const duplicateSel = () => {
    const el = byId(st.sel); if (!el) return;
    const off = st.grid * 2;
    const c = { ...structuredClone(el), id: uid(), x1: el.x1 + off, y1: el.y1 + off };
    if (SEGMENT_TYPES.includes(el.type)) { c.x2 = el.x2 + off; c.y2 = el.y2 + off; }
    addElement(c);
  };
  const deleteSel = () => { const i = st.sel; if (!i) return; st.sel = null; commit(() => { plan.elements = plan.elements.filter((e) => e.id !== i); }); };

  // ---------- Teclado ----------
  const onKey = (e) => {
    if (e.target.closest('input, textarea, select') || document.querySelector('.scrim')) return;
    const mod = e.ctrlKey || e.metaKey;
    if (mod && e.key.toLowerCase() === 'z') { e.preventDefault(); e.shiftKey ? redo() : undo(); }
    else if (mod && e.key.toLowerCase() === 'y') { e.preventDefault(); redo(); }
    else if (mod && e.key.toLowerCase() === 'd') { e.preventDefault(); duplicateSel(); }
    else if (e.key === 'Delete' || e.key === 'Backspace') { e.preventDefault(); deleteSel(); }
    else if (e.key === 'Escape') { if (st.drag) cancelDrag(); else if (st.sel) select(null); else setTool('select'); }
    else if (e.key.toLowerCase() === 'r' && !mod) rotateSel();
    else if (!mod) { const t = { v: 'select', w: 'wall', p: 'door', n: 'window', c: 'conduit', t: 'text', s: 'symbol', m: 'dim' }[e.key.toLowerCase()]; if (t) setTool(t); }
  };
  document.addEventListener('keydown', onKey);

  // ---------- Barra superior ----------
  $('#undo').onclick = undo;
  $('#redo').onclick = redo;
  $('#zin').onclick = () => { const r = svg.getBoundingClientRect(); zoomAt(r.left + r.width / 2, r.top + r.height / 2, 1.25); };
  $('#zout').onclick = () => { const r = svg.getBoundingClientRect(); zoomAt(r.left + r.width / 2, r.top + r.height / 2, 0.8); };
  $('#zfit').onclick = fit;

  $('#export').onclick = async () => {
    const act = await menu('Exportar plano', [['pdf', 'pdf', 'PDF con cuadro de datos y simbología'], ['png', 'download', 'Imagen PNG'], ['svg', 'download', 'Vector SVG'], ['json', 'share', 'Archivo ElectroCAD (.json)']]);
    await save();
    if (act === 'pdf') { const o = await pdfOptions('PDF del plano', 'plans'); if (o) printPages(plan.name, [planPage(plan, o)], o, true); }
    if (act === 'svg') download(`${slug(plan.name)}.svg`, resolveVars(standaloneSvg(plan.elements)), 'image/svg+xml');
    if (act === 'png') exportPng();
    if (act === 'json') download(`${slug(plan.name)}.electrocad.json`, JSON.stringify({ app: 'ElectroCAD', kind: 'plan', plan }, null, 1), 'application/json');
  };
  function exportPng() {
    const b = bounds(plan.elements, 40), scale = Math.min(3, 4000 / Math.max(b.w, b.h));
    const src = resolveVars(standaloneSvg(plan.elements, { width: Math.round(b.w * scale), height: Math.round(b.h * scale) }));
    const img = new Image();
    img.onload = () => {
      const c = document.createElement('canvas'); c.width = img.width; c.height = img.height;
      const ctx = c.getContext('2d'); ctx.fillStyle = '#fff'; ctx.fillRect(0, 0, c.width, c.height); ctx.drawImage(img, 0, 0);
      c.toBlob((blob) => download(`${slug(plan.name)}.png`, blob), 'image/png');
    };
    img.onerror = () => toast('No se pudo generar la imagen');
    img.src = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(src);
  }

  $('#more').onclick = async () => {
    const act = await menu(plan.name, [['info', 'edit', 'Datos del plano (nombre, cliente, escala)'], ['layers', 'layers', 'Capas visibles'], ['grid', 'grid', st.showGrid ? 'Ocultar cuadrícula' : 'Mostrar cuadrícula'],
      ['load', 'loads', 'Generar cuadro de carga'], ['budget', 'budget', 'Generar presupuesto'], ['clear', 'trash', 'Borrar todo el plano']]);
    if (act === 'info') {
      const v = await sheet({ title: 'Datos del plano', sec: 'plans', html: planForm(plan), validate: (x) => (x.name ? '' : 'Escribe un nombre.') });
      if (v) { Object.assign(plan, v); app.querySelector('.topbar h1').textContent = plan.name; st.dirty = true; save(); }
    }
    if (act === 'layers') {
      const layers = [['arch', 'Arquitectura (muros, puertas, ventanas)'], ['lighting', 'Iluminación'], ['switches', 'Apagadores'], ['outlets', 'Tomacorrientes'], ['panels', 'Tableros'], ['special', 'Especiales'], ['conduit', 'Tuberías'], ['text', 'Textos y cotas']];
      const v = await sheet({ title: 'Capas visibles', sec: 'plans', confirm: 'Aplicar', html: layers.map(([k, n]) => `<label class="row"><input type="checkbox" name="${k}" ${st.hidden[k] ? '' : 'checked'}> ${n}</label>`).join('') });
      if (v) { Object.keys(v).forEach((k) => { st.hidden[k] = !v[k]; }); draw(); }
    }
    if (act === 'grid') { st.showGrid = !st.showGrid; $('#gridrect').style.display = st.showGrid ? '' : 'none'; }
    if (act === 'load') genLoad();
    if (act === 'budget') genBudget();
    if (act === 'clear' && plan.elements.length) commit(() => { plan.elements = []; st.sel = null; });
  };

  async function genLoad() {
    await save();
    const circuits = circuitsFromPlan(plan.elements);
    if (!circuits.length) { toast('Coloca luminarias o tomacorrientes con potencia primero'); return; }
    const s = { id: uid(), name: `Cuadro — ${plan.name}`, client: plan.client || '', address: plan.address || '', system: '1F-3H 120/240V', reserve: 20, demand: 100, circuits, planId: plan.id, projectId: plan.projectId || null };
    await db.put('loads', s);
    if (plan.projectId) { const p = await db.get('projects', plan.projectId); if (p) { p.loadId = s.id; await db.put('projects', p); } }
    const t = scheduleTotals(s);
    toast(`${circuits.length} circuitos · ${fmt(t.installed)} VA`);
    location.hash = `#/loads/${s.id}`;
  }
  async function genBudget() {
    await save();
    const items = materialsFromPlan(plan.elements);
    if (!items.length) { toast('El plano no tiene símbolos ni tuberías para presupuestar'); return; }
    const b = { id: uid(), name: `Presupuesto — ${plan.name}`, client: plan.client || '', address: plan.address || '', items, contingency: 5, profit: 10, tax: 12, planId: plan.id, projectId: plan.projectId || null };
    await db.put('budgets', b);
    if (plan.projectId) { const p = await db.get('projects', plan.projectId); if (p) { p.budgetId = b.id; await db.put('projects', p); } }
    location.hash = `#/budgets/${b.id}`;
  }

  function menu(title, items) {
    return sheet({ title, sec: 'plans', confirm: '', cancel: 'Cerrar',
      html: items.map(([k, ic, label]) => `<button type="button" class="btn ghost block" style="justify-content:flex-start" data-a="${k}">${icon(ic)}${esc(label)}</button>`).join(''),
      onMount: (f, close) => f.addEventListener('click', (ev) => { const b = ev.target.closest('[data-a]'); if (b) close(b.dataset.a); }) });
  }

  // ---------- Inicio ----------
  const onVis = () => { if (document.visibilityState === 'hidden') save(); };
  document.addEventListener('visibilitychange', onVis);
  let wasWide = matchMedia('(min-width: 861px)').matches;
  const onResize = () => { const w = matchMedia('(min-width: 861px)').matches; if (w !== wasWide) { wasWide = w; renderProps(); } };
  window.addEventListener('resize', onResize);
  renderPalette(); setTool('select'); updateHistoryBtns();
  requestAnimationFrame(fit);

  return () => { save(); document.removeEventListener('keydown', onKey); document.removeEventListener('visibilitychange', onVis); window.removeEventListener('resize', onResize); };
}
