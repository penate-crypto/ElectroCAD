import { icon } from './icons.js';
import { getSettings } from './db.js';

export const SECTIONS = {
  plans: { name: 'Planos eléctricos', short: 'Planos', icon: 'plan', var: '--sec-plans', route: '#/plans' },
  calc: { name: 'Calculadora eléctrica', short: 'Calculadora', icon: 'calc', var: '--sec-calc', route: '#/calc' },
  loads: { name: 'Cuadros de carga', short: 'Cuadro de carga', icon: 'loads', var: '--sec-loads', route: '#/loads' },
  budgets: { name: 'Presupuestos', short: 'Presupuesto', icon: 'budget', var: '--sec-budgets', route: '#/budgets' },
  projects: { name: 'Proyectos', short: 'Proyecto', icon: 'project', var: '--sec-projects', route: '#/projects' }
};

export const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
export const num = (v, d = 0) => { const n = parseFloat(String(v).replace(',', '.')); return Number.isFinite(n) ? n : d; };
export function fmt(n, dec = 0) {
  if (!Number.isFinite(n)) return '—';
  return n.toLocaleString('es', { minimumFractionDigits: dec, maximumFractionDigits: dec });
}
export function money(n) {
  const cur = getSettings().currency || 'Q';
  return `${cur} ${fmt(n, 2)}`;
}
export function dateStr(ts) {
  return new Date(ts || Date.now()).toLocaleDateString('es', { day: '2-digit', month: 'short', year: 'numeric' });
}
export function secStyle(key) {
  const s = SECTIONS[key];
  if (!s) return '';
  return `--sec: var(${s.var}); --on-sec: var(--sec-on, #fff);`;
}

export function applyTheme() {
  const m = getSettings().theme;
  const dark = m === 'dark' || (m === 'system' && matchMedia('(prefers-color-scheme: dark)').matches);
  document.documentElement.dataset.theme = dark ? 'dark' : 'light';
  document.getElementById('meta-theme')?.setAttribute('content', dark ? '#141414' : '#2563EB');
  // En el tema oscuro los colores de sección son claros: el texto sobre ellos va oscuro
  document.documentElement.style.setProperty('--sec-on', dark ? '#141414' : '#FFFFFF');
}

export function topbar({ title, sub = '', back = '#/home', actions = '', sec = '' }) {
  return `<header class="topbar" style="${secStyle(sec)}">
    <div class="topbar-inner">
      ${back ? `<a class="icon-btn" href="${back}" aria-label="Regresar" data-back>${icon('back')}</a>` : ''}
      <div class="titles"><h1>${esc(title)}</h1>${sub ? `<div class="sub">${sub}</div>` : ''}</div>
      ${actions}
    </div>
  </header><div class="sec-line" style="${secStyle(sec)}"></div>`;
}

export function toast(msg, ms = 2600) {
  const root = document.getElementById('toast-root');
  const t = document.createElement('div');
  t.className = 'toast';
  t.textContent = msg;
  root.appendChild(t);
  setTimeout(() => t.remove(), ms);
}

/**
 * Hoja inferior (móvil) / diálogo (escritorio). Devuelve los valores de los campos con `name`,
 * o null si se cancela.
 */
export function sheet({ title, sec = '', html = '', confirm = 'Guardar', cancel = 'Cancelar', danger = false, validate, onMount, extra = '' }) {
  return new Promise((resolve) => {
    const root = document.getElementById('sheet-root');
    const scrim = document.createElement('div');
    scrim.className = 'scrim';
    scrim.innerHTML = `<form class="sheet" style="${secStyle(sec)}" novalidate>
      <div class="grab"></div>
      <h2>${esc(title)}</h2>
      <div class="stack">${html}</div>
      <div class="err small" style="color:var(--danger);margin-top:8px"></div>
      <div class="actions">
        ${cancel ? `<button type="button" class="btn ghost" data-cancel>${esc(cancel)}</button>` : ''}
        ${extra}
        ${confirm ? `<button type="submit" class="btn ${danger ? 'danger' : sec ? 'sec' : ''}">${esc(confirm)}</button>` : ''}
      </div>
    </form>`;
    root.appendChild(scrim);
    const form = scrim.querySelector('form');
    const close = (val) => { scrim.remove(); document.removeEventListener('keydown', onKey); resolve(val); };
    const onKey = (e) => { if (e.key === 'Escape') close(null); };
    document.addEventListener('keydown', onKey);
    scrim.addEventListener('pointerdown', (e) => { if (e.target === scrim) close(null); });
    form.querySelector('[data-cancel]')?.addEventListener('click', () => close(null));
    form.addEventListener('submit', (e) => {
      e.preventDefault();
      const vals = readForm(form);
      const err = validate ? validate(vals) : '';
      if (err) { form.querySelector('.err').textContent = err; return; }
      close(vals);
    });
    onMount?.(form, close);
    const first = form.querySelector('input:not([type=hidden]):not([type=checkbox]), select, textarea');
    if (first && matchMedia('(pointer: fine)').matches) first.focus();
  });
}

export function readForm(form) {
  const vals = {};
  form.querySelectorAll('[name]').forEach((el) => {
    if (el.type === 'checkbox') vals[el.name] = el.checked;
    else if (el.type === 'radio') { if (el.checked) vals[el.name] = el.value; }
    else if (el.type === 'number' || el.dataset.num !== undefined) vals[el.name] = num(el.value);
    else vals[el.name] = el.value.trim();
  });
  return vals;
}

export const confirmSheet = (title, message, confirm = 'Eliminar') =>
  sheet({ title, html: `<p class="muted" style="margin:0">${esc(message)}</p>`, confirm, danger: true }).then((v) => v !== null);

export function field(label, name, value = '', opts = {}) {
  const { type = 'text', placeholder = '', step = 'any', mono = false, required = false, list = '' } = opts;
  return `<label class="field"><span>${esc(label)}${required ? ' *' : ''}</span>
    <input class="input ${mono || type === 'number' ? 'mono' : ''}" name="${name}" type="${type}" value="${esc(value)}" placeholder="${esc(placeholder)}" ${type === 'number' ? `step="${step}" inputmode="decimal"` : ''} ${list ? `list="${list}"` : ''}></label>`;
}
export function select(label, name, options, value) {
  return `<label class="field"><span>${esc(label)}</span><select class="input" name="${name}">${options
    .map((o) => { const [v, t] = Array.isArray(o) ? o : [o, o]; return `<option value="${esc(v)}" ${String(v) === String(value) ? 'selected' : ''}>${esc(t)}</option>`; })
    .join('')}</select></label>`;
}

export function emptyState(sec, title, msg, btn = '', action = '') {
  return `<div class="empty" style="${secStyle(sec)}"><div class="iconbox">${icon(SECTIONS[sec]?.icon || 'bolt')}</div>
    <h3>${esc(title)}</h3><p>${esc(msg)}</p>${btn ? `<button class="btn sec" data-action="${action}">${icon('plus')}${esc(btn)}</button>` : ''}</div>`;
}

export function download(filename, content, type = 'application/octet-stream') {
  const blob = content instanceof Blob ? content : new Blob([content], { type });
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  setTimeout(() => { URL.revokeObjectURL(a.href); a.remove(); }, 1000);
}
export const slug = (s) => (s || 'documento').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/[^a-z0-9]+/gi, '-').replace(/^-|-$/g, '').toLowerCase();

/** Vuelve a dibujar la pantalla actual (contenedor nuevo, sin listeners duplicados). */
export const refresh = () => window.dispatchEvent(new Event('ecad:refresh'));
