// Fórmulas eléctricas y reglas de dimensionamiento (referencia NEC/NTC para cobre THHN 75 °C).
import { getSymbol } from './symbols.js';
import { uid } from './db.js';

export const BREAKERS = [15, 20, 30, 40, 50, 60, 70, 80, 100, 125, 150, 175, 200];
// Ampacidad Cu THHN a 75 °C
export const AWG = [
  { awg: '14', amps: 15, mm2: 2.08 }, { awg: '12', amps: 20, mm2: 3.31 }, { awg: '10', amps: 30, mm2: 5.26 },
  { awg: '8', amps: 50, mm2: 8.37 }, { awg: '6', amps: 65, mm2: 13.3 }, { awg: '4', amps: 85, mm2: 21.2 },
  { awg: '3', amps: 100, mm2: 26.7 }, { awg: '2', amps: 115, mm2: 33.6 }, { awg: '1', amps: 130, mm2: 42.4 },
  { awg: '1/0', amps: 150, mm2: 53.5 }, { awg: '2/0', amps: 175, mm2: 67.4 }, { awg: '3/0', amps: 200, mm2: 85 }, { awg: '4/0', amps: 230, mm2: 107 }
];
export const RHO_CU = 0.0175; // Ω·mm²/m

export const breakerFor = (amps) => BREAKERS.find((b) => b >= amps * 1.25) || BREAKERS[BREAKERS.length - 1];
export const awgFor = (breaker) => (AWG.find((w) => w.amps >= breaker) || AWG[AWG.length - 1]).awg;

// ---------------- Cuadro de carga ----------------
export function circuitAmps(c) { return (c.va || 0) / (c.volts || 120); }

/** Asigna fases A/B equilibrando la carga (los de 240 V van en ambas). */
export function balancePhases(circuits) {
  let a = 0, b = 0;
  const sorted = [...circuits].sort((x, y) => (y.va || 0) - (x.va || 0));
  sorted.forEach((c) => {
    if (c.volts >= 208 || c.poles >= 2) { c.phase = 'AB'; a += c.va / 2; b += c.va / 2; }
    else if (a <= b) { c.phase = 'A'; a += c.va; } else { c.phase = 'B'; b += c.va; }
  });
  return circuits;
}

export function scheduleTotals(s) {
  const cs = s.circuits || [];
  let a = 0, b = 0;
  cs.forEach((c) => {
    if (c.phase === 'AB') { a += c.va / 2; b += c.va / 2; } else if (c.phase === 'B') b += c.va; else a += c.va;
  });
  const installed = cs.reduce((t, c) => t + (c.va || 0), 0);
  const reserve = installed * (s.reserve ?? 20) / 100;
  const withReserve = installed + reserve;
  const demand = withReserve * (s.demand ?? 100) / 100;
  const volts = s.system === '1F-2H 120V' ? 120 : 240;
  const current = demand / volts;
  const mainBreaker = breakerFor(current);
  const ampsA = a / 120, ampsB = b / 120;
  const unbalance = Math.max(a, b) > 0 ? Math.abs(a - b) / Math.max(a, b) * 100 : 0;
  const spaces = cs.reduce((t, c) => t + (c.poles || 1), 0);
  const panelSizes = [4, 8, 12, 16, 20, 24, 30, 42];
  const panel = panelSizes.find((p) => p >= Math.ceil(spaces * 1.25)) || 42;
  return { installed, reserve, withReserve, demand, current, mainBreaker, feeder: awgFor(mainBreaker), ground: groundFor(mainBreaker), a, b, ampsA, ampsB, unbalance, spaces, panel };
}
function groundFor(br) { return br <= 15 ? '14' : br <= 20 ? '12' : br <= 60 ? '10' : br <= 100 ? '8' : br <= 200 ? '6' : '4'; }

export function newCircuit(n, desc = '', va = 0, volts = 120) {
  const poles = volts >= 208 ? 2 : 1;
  const br = breakerFor(va / volts || 1);
  return { id: uid(), num: n, desc, va, volts, poles, breaker: br, awg: awgFor(br), phase: 'A' };
}
export function refreshCircuit(c) {
  c.poles = c.volts >= 208 ? Math.max(2, c.poles || 2) : 1;
  if (c.autoBreaker !== false) { c.breaker = breakerFor(circuitAmps(c) || 1); c.awg = awgFor(c.breaker); }
  return c;
}

/**
 * Genera circuitos desde los símbolos del plano. Si los símbolos tienen circuito asignado
 * (ej. "C-1") se agrupan por ese número; si no, se agrupan automáticamente:
 * iluminación hasta 1 500 VA por circuito y tomacorrientes hasta 1 440 VA (8 salidas).
 */
export function circuitsFromPlan(elements) {
  const syms = elements.filter((e) => e.type === 'symbol');
  const loadOf = (e) => (e.watts ?? getSymbol(e.sym).watts ?? 0);
  const groups = new Map();
  const auto = { light: [], outlet: [], special: [] };
  syms.forEach((e) => {
    const s = getSymbol(e.sym), w = loadOf(e);
    if (!w) return;
    if (e.circuit) {
      const g = groups.get(e.circuit) || { num: e.circuit, items: [], volts: 120 };
      g.items.push(e); if (['OUTLET_240', 'HEATER'].includes(s.type)) g.volts = 240;
      groups.set(e.circuit, g);
    } else if (s.cat === 'lighting') auto.light.push(e);
    else if (['OUTLET_240', 'HEATER'].includes(s.type)) auto.special.push(e);
    else auto.outlet.push(e);
  });
  const out = [];
  groups.forEach((g) => {
    const va = g.items.reduce((t, e) => t + loadOf(e), 0);
    const kinds = new Set(g.items.map((e) => getSymbol(e.sym).cat));
    const desc = kinds.has('lighting') && kinds.size === 1 ? `Iluminación (${g.items.length} salidas)` : kinds.has('outlets') && kinds.size === 1 ? `Tomacorrientes (${g.items.length} salidas)` : `Circuito mixto (${g.items.length} salidas)`;
    out.push(newCircuit(g.num, desc, va, g.volts));
  });
  let n = out.length + 1;
  const chunk = (list, max, label) => {
    let cur = [], sum = 0;
    const flush = () => { if (cur.length) { out.push(newCircuit(`C-${n++}`, `${label} (${cur.length} salidas)`, sum)); cur = []; sum = 0; } };
    list.forEach((e) => { const w = loadOf(e); if (sum + w > max && cur.length) flush(); cur.push(e); sum += w; });
    flush();
  };
  chunk(auto.light, 1500, 'Iluminación');
  chunk(auto.outlet, 1440, 'Tomacorrientes');
  auto.special.forEach((e) => out.push(newCircuit(`C-${n++}`, getSymbol(e.sym).name, loadOf(e), 240)));
  return balancePhases(out);
}

// ---------------- Presupuesto desde plano ----------------
export function materialsFromPlan(elements) {
  const syms = elements.filter((e) => e.type === 'symbol');
  const count = (pred) => syms.filter(pred).length;
  const conduits = elements.filter((e) => e.type === 'conduit');
  const conduitM = conduits.reduce((t, e) => t + Math.hypot(e.x2 - e.x1, e.y2 - e.y1) / 100 * 1.08, 0);
  const wireM = conduits.reduce((t, e) => t + Math.hypot(e.x2 - e.x1, e.y2 - e.y1) / 100 * 1.15 * (String(e.wires || 'F,N,T').split(',').length), 0);
  const lights = count((e) => getSymbol(e.sym).cat === 'lighting');
  const switches = count((e) => getSymbol(e.sym).cat === 'switches');
  const outlets = count((e) => getSymbol(e.sym).cat === 'outlets');
  const items = [];
  const add = (kind, desc, unit, qty, price, cat) => { if (qty > 0) items.push({ id: uid(), kind, desc, unit, qty: Math.ceil(qty * 100) / 100, price, cat }); };
  add('mat', 'Caja octagonal 4"', 'u', lights, 6.5, 'Cajas');
  add('mat', 'Plafonera / socket de porcelana', 'u', count((e) => e.sym === 'LAMP'), 9, 'Iluminación');
  add('mat', 'Caja rectangular 2×4"', 'u', switches + outlets, 4.5, 'Cajas');
  add('mat', 'Apagador sencillo', 'u', count((e) => e.sym === 'S1'), 18, 'Accesorios');
  add('mat', 'Apagador doble', 'u', count((e) => e.sym === 'S2'), 28, 'Accesorios');
  add('mat', 'Apagador triple', 'u', count((e) => e.sym === 'S3'), 38, 'Accesorios');
  add('mat', 'Apagador de 3 vías', 'u', count((e) => e.sym === 'S3V'), 32, 'Accesorios');
  add('mat', 'Apagador de 4 vías', 'u', count((e) => e.sym === 'S4V'), 55, 'Accesorios');
  add('mat', 'Atenuador (dimmer)', 'u', count((e) => e.sym === 'SD'), 95, 'Accesorios');
  add('mat', 'Tomacorriente doble 120 V', 'u', count((e) => ['OUTLET', 'OUTLET_FLOOR', 'OUTLET_WP'].includes(e.sym)), 22, 'Accesorios');
  add('mat', 'Tomacorriente GFCI', 'u', count((e) => e.sym === 'OUTLET_GFCI'), 135, 'Accesorios');
  add('mat', 'Tomacorriente 240 V', 'u', count((e) => e.sym === 'OUTLET_240'), 65, 'Accesorios');
  add('mat', 'Tubo PVC eléctrico ½" (3 m)', 'u', Math.ceil(conduitM / 3), 14, 'Tubería');
  add('mat', 'Cable THHN 12 AWG', 'm', Math.ceil(wireM), 4.2, 'Cable');
  add('mat', 'Tablero / centro de carga', 'u', count((e) => e.sym === 'PANEL'), 450, 'Protecciones');
  add('lab', 'Salida de iluminación', 'punto', lights, 85, 'Mano de obra');
  add('lab', 'Salida de apagador', 'punto', switches, 65, 'Mano de obra');
  add('lab', 'Salida de tomacorriente', 'punto', outlets, 75, 'Mano de obra');
  add('lab', 'Instalación de tablero', 'global', count((e) => e.sym === 'PANEL'), 600, 'Mano de obra');
  return items;
}

export function budgetTotals(b) {
  const items = b.items || [];
  const mat = items.filter((i) => i.kind === 'mat').reduce((t, i) => t + i.qty * i.price, 0);
  const lab = items.filter((i) => i.kind === 'lab').reduce((t, i) => t + i.qty * i.price, 0);
  const sub = mat + lab;
  const cont = sub * (b.contingency ?? 5) / 100;
  const profit = (sub + cont) * (b.profit ?? 10) / 100;
  const base = sub + cont + profit;
  const tax = base * (b.tax ?? 12) / 100;
  return { mat, lab, sub, cont, profit, tax, total: base + tax };
}

export const CATALOG = [
  ['mat', 'Cable THHN 14 AWG', 'm', 3.2, 'Cable'], ['mat', 'Cable THHN 12 AWG', 'm', 4.2, 'Cable'], ['mat', 'Cable THHN 10 AWG', 'm', 6.5, 'Cable'],
  ['mat', 'Cable THHN 8 AWG', 'm', 10.5, 'Cable'], ['mat', 'Tubo PVC eléctrico ½" (3 m)', 'u', 14, 'Tubería'], ['mat', 'Tubo PVC eléctrico ¾" (3 m)', 'u', 19, 'Tubería'],
  ['mat', 'Poliducto ½" (rollo 100 m)', 'rollo', 285, 'Tubería'], ['mat', 'Caja octagonal 4"', 'u', 6.5, 'Cajas'], ['mat', 'Caja rectangular 2×4"', 'u', 4.5, 'Cajas'],
  ['mat', 'Apagador sencillo', 'u', 18, 'Accesorios'], ['mat', 'Apagador doble', 'u', 28, 'Accesorios'], ['mat', 'Tomacorriente doble 120 V', 'u', 22, 'Accesorios'],
  ['mat', 'Tomacorriente GFCI', 'u', 135, 'Accesorios'], ['mat', 'Breaker 1P 20 A', 'u', 55, 'Protecciones'], ['mat', 'Breaker 2P 30 A', 'u', 125, 'Protecciones'],
  ['mat', 'Centro de carga 8 espacios', 'u', 450, 'Protecciones'], ['mat', 'Varilla de tierra 5/8" × 8\'', 'u', 120, 'Protecciones'],
  ['mat', 'Foco LED 9 W', 'u', 15, 'Iluminación'], ['mat', 'Panel LED 18 W', 'u', 65, 'Iluminación'], ['mat', 'Cinta de aislar', 'u', 8, 'Accesorios'],
  ['lab', 'Salida de iluminación', 'punto', 85, 'Mano de obra'], ['lab', 'Salida de tomacorriente', 'punto', 75, 'Mano de obra'],
  ['lab', 'Salida de apagador', 'punto', 65, 'Mano de obra'], ['lab', 'Instalación de tablero', 'global', 600, 'Mano de obra'],
  ['lab', 'Acometida eléctrica', 'global', 900, 'Mano de obra'], ['lab', 'Canalización (por metro)', 'ml', 18, 'Mano de obra'], ['lab', 'Hora técnica', 'hora', 60, 'Mano de obra']
];
