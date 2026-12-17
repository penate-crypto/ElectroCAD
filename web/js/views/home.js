import { icon } from '../icons.js';
import { db, getSettings } from '../db.js';
import { esc, secStyle, SECTIONS, dateStr } from '../ui.js';
import { canInstall, promptInstall } from '../pwa.js';

const DESCS = {
  plans: 'Diseña planos unifilares con focos, apagadores S, tomas y tuberías.',
  calc: 'Ley de Ohm, watts, HP, factor de potencia, caída de tensión y más.',
  loads: 'Circuitos, balance de fases, breaker principal y acometida.',
  budgets: 'Materiales, mano de obra, imprevistos, utilidad e IVA.',
  projects: 'Plano → cuadro de carga → presupuesto, entregados juntos.'
};
const ROUTES = { plans: 'plans', loads: 'loads', budgets: 'budgets', projects: 'projects' };

export async function home(app) {
  const s = getSettings();
  const name = (s.creator.name || '').split(' ')[0];
  const recents = [];
  for (const [store, key] of Object.entries({ plans: 'plans', loads: 'loads', budgets: 'budgets', projects: 'projects' })) {
    (await db.all(store)).forEach((d) => recents.push({ ...d, key }));
  }
  recents.sort((a, b) => b.updatedAt - a.updatedAt);
  const h = new Date().getHours();
  const greet = h < 12 ? 'Buenos días' : h < 19 ? 'Buenas tardes' : 'Buenas noches';

  app.innerHTML = `<header class="topbar"><div class="topbar-inner">
      <div class="iconbox" style="--sec:var(--primary);width:40px;height:40px">${icon('bolt')}</div>
      <div class="titles"><h1>ElectroCAD</h1><div class="sub">Planos eléctricos residenciales</div></div>
      <button class="btn ghost small install-only-browser ${canInstall() ? '' : 'hidden'}" id="install">${icon('install')}<span class="hide-sm">Instalar app</span></button>
      <a class="icon-btn" href="#/settings" aria-label="Ajustes">${icon('settings')}</a>
    </div></header>
  <main class="page">
    <section class="hero">
      <svg class="bolt" viewBox="0 0 24 24" fill="currentColor"><path d="M13 2L4 14h7l-1 8 9-12h-7z"/></svg>
      <div style="font-size:13px;font-weight:600;opacity:.85">${greet}${name ? `, ${esc(name)}` : ''}</div>
      <h2>¿Qué vamos a diseñar hoy?</h2>
      <p>Todo se guarda en este dispositivo y funciona sin internet.</p>
    </section>
    <div class="modules">
      ${Object.entries(SECTIONS).map(([k, sec]) => `
        <a class="card click accent module ${k === 'projects' ? 'wide' : ''}" href="${sec.route}" style="${secStyle(k)};text-decoration:none;color:inherit" data-testid="home-${k}">
          <div class="iconbox">${icon(sec.icon)}</div>
          <div><h3>${esc(sec.name)}</h3><div class="desc">${esc(DESCS[k])}</div></div>
        </a>`).join('')}
    </div>
    <div class="section-h"><h2>Recientes</h2></div>
    ${recents.length ? `<div class="list">${recents.slice(0, 8).map((d) => `
      <a class="card recent click" href="#/${ROUTES[d.key]}/${d.id}" style="${secStyle(d.key)};text-decoration:none;color:inherit">
        <div class="iconbox">${icon(SECTIONS[d.key].icon)}</div>
        <div style="min-width:0;flex:1"><b style="display:block;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(d.name)}</b>
        <div class="small muted">${esc(SECTIONS[d.key].short)} · ${dateStr(d.updatedAt)}</div></div>${icon('arrowRight')}</a>`).join('')}</div>`
      : `<div class="card muted small">Aún no hay documentos. Empieza creando un plano eléctrico.</div>`}
  </main>`;
  app.querySelector('#install')?.addEventListener('click', promptInstall);
}
