// Simbología unifilar para planos eléctricos residenciales.
// Cada símbolo se dibuja en coordenadas locales centradas en (0,0); 1 unidad = 1 cm del plano.
// Notación de apagadores: S (sencillo), S₂ (doble), S₃ (triple), S₃V (tres vías / escalera),
// S₄V (cuatro vías), Sd (atenuador). Las letras de control (a, b, c…) indican qué luminarias
// controla cada apagador.

export const CATEGORIES = {
  lighting: { name: 'Iluminación', color: 'var(--c-lamp)' },
  switches: { name: 'Apagadores', color: 'var(--c-switch)' },
  outlets: { name: 'Tomacorrientes', color: 'var(--c-outlet)' },
  panels: { name: 'Tableros', color: 'var(--c-panel)' },
  special: { name: 'Especiales', color: 'var(--c-text)' }
};

const sw = (main, sub) => `<text x="0" y="6" text-anchor="middle" font-size="22" font-weight="700" font-family="Inter, sans-serif" fill="currentColor" stroke="none">${main}${sub ? `<tspan font-size="12" dy="5">${sub}</tspan>` : ''}</text>`;

export const SYMBOLS = [
  // --- Iluminación ---
  { type: 'LAMP', name: 'Foco / luminaria', short: 'Foco', cat: 'lighting', watts: 60, control: true,
    svg: '<circle r="12"/><path d="M-8.5 -8.5L8.5 8.5M8.5 -8.5L-8.5 8.5"/>' },
  { type: 'LED', name: 'Luminaria LED', short: 'LED', cat: 'lighting', watts: 15, control: true,
    svg: '<circle r="12"/><path d="M-8.5 -8.5L8.5 8.5M8.5 -8.5L-8.5 8.5"/><text y="25" text-anchor="middle" font-size="8" font-weight="700" fill="currentColor" stroke="none">LED</text>' },
  { type: 'SPOT', name: 'Spot empotrado', short: 'Spot', cat: 'lighting', watts: 7, control: true,
    svg: '<circle r="9"/><circle r="3" fill="currentColor"/>' },
  { type: 'WALL_LAMP', name: 'Arbotante (pared)', short: 'Arbotante', cat: 'lighting', watts: 40, control: true,
    svg: '<path d="M-12 0A12 12 0 0 1 12 0z"/><path d="M-6 -9L6 0M6 -9L-6 0"/>' },
  { type: 'FLUOR', name: 'Lámpara lineal / tubo', short: 'Lineal', cat: 'lighting', watts: 36, control: true,
    svg: '<rect x="-22" y="-5" width="44" height="10"/><path d="M-22 0H22"/>' },
  { type: 'FAN', name: 'Ventilador de techo', short: 'Ventilador', cat: 'lighting', watts: 75, control: true,
    svg: '<circle r="13"/><path d="M0 0L0 -12M0 0L10.4 6M0 0L-10.4 6"/><circle r="3" fill="currentColor"/>' },
  // --- Apagadores ---
  { type: 'S1', name: 'Apagador sencillo (S)', short: 'S', cat: 'switches', control: true, isSwitch: true, svg: sw('S') },
  { type: 'S2', name: 'Apagador doble (S₂)', short: 'S₂', cat: 'switches', control: true, isSwitch: true, svg: sw('S', '2') },
  { type: 'S3', name: 'Apagador triple (S₃)', short: 'S₃', cat: 'switches', control: true, isSwitch: true, svg: sw('S', '3') },
  { type: 'S3V', name: 'Apagador de 3 vías / escalera (S₃V)', short: 'S₃V', cat: 'switches', control: true, isSwitch: true, svg: sw('S', '3V') },
  { type: 'S4V', name: 'Apagador de 4 vías (S₄V)', short: 'S₄V', cat: 'switches', control: true, isSwitch: true, svg: sw('S', '4V') },
  { type: 'SD', name: 'Atenuador / dimmer (Sd)', short: 'Sd', cat: 'switches', control: true, isSwitch: true, svg: sw('S', 'd') },
  // --- Tomacorrientes ---
  { type: 'OUTLET', name: 'Tomacorriente doble 120 V', short: 'Toma', cat: 'outlets', watts: 180,
    svg: '<circle r="10"/><path d="M-4 -14V14M4 -14V14"/>' },
  { type: 'OUTLET_GFCI', name: 'Tomacorriente GFCI (baño/cocina)', short: 'GFCI', cat: 'outlets', watts: 180,
    svg: '<circle r="10"/><path d="M-4 -14V14M4 -14V14"/><text y="25" text-anchor="middle" font-size="8" font-weight="700" fill="currentColor" stroke="none">GFCI</text>' },
  { type: 'OUTLET_240', name: 'Tomacorriente 240 V', short: '240 V', cat: 'outlets', watts: 1500,
    svg: '<circle r="10"/><path d="M-5 -14V14M0 -14V14M5 -14V14"/>' },
  { type: 'OUTLET_WP', name: 'Tomacorriente intemperie', short: 'Intemp.', cat: 'outlets', watts: 180,
    svg: '<circle r="10"/><path d="M-4 -14V14M4 -14V14"/><text y="25" text-anchor="middle" font-size="8" font-weight="700" fill="currentColor" stroke="none">IP</text>' },
  { type: 'OUTLET_FLOOR', name: 'Tomacorriente de piso', short: 'Piso', cat: 'outlets', watts: 180,
    svg: '<rect x="-12" y="-12" width="24" height="24"/><circle r="7"/><path d="M-3 -7V7M3 -7V7"/>' },
  // --- Tableros ---
  { type: 'PANEL', name: 'Tablero principal (TP)', short: 'TP', cat: 'panels', label: 'TP',
    svg: '<rect x="-22" y="-12" width="44" height="24"/><path d="M-22 12L22 -12V12z" fill="currentColor"/>' },
  { type: 'SUBPANEL', name: 'Subtablero (ST)', short: 'ST', cat: 'panels', label: 'ST',
    svg: '<rect x="-18" y="-10" width="36" height="20"/><path d="M-18 10L18 -10" />' },
  { type: 'METER', name: 'Medidor / contador', short: 'Medidor', cat: 'panels',
    svg: '<circle r="13"/><text y="6" text-anchor="middle" font-size="16" font-weight="700" fill="currentColor" stroke="none">M</text>' },
  { type: 'GROUND', name: 'Puesta a tierra', short: 'Tierra', cat: 'panels',
    svg: '<path d="M0 -14V0M-12 0H12M-8 5H8M-4 10H4"/>' },
  // --- Especiales ---
  { type: 'BELL', name: 'Timbre', short: 'Timbre', cat: 'special', watts: 10,
    svg: '<path d="M-10 6V-2A10 10 0 0 1 10 -2V6z"/><path d="M-13 6H13M-3 10H3"/>' },
  { type: 'BELL_BTN', name: 'Botón de timbre', short: 'Botón', cat: 'special',
    svg: '<rect x="-8" y="-8" width="16" height="16"/><circle r="4" fill="currentColor"/>' },
  { type: 'TV', name: 'Salida de TV / cable', short: 'TV', cat: 'special',
    svg: '<path d="M0 -12L12 10H-12z"/><text y="7" text-anchor="middle" font-size="8" font-weight="700" fill="currentColor" stroke="none">TV</text>' },
  { type: 'DATA', name: 'Salida de datos / internet', short: 'Datos', cat: 'special',
    svg: '<path d="M0 -12L12 10H-12z"/><text y="7" text-anchor="middle" font-size="9" font-weight="700" fill="currentColor" stroke="none">D</text>' },
  { type: 'SMOKE', name: 'Detector de humo', short: 'Humo', cat: 'special', watts: 5,
    svg: '<circle r="11"/><text y="5" text-anchor="middle" font-size="12" font-weight="700" fill="currentColor" stroke="none">DH</text>' },
  { type: 'HEATER', name: 'Calentador / ducha eléctrica', short: 'Ducha', cat: 'special', watts: 4500,
    svg: '<rect x="-12" y="-12" width="24" height="24"/><path d="M-12 -12L12 12M12 -12L-12 12"/>' }
];

const BY_TYPE = Object.fromEntries(SYMBOLS.map((s) => [s.type, s]));
export const getSymbol = (type) => BY_TYPE[type] || BY_TYPE.LAMP;
export const symbolColor = (type) => CATEGORIES[getSymbol(type).cat].color;

/** SVG suelto (para botones de paleta y leyendas). */
export function symbolPreview(type, size = 34) {
  const s = getSymbol(type);
  return `<svg viewBox="-26 -20 52 44" width="${size}" height="${Math.round(size * 0.88)}" style="color:${symbolColor(type)}" aria-hidden="true">
    <g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${s.svg}</g></svg>`;
}

/** Siguiente letra de control libre (a, b, c… z, a1, a2…). */
export function nextControlLetter(elements) {
  const used = new Set();
  elements.forEach((e) => String(e.ctrl || '').split(/[\s,;]+/).filter(Boolean).forEach((l) => used.add(l.toLowerCase())));
  for (let c = 97; c <= 122; c++) { const l = String.fromCharCode(c); if (!used.has(l)) return l; }
  let i = 1; while (used.has('a' + i)) i++; return 'a' + i;
}
