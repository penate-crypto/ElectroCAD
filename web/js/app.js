// ElectroCAD PWA — enrutador por hash (#/ruta) para funcionar en cualquier hosting estático.
import { applyTheme, toast } from './ui.js';
import { registerSW } from './pwa.js';
import { home } from './views/home.js';
import { plansList } from './views/plans.js';
import { editor } from './views/editor.js';
import { calcHub, calcTool } from './views/calc.js';
import { loadsList, loadDetail } from './views/loads.js';
import { budgetsList, budgetDetail } from './views/budgets.js';
import { projectsList, projectDetail } from './views/projects.js';
import { settings } from './views/settings.js';

const root = document.getElementById('app');
let cleanup = null;

const ROUTES = [
  [/^\/?(home)?$/, () => home],
  [/^\/plans$/, () => plansList],
  [/^\/plans\/([\w-]+)$/, (m) => (el) => editor(el, m[1])],
  [/^\/calc$/, () => calcHub],
  [/^\/calc\/([\w-]+)$/, (m) => (el) => calcTool(el, m[1])],
  [/^\/loads$/, () => loadsList],
  [/^\/loads\/([\w-]+)$/, (m) => (el, q) => loadDetail(el, m[1], q)],
  [/^\/budgets$/, () => budgetsList],
  [/^\/budgets\/([\w-]+)$/, (m) => (el, q) => budgetDetail(el, m[1], q)],
  [/^\/projects$/, () => projectsList],
  [/^\/projects\/([\w-]+)$/, (m) => (el) => projectDetail(el, m[1])],
  [/^\/settings$/, () => settings]
];

async function route() {
  const raw = location.hash.replace(/^#/, '') || '/home';
  const [path, qs = ''] = raw.split('?');
  const params = new URLSearchParams(qs);
  let view = null;
  for (const [re, make] of ROUTES) { const m = path.match(re); if (m) { view = make(m); break; } }
  if (!view) { location.replace('#/home'); return; }
  try { cleanup?.(); } catch (e) { /* noop */ }
  cleanup = null;
  document.getElementById('sheet-root').innerHTML = '';
  // Contenedor nuevo en cada pantalla: evita listeners duplicados
  const el = document.createElement('div');
  root.replaceChildren(el);
  try {
    const c = await view(el, params);
    if (typeof c === 'function') cleanup = c;
  } catch (e) {
    console.error(e);
    el.innerHTML = `<main class="page"><div class="card" style="margin-top:24px"><h3>Algo salió mal</h3><p class="muted">${String(e.message || e)}</p><a class="btn" href="#/home">Volver al inicio</a></div></main>`;
  }
  if (!path.startsWith('/plans/')) window.scrollTo(0, 0);
}

window.addEventListener('hashchange', route);
window.addEventListener('ecad:refresh', route);
matchMedia('(prefers-color-scheme: dark)').addEventListener('change', applyTheme);
window.addEventListener('error', (e) => console.error(e.error || e.message));
window.addEventListener('unhandledrejection', (e) => { console.error(e.reason); toast('Error: ' + (e.reason?.message || e.reason)); });

applyTheme();
route();
registerSW();
