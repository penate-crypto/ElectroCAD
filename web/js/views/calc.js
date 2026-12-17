import { icon } from '../icons.js';
import { db, uid } from '../db.js';
import { topbar, esc, fmt, num, secStyle, toast, dateStr, refresh } from '../ui.js';
import { AWG, BREAKERS, RHO_CU, breakerFor, awgFor } from '../elec.js';

const has = (v) => v !== '' && v !== null && v !== undefined && Number.isFinite(Number(v));
const N = (v) => Number(v);
const r = (label, value, unit = '') => [label, value, unit];

export const TOOLS = [
  { id: 'ohm', name: 'Ley de Ohm', desc: 'V = I × R. Deja vacío el valor que quieres encontrar.',
    inputs: [['v', 'Voltaje', 'V'], ['i', 'Corriente', 'A'], ['r', 'Resistencia', 'Ω']],
    calc(x) {
      const n = ['v', 'i', 'r'].filter((k) => has(x[k])).length;
      if (n < 2) return null;
      let { v, i, r: R } = x; v = has(v) ? N(v) : null; i = has(i) ? N(i) : null; R = has(R) ? N(R) : null;
      if (v === null) v = i * R; else if (i === null) i = v / R; else if (R === null) R = v / i;
      return { main: `${fmt(v, 2)} V · ${fmt(i, 3)} A · ${fmt(R, 2)} Ω`, rows: [r('Potencia', fmt(v * i, 2), 'W')], formula: 'V = I·R   I = V/R   R = V/I' };
    } },
  { id: 'power', name: 'Potencia eléctrica (Watts)', desc: 'Ingresa dos valores cualesquiera.',
    inputs: [['p', 'Potencia', 'W'], ['v', 'Voltaje', 'V'], ['i', 'Corriente', 'A'], ['r', 'Resistencia', 'Ω']],
    calc(x) {
      const k = ['p', 'v', 'i', 'r'].filter((q) => has(x[q]));
      if (k.length < 2) return null;
      let P = has(x.p) ? N(x.p) : null, V = has(x.v) ? N(x.v) : null, I = has(x.i) ? N(x.i) : null, R = has(x.r) ? N(x.r) : null;
      if (V !== null && I !== null) { P = V * I; R = V / I; }
      else if (P !== null && V !== null) { I = P / V; R = V / I; }
      else if (P !== null && I !== null) { V = P / I; R = V / I; }
      else if (V !== null && R !== null) { I = V / R; P = V * I; }
      else if (I !== null && R !== null) { V = I * R; P = V * I; }
      else if (P !== null && R !== null) { V = Math.sqrt(P * R); I = V / R; }
      return { main: `${fmt(P, 2)} W`, rows: [r('Voltaje', fmt(V, 2), 'V'), r('Corriente', fmt(I, 3), 'A'), r('Resistencia', fmt(R, 3), 'Ω'), r('Potencia', fmt(P / 1000, 3), 'kW')], formula: 'P = V·I = I²·R = V²/R' };
    } },
  { id: 'hp', name: 'HP ↔ Watts', desc: 'Convierte caballos de fuerza a watts y viceversa (1 HP = 746 W).',
    inputs: [['hp', 'Caballos de fuerza', 'HP'], ['w', 'Potencia', 'W'], ['eff', 'Eficiencia (opcional)', '%']],
    calc(x) {
      const eff = has(x.eff) ? N(x.eff) / 100 : 1;
      if (has(x.hp)) { const w = N(x.hp) * 746; return { main: `${fmt(w, 1)} W`, rows: [r('Potencia en el eje', fmt(w / 1000, 3), 'kW'), r('Potencia eléctrica de entrada', fmt(w / eff, 1), 'W')], formula: 'W = HP × 746   (entrada = W / η)' }; }
      if (has(x.w)) { const hp = N(x.w) * eff / 746; return { main: `${fmt(hp, 3)} HP`, rows: [r('Potencia', fmt(N(x.w) / 1000, 3), 'kW'), r('Caballos (CV métricos)', fmt(N(x.w) * eff / 735.5, 3), 'CV')], formula: 'HP = W × η / 746' }; }
      return null;
    } },
  { id: 'pf', name: 'Factor de potencia', desc: 'Con potencia real (W) y aparente (VA), o con V, I y W.',
    inputs: [['p', 'Potencia real', 'W'], ['s', 'Potencia aparente', 'VA'], ['v', 'Voltaje', 'V'], ['i', 'Corriente', 'A']],
    calc(x) {
      if (!has(x.p)) return null;
      let S = has(x.s) ? N(x.s) : has(x.v) && has(x.i) ? N(x.v) * N(x.i) : null;
      if (!S) return null;
      const P = N(x.p), fp = Math.min(P / S, 1), Q = Math.sqrt(Math.max(S * S - P * P, 0));
      return { main: `FP = ${fmt(fp, 3)}`, rows: [r('Ángulo φ', fmt(Math.acos(fp) * 180 / Math.PI, 1), '°'), r('Potencia reactiva Q', fmt(Q, 1), 'VAR'), r('Potencia aparente S', fmt(S, 1), 'VA')], formula: 'FP = P / S   Q = √(S² − P²)', tag: fp >= 0.9 ? ['ok', 'Bueno (≥ 0.90)'] : ['warn', 'Bajo: conviene corregir'] };
    } },
  { id: 'pfcorr', name: 'Corrección del factor de potencia', desc: 'kVAR del banco de capacitores para llegar al FP deseado.',
    inputs: [['p', 'Potencia activa', 'kW'], ['fp1', 'FP actual', ''], ['fp2', 'FP deseado', '', '0.95']],
    calc(x) {
      if (!has(x.p) || !has(x.fp1) || !has(x.fp2)) return null;
      const P = N(x.p), t1 = Math.tan(Math.acos(N(x.fp1))), t2 = Math.tan(Math.acos(N(x.fp2)));
      const q = P * (t1 - t2);
      return { main: `${fmt(q, 2)} kVAR`, rows: [r('S antes', fmt(P / N(x.fp1), 2), 'kVA'), r('S después', fmt(P / N(x.fp2), 2), 'kVA')], formula: 'Qc = P · (tan φ₁ − tan φ₂)' };
    } },
  { id: 'amps', name: 'Corriente de una carga', desc: 'Amperios que consume un equipo monofásico o trifásico.',
    inputs: [['p', 'Potencia', 'W'], ['v', 'Voltaje', 'V', '120'], ['fp', 'Factor de potencia', '', '1'], ['ph', 'Fases (1 o 3)', '', '1']],
    calc(x) {
      if (!has(x.p) || !has(x.v)) return null;
      const fp = has(x.fp) ? N(x.fp) : 1, tri = N(x.ph) === 3;
      const I = N(x.p) / (N(x.v) * fp * (tri ? Math.sqrt(3) : 1));
      const br = breakerFor(I);
      return { main: `${fmt(I, 2)} A`, rows: [r('Breaker sugerido', br, 'A'), r('Calibre sugerido (Cu)', awgFor(br), 'AWG')], formula: tri ? 'I = P / (√3 · V · FP)' : 'I = P / (V · FP)' };
    } },
  { id: 'kva', name: 'kVA ↔ Amperios', desc: 'Para transformadores y acometidas.',
    inputs: [['kva', 'Potencia aparente', 'kVA'], ['a', 'Corriente', 'A'], ['v', 'Voltaje', 'V', '240'], ['ph', 'Fases (1 o 3)', '', '1']],
    calc(x) {
      if (!has(x.v)) return null;
      const k = N(x.ph) === 3 ? Math.sqrt(3) : 1;
      if (has(x.kva)) { const I = N(x.kva) * 1000 / (N(x.v) * k); return { main: `${fmt(I, 2)} A`, rows: [], formula: 'I = kVA·1000 / (V·k)' }; }
      if (has(x.a)) { const S = N(x.a) * N(x.v) * k / 1000; return { main: `${fmt(S, 2)} kVA`, rows: [], formula: 'kVA = I·V·k / 1000' }; }
      return null;
    } },
  { id: 'vdrop', name: 'Caída de tensión', desc: 'Para conductores de cobre. Se recomienda ≤ 3 % por circuito.',
    inputs: [['i', 'Corriente', 'A'], ['l', 'Longitud (un sentido)', 'm'], ['awg', 'Calibre (AWG)', '', '12'], ['v', 'Voltaje', 'V', '120'], ['ph', 'Fases (1 o 3)', '', '1']],
    calc(x) {
      if (!has(x.i) || !has(x.l) || !has(x.v)) return null;
      const w = AWG.find((a) => a.awg === String(x.awg).trim()) || AWG[1];
      const k = N(x.ph) === 3 ? Math.sqrt(3) : 2;
      const dv = k * RHO_CU * N(x.l) * N(x.i) / w.mm2, pct = dv / N(x.v) * 100;
      return { main: `${fmt(dv, 2)} V (${fmt(pct, 2)} %)`, rows: [r('Sección', fmt(w.mm2, 2), 'mm²'), r('Voltaje en la carga', fmt(N(x.v) - dv, 1), 'V')], formula: 'ΔV = k · ρ · L · I / S', tag: pct <= 3 ? ['ok', 'Dentro del 3 %'] : pct <= 5 ? ['warn', 'Entre 3 % y 5 %'] : ['err', 'Excesiva: sube el calibre'] };
    } },
  { id: 'wire', name: 'Calibre de conductor', desc: 'Calibre y breaker por ampacidad y por caída de tensión.',
    inputs: [['p', 'Carga', 'W'], ['v', 'Voltaje', 'V', '120'], ['l', 'Longitud', 'm', '15'], ['max', 'Caída máxima', '%', '3']],
    calc(x) {
      if (!has(x.p) || !has(x.v)) return null;
      const I = N(x.p) / N(x.v), br = breakerFor(I), L = has(x.l) ? N(x.l) : 0, max = has(x.max) ? N(x.max) : 3;
      let w = AWG.find((a) => a.amps >= br) || AWG[AWG.length - 1];
      let i = AWG.indexOf(w);
      while (i < AWG.length - 1 && (2 * RHO_CU * L * I / AWG[i].mm2) / N(x.v) * 100 > max) i++;
      w = AWG[i];
      const pct = (2 * RHO_CU * L * I / w.mm2) / N(x.v) * 100;
      return { main: `${w.awg} AWG`, rows: [r('Corriente', fmt(I, 2), 'A'), r('Breaker', br, 'A'), r('Caída de tensión', fmt(pct, 2), '%')], formula: 'I·1.25 → breaker → ampacidad; luego verifica ΔV' };
    } },
  { id: 'breaker', name: 'Breaker recomendado', desc: 'Corriente × 1.25 (carga continua) al tamaño comercial siguiente.',
    inputs: [['i', 'Corriente de la carga', 'A']],
    calc(x) {
      if (!has(x.i)) return null;
      const br = breakerFor(N(x.i));
      return { main: `${br} A`, rows: [r('Corriente de diseño', fmt(N(x.i) * 1.25, 2), 'A'), r('Calibre mínimo (Cu)', awgFor(br), 'AWG')], formula: `Comerciales: ${BREAKERS.slice(0, 9).join(', ')}… A` };
    } },
  { id: 'motor', name: 'Corriente de motor', desc: 'Corriente nominal a partir de HP, eficiencia y FP.',
    inputs: [['hp', 'Potencia', 'HP'], ['v', 'Voltaje', 'V', '240'], ['eff', 'Eficiencia', '%', '85'], ['fp', 'Factor de potencia', '', '0.85'], ['ph', 'Fases (1 o 3)', '', '1']],
    calc(x) {
      if (!has(x.hp) || !has(x.v)) return null;
      const k = N(x.ph) === 3 ? Math.sqrt(3) : 1;
      const I = N(x.hp) * 746 / (N(x.v) * k * (N(x.eff) / 100 || 0.85) * (N(x.fp) || 0.85));
      return { main: `${fmt(I, 2)} A`, rows: [r('Protección (×1.25)', breakerFor(I), 'A'), r('Arranque aprox. (×6)', fmt(I * 6, 0), 'A')], formula: 'I = HP·746 / (V·k·η·FP)' };
    } },
  { id: 'energy', name: 'Consumo y costo de energía', desc: 'kWh al mes y costo según la tarifa.',
    inputs: [['w', 'Potencia del equipo', 'W'], ['h', 'Horas de uso al día', 'h', '4'], ['d', 'Días al mes', 'días', '30'], ['price', 'Precio del kWh', '', '1.50']],
    calc(x) {
      if (!has(x.w) || !has(x.h)) return null;
      const kwh = N(x.w) * N(x.h) * (N(x.d) || 30) / 1000;
      return { main: `${fmt(kwh, 2)} kWh/mes`, rows: [r('Costo mensual', fmt(kwh * (N(x.price) || 0), 2), ''), r('Costo anual', fmt(kwh * 12 * (N(x.price) || 0), 2), '')], formula: 'kWh = W · h · días / 1000' };
    } },
  { id: 'res', name: 'Resistencias serie / paralelo', desc: 'Escribe los valores separados por comas.',
    inputs: [['list', 'Resistencias (Ω)', 'Ω', '', 'text']],
    calc(x) {
      const vals = String(x.list || '').split(/[,;\s]+/).map(Number).filter((n) => n > 0);
      if (vals.length < 2) return null;
      const s = vals.reduce((a, b) => a + b, 0), p = 1 / vals.reduce((a, b) => a + 1 / b, 0);
      return { main: `Serie ${fmt(s, 2)} Ω`, rows: [r('Paralelo', fmt(p, 3), 'Ω'), r('Cantidad', vals.length, '')], formula: 'Rs = ΣR   1/Rp = Σ(1/R)' };
    } }
];

export async function calcHub(app) {
  const history = (await db.all('history')).slice(0, 12);
  app.innerHTML = `${topbar({ title: 'Calculadora eléctrica', sub: `${TOOLS.length} herramientas`, sec: 'calc' })}
  <main class="page" style="${secStyle('calc')}">
    <div class="search">${icon('search')}<input class="input" id="q" placeholder="Buscar: ohm, watts, HP, factor de potencia…" aria-label="Buscar herramienta"></div>
    <div class="list" id="tools"></div>
    ${history.length ? `<div class="section-h"><h2>Historial</h2><button class="btn text small" id="clear-h">Borrar</button></div>
    <div class="stack">${history.map((h) => `<a class="card recent" href="#/calc/${h.tool}" style="text-decoration:none;color:inherit">
      <div class="iconbox">${icon('history')}</div><div style="min-width:0;flex:1"><b>${esc(h.title)}</b><div class="small muted" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(h.inputs)}</div></div>
      <div class="mono" style="text-align:right">${esc(h.result)}<div class="small muted">${dateStr(h.updatedAt)}</div></div></a>`).join('')}</div>` : ''}
  </main>`;
  const list = app.querySelector('#tools');
  const draw = (q = '') => {
    const ql = q.toLowerCase();
    list.innerHTML = TOOLS.filter((t) => !ql || (t.name + t.desc).toLowerCase().includes(ql)).map((t) => `
      <a class="card click accent row" href="#/calc/${t.id}" style="text-decoration:none;color:inherit;align-items:flex-start">
        <div class="iconbox">${icon('calc')}</div><div><h3>${esc(t.name)}</h3><div class="small muted">${esc(t.desc)}</div></div></a>`).join('') || '<p class="muted">Sin resultados.</p>';
  };
  draw();
  app.querySelector('#q').addEventListener('input', (e) => draw(e.target.value));
  app.querySelector('#clear-h')?.addEventListener('click', async () => { await db.clear('history'); refresh(); });
}

export function calcTool(app, id) {
  const t = TOOLS.find((x) => x.id === id);
  if (!t) { location.hash = '#/calc'; return; }
  app.innerHTML = `${topbar({ title: t.name, sub: 'Calculadora eléctrica', back: '#/calc', sec: 'calc' })}
  <main class="page" style="${secStyle('calc')}; max-width:720px">
    <p class="muted">${esc(t.desc)}</p>
    <form class="card accent stack" id="f" autocomplete="off">
      ${t.inputs.map(([k, label, unit, def = '', type = 'number']) => `<label class="field"><span>${esc(label)}${unit ? ` (${esc(unit)})` : ''}</span>
        <input class="input mono" name="${k}" ${type === 'number' ? 'type="text" inputmode="decimal"' : 'type="text"'} value="${esc(def)}" placeholder="—"></label>`).join('')}
    </form>
    <div id="res" style="margin-top:14px"></div>
  </main>`;
  const form = app.querySelector('#f');
  const res = app.querySelector('#res');
  let last = null;
  const run = () => {
    const vals = {};
    t.inputs.forEach(([k, , , , type = 'number']) => {
      const raw = form.elements[k].value.trim();
      vals[k] = type === 'number' ? (raw === '' ? '' : num(raw, NaN)) : raw;
    });
    let out = null;
    try { out = t.calc(vals); } catch (e) { out = null; }
    if (!out || /NaN|Infinity/.test(out.main)) {
      last = null;
      res.innerHTML = `<div class="tool-res"><div class="muted">Completa los datos para ver el resultado.</div></div>`;
      return;
    }
    last = { vals, out };
    res.innerHTML = `<div class="tool-res">
      <div class="small muted" style="text-transform:uppercase;font-weight:700;letter-spacing:.06em">Resultado</div>
      <div class="main">${esc(out.main)}</div>
      ${out.tag ? `<span class="tag ${out.tag[0]}" style="margin-top:6px">${esc(out.tag[1])}</span>` : ''}
      <div style="margin-top:10px">${out.rows.map(([l, v, u]) => `<div class="kv"><span>${esc(l)}</span><b>${esc(String(v))} ${esc(u)}</b></div>`).join('')}</div>
      <div class="formula" style="margin-top:10px">${esc(out.formula)}</div>
      <button class="btn sec block" id="save" style="margin-top:14px">${icon('history')}Guardar en historial</button></div>`;
    res.querySelector('#save').onclick = async () => {
      await db.put('history', {
        id: uid(), tool: t.id, title: t.name, result: last.out.main,
        inputs: t.inputs.filter(([k]) => last.vals[k] !== '').map(([k, label, unit]) => `${label}: ${last.vals[k]}${unit ? ' ' + unit : ''}`).join(' · ')
      });
      toast('Guardado en el historial');
    };
  };
  form.addEventListener('input', run);
  form.addEventListener('submit', (e) => e.preventDefault());
  run();
}
