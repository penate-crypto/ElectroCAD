// Dibujo SVG de los elementos del plano (editor, miniaturas y PDF).
import { getSymbol, symbolColor } from './symbols.js';
import { esc } from './ui.js';

export const SEGMENT_TYPES = ['wall', 'door', 'window', 'conduit', 'dim'];
const f = (n) => (Math.round(n * 10) / 10).toString();

export function len(e) { return Math.hypot(e.x2 - e.x1, e.y2 - e.y1); }

/** Punto de control de la curva de un tubo (estilo unifilar: arco suave). */
export function conduitCtrl(e) {
  const mx = (e.x1 + e.x2) / 2, my = (e.y1 + e.y2) / 2;
  if (e.curve === false) return { x: mx, y: my };
  const L = len(e) || 1, nx = -(e.y2 - e.y1) / L, ny = (e.x2 - e.x1) / L;
  const bend = Math.min(L * 0.18, 60) * (e.bend || 1);
  return { x: mx + nx * bend, y: my + ny * bend };
}

function wallSvg(e) {
  return `<line x1="${f(e.x1)}" y1="${f(e.y1)}" x2="${f(e.x2)}" y2="${f(e.y2)}" stroke="var(--c-wall)" stroke-width="${e.thick || 15}" stroke-linecap="square"/>`;
}

function doorSvg(e) {
  const L = len(e) || 1, dx = (e.x2 - e.x1) / L, dy = (e.y2 - e.y1) / L;
  const flip = e.flip ? -1 : 1;
  const lx = e.x1 + dy * L * flip, ly = e.y1 - dx * L * flip;
  return `<line x1="${f(e.x1)}" y1="${f(e.y1)}" x2="${f(e.x2)}" y2="${f(e.y2)}" stroke="var(--canvas)" stroke-width="19"/>
    <line x1="${f(e.x1)}" y1="${f(e.y1)}" x2="${f(lx)}" y2="${f(ly)}" stroke="var(--c-wall)" stroke-width="3"/>
    <path d="M${f(e.x2)} ${f(e.y2)}A${f(L)} ${f(L)} 0 0 ${flip > 0 ? 0 : 1} ${f(lx)} ${f(ly)}" fill="none" stroke="var(--c-wall)" stroke-width="1.4" stroke-dasharray="5 4"/>`;
}

function windowSvg(e) {
  const L = len(e) || 1, nx = -(e.y2 - e.y1) / L * 6, ny = (e.x2 - e.x1) / L * 6;
  return `<line x1="${f(e.x1)}" y1="${f(e.y1)}" x2="${f(e.x2)}" y2="${f(e.y2)}" stroke="var(--canvas)" stroke-width="19"/>
    <path d="M${f(e.x1 + nx)} ${f(e.y1 + ny)}L${f(e.x2 + nx)} ${f(e.y2 + ny)}M${f(e.x1 - nx)} ${f(e.y1 - ny)}L${f(e.x2 - nx)} ${f(e.y2 - ny)}M${f(e.x1)} ${f(e.y1)}L${f(e.x2)} ${f(e.y2)}M${f(e.x1 + nx)} ${f(e.y1 + ny)}L${f(e.x1 - nx)} ${f(e.y1 - ny)}M${f(e.x2 + nx)} ${f(e.y2 + ny)}L${f(e.x2 - nx)} ${f(e.y2 - ny)}" stroke="var(--c-wall)" stroke-width="1.6" fill="none"/>`;
}

function dimSvg(e) {
  const L = len(e) || 1, nx = -(e.y2 - e.y1) / L * 8, ny = (e.x2 - e.x1) / L * 8;
  const mx = (e.x1 + e.x2) / 2, my = (e.y1 + e.y2) / 2;
  let ang = Math.atan2(e.y2 - e.y1, e.x2 - e.x1) * 180 / Math.PI;
  if (ang > 90 || ang < -90) ang += 180;
  return `<path d="M${f(e.x1)} ${f(e.y1)}L${f(e.x2)} ${f(e.y2)}M${f(e.x1 + nx)} ${f(e.y1 + ny)}L${f(e.x1 - nx)} ${f(e.y1 - ny)}M${f(e.x2 + nx)} ${f(e.y2 + ny)}L${f(e.x2 - nx)} ${f(e.y2 - ny)}" stroke="var(--c-text)" stroke-width="1.2" fill="none"/>
    <text x="${f(mx)}" y="${f(my - 6)}" transform="rotate(${f(ang)} ${f(mx)} ${f(my)})" text-anchor="middle" font-size="12" font-family="JetBrains Mono, monospace" fill="var(--c-text)">${(L / 100).toFixed(2)} m</text>`;
}

const WIRE_LEN = { F: 9, N: 15, R: 9, T: 9 };
function conduitSvg(e) {
  const c = conduitCtrl(e);
  const dash = e.mount === 'floor' ? ' stroke-dasharray="12 7"' : '';
  let out = `<path d="M${f(e.x1)} ${f(e.y1)}Q${f(c.x)} ${f(c.y)} ${f(e.x2)} ${f(e.y2)}" fill="none" stroke="var(--c-conduit)" stroke-width="2.4"${dash}/>`;
  // Marcas de conductores en el punto medio de la curva
  const mx = 0.25 * e.x1 + 0.5 * c.x + 0.25 * e.x2, my = 0.25 * e.y1 + 0.5 * c.y + 0.25 * e.y2;
  const L = len(e) || 1, tx = (e.x2 - e.x1) / L, ty = (e.y2 - e.y1) / L;
  const wires = String(e.wires || 'F,N,T').split(',').filter(Boolean);
  const start = -((wires.length - 1) * 5) / 2;
  wires.forEach((w, i) => {
    const off = start + i * 5, cx = mx + tx * off, cy = my + ty * off;
    const h = WIRE_LEN[w] || 9;
    // Diagonal a 60° respecto al tubo
    const ax = -ty * 0.87 + tx * 0.5, ay = tx * 0.87 + ty * 0.5;
    out += `<line x1="${f(cx - ax * h)}" y1="${f(cy - ay * h)}" x2="${f(cx + ax * h)}" y2="${f(cy + ay * h)}" stroke="var(--c-conduit)" stroke-width="1.6"/>`;
    if (w === 'T') out += `<circle cx="${f(cx + ax * h)}" cy="${f(cy + ay * h)}" r="2.2" fill="var(--c-conduit)"/>`;
    if (w === 'R') out += `<circle cx="${f(cx + ax * h)}" cy="${f(cy + ay * h)}" r="2.4" fill="var(--canvas)" stroke="var(--c-conduit)" stroke-width="1.2"/>`;
  });
  if (e.homeRun) {
    // Flecha de retorno al tablero en el extremo final
    const ex = e.x2 - c.x, ey = e.y2 - c.y, el = Math.hypot(ex, ey) || 1, ux = ex / el, uy = ey / el;
    const bx = e.x2 - ux * 14, by = e.y2 - uy * 14;
    out += `<path d="M${f(e.x2)} ${f(e.y2)}L${f(bx - uy * 6)} ${f(by + ux * 6)}L${f(bx + uy * 6)} ${f(by - ux * 6)}z" fill="var(--c-conduit)"/>`;
    if (e.circuit) out += `<text x="${f(e.x2 + ux * 10)}" y="${f(e.y2 + uy * 10 + 4)}" font-size="12" font-weight="700" font-family="JetBrains Mono, monospace" fill="var(--c-conduit)">${esc(e.circuit)}</text>`;
  } else if (e.circuit && e.showCircuit !== false) {
    out += `<text x="${f(mx - ty * 16)}" y="${f(my + tx * 16 + 4)}" text-anchor="middle" font-size="10" font-family="JetBrains Mono, monospace" fill="var(--c-conduit)">${esc(e.circuit)}</text>`;
  }
  return out;
}

function textSvg(e) {
  const room = e.style !== 'note';
  return `<text x="${f(e.x1)}" y="${f(e.y1)}" text-anchor="middle" dominant-baseline="middle" font-size="${e.size || (room ? 16 : 12)}" font-weight="${room ? 700 : 400}" letter-spacing="${room ? 1 : 0}" font-family="Inter, sans-serif" fill="var(--c-text)">${esc(room ? String(e.text || '').toUpperCase() : e.text || '')}</text>`;
}

function symbolSvg(e, opts) {
  const s = getSymbol(e.sym);
  const color = symbolColor(e.sym);
  const sc = e.scale || 1;
  let out = `<g transform="translate(${f(e.x1)} ${f(e.y1)}) rotate(${f(e.rot || 0)}) scale(${sc})" style="color:${color}">
    <circle r="22" fill="transparent" stroke="none"/>
    <g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${s.svg}</g></g>`;
  const label = e.label || s.label;
  if (label) out += `<text x="${f(e.x1)}" y="${f(e.y1 - 18 * sc)}" text-anchor="middle" font-size="12" font-weight="800" font-family="Inter, sans-serif" fill="${color}">${esc(label)}</text>`;
  if (e.ctrl) out += `<text x="${f(e.x1 + 15 * sc)}" y="${f(e.y1 - 10 * sc)}" font-size="12" font-style="italic" font-weight="700" font-family="Inter, sans-serif" fill="${color}">${esc(e.ctrl)}</text>`;
  if (e.circuit && opts.circuits !== false) out += `<text x="${f(e.x1 + 15 * sc)}" y="${f(e.y1 + 20 * sc)}" font-size="9.5" font-family="JetBrains Mono, monospace" fill="var(--c-text)" opacity=".85">${esc(e.circuit)}</text>`;
  return out;
}

export function elementSvg(e, opts = {}) {
  switch (e.type) {
    case 'wall': return wallSvg(e);
    case 'door': return doorSvg(e);
    case 'window': return windowSvg(e);
    case 'dim': return dimSvg(e);
    case 'conduit': return conduitSvg(e);
    case 'text': return textSvg(e);
    case 'symbol': return symbolSvg(e, opts);
    default: return '';
  }
}

// Orden de dibujo: muros abajo, luego aberturas, tubos, textos y símbolos arriba
const Z = { wall: 0, door: 1, window: 1, dim: 2, conduit: 3, text: 4, symbol: 5 };
export function sortForDraw(els) { return [...els].sort((a, b) => (Z[a.type] ?? 9) - (Z[b.type] ?? 9)); }

/** Escena completa; `interactive` añade zonas de toque y atributos data-id. */
export function sceneSvg(elements, { interactive = false, hidden = {}, circuits = true } = {}) {
  return sortForDraw(elements).filter((e) => !hidden[layerOf(e)]).map((e) => {
    const body = elementSvg(e, { circuits });
    if (!interactive) return body;
    let hit = '';
    if (SEGMENT_TYPES.includes(e.type)) {
      const c = e.type === 'conduit' ? conduitCtrl(e) : null;
      hit = c ? `<path d="M${f(e.x1)} ${f(e.y1)}Q${f(c.x)} ${f(c.y)} ${f(e.x2)} ${f(e.y2)}" fill="none" stroke="transparent" stroke-width="22"/>`
        : `<line x1="${f(e.x1)}" y1="${f(e.y1)}" x2="${f(e.x2)}" y2="${f(e.y2)}" stroke="transparent" stroke-width="22"/>`;
    } else if (e.type === 'text') {
      hit = `<rect x="${f(e.x1 - 40)}" y="${f(e.y1 - 14)}" width="80" height="28" fill="transparent"/>`;
    }
    return `<g data-id="${e.id}">${hit}${body}</g>`;
  }).join('');
}

export function layerOf(e) {
  if (e.type === 'symbol') return getSymbol(e.sym).cat;
  if (['wall', 'door', 'window'].includes(e.type)) return 'arch';
  if (e.type === 'conduit') return 'conduit';
  return 'text';
}

export function bounds(elements, pad = 40) {
  if (!elements.length) return { x: 0, y: 0, w: 800, h: 500 };
  let x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity;
  const add = (x, y, r = 0) => { if (!Number.isFinite(x) || !Number.isFinite(y)) return; x0 = Math.min(x0, x - r); y0 = Math.min(y0, y - r); x1 = Math.max(x1, x + r); y1 = Math.max(y1, y + r); };
  elements.forEach((e) => {
    if (SEGMENT_TYPES.includes(e.type)) {
      add(e.x1, e.y1, 10); add(e.x2, e.y2, 10);
      if (e.type === 'conduit') { const c = conduitCtrl(e); add((e.x1 + 2 * c.x + e.x2) / 4, (e.y1 + 2 * c.y + e.y2) / 4, 10); }
    } else add(e.x1, e.y1, e.type === 'text' ? 50 : 30);
  });
  if (!Number.isFinite(x0)) return { x: 0, y: 0, w: 800, h: 500 };
  return { x: x0 - pad, y: y0 - pad, w: x1 - x0 + pad * 2, h: y1 - y0 + pad * 2 };
}

/** SVG independiente (miniaturas, exportación). */
export function standaloneSvg(elements, { width, height, pad = 40, background = true } = {}) {
  const b = bounds(elements, pad);
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${f(b.x)} ${f(b.y)} ${f(b.w)} ${f(b.h)}" ${width ? `width="${width}"` : ''} ${height ? `height="${height}"` : ''} preserveAspectRatio="xMidYMid meet">
    ${background ? `<rect x="${f(b.x)}" y="${f(b.y)}" width="${f(b.w)}" height="${f(b.h)}" fill="var(--canvas)"/>` : ''}
    ${sceneSvg(elements)}</svg>`;
}

/** Variables de color fijas para exportar fuera de la app (SVG/PNG/PDF en blanco). */
export const PRINT_VARS = '--canvas:#FFFFFF;--c-wall:#111827;--c-lamp:#B45309;--c-switch:#1D4ED8;--c-outlet:#047857;--c-panel:#B91C1C;--c-conduit:#6D28D9;--c-text:#1F2937;';
export function resolveVars(svg) {
  const map = Object.fromEntries(PRINT_VARS.split(';').filter(Boolean).map((p) => p.split(':')));
  return svg.replace(/var\((--[a-z-]+)\)/g, (m, v) => map[v] || '#111827');
}
