import { icon } from '../icons.js';
import { db, STORES, getSettings, saveSettings } from '../db.js';
import { topbar, esc, toast, download, applyTheme, confirmSheet } from '../ui.js';
import { canInstall, promptInstall } from '../pwa.js';

export function settings(app) {
  const s = getSettings();
  app.innerHTML = `${topbar({ title: 'Ajustes' })}
  <main class="page stack" style="max-width:720px">
    <div class="card"><div class="card-title">Tema</div>
      <div class="seg" id="theme">${[['light', 'sun', 'Claro profesional'], ['dark', 'moon', 'Industrial voltaje'], ['system', 'settings', 'Sistema']].map(([k, ic, n]) => `<button data-t="${k}" class="${s.theme === k ? 'on' : ''}">${icon(ic)}${n}</button>`).join('')}</div></div>
    <form class="card stack" id="prof"><div class="card-title" style="margin:0">Perfil del creador (aparece en los PDF)</div>
      ${[['name', 'Nombre completo'], ['title', 'Cargo / título'], ['company', 'Empresa'], ['phone', 'Teléfono'], ['email', 'Correo']].map(([k, l]) => `<label class="field"><span>${l}</span><input class="input" name="${k}" value="${esc(s.creator[k] || '')}"></label>`).join('')}
      <button class="btn">${icon('check')}Guardar perfil</button></form>
    <div class="card"><div class="card-title">Editor</div>
      <label class="field"><span>Tamaño de cuadrícula</span><select class="input" id="grid">${[[10, '10 cm'], [20, '20 cm'], [25, '25 cm'], [50, '50 cm']].map(([v, n]) => `<option value="${v}" ${s.gridSize === v ? 'selected' : ''}>${n}</option>`).join('')}</select></label></div>
    <div class="card stack"><div class="card-title" style="margin:0">Datos y respaldo</div>
      <p class="small muted" style="margin:0">Tus planos, cuadros y presupuestos se guardan solo en este dispositivo y navegador. Exporta un respaldo para pasarlos a otro equipo.</p>
      <div class="row wrap"><button class="btn ghost" id="exp">${icon('download')}Exportar respaldo</button>
      <label class="btn ghost">${icon('upload')}Importar respaldo<input type="file" id="imp" accept=".json,application/json" hidden></label>
      <button class="btn ghost" id="wipe" style="color:var(--danger)">${icon('trash')}Borrar todo</button></div></div>
    <div class="card stack"><div class="card-title" style="margin:0">Aplicación</div>
      <p class="small muted" style="margin:0">ElectroCAD web es una PWA: se instala como app en Android, iPhone, Windows, macOS, Linux y ChromeOS, y funciona sin conexión.</p>
      ${canInstall() ? `<button class="btn" id="install">${icon('install')}Instalar ElectroCAD</button>` : ''}
      <p class="small muted" style="margin:0">Versión web 1.0.0</p></div>
  </main>`;
  const $ = (q) => app.querySelector(q);
  $('#theme').onclick = (e) => {
    const b = e.target.closest('[data-t]'); if (!b) return;
    saveSettings({ theme: b.dataset.t }); applyTheme();
    app.querySelectorAll('#theme button').forEach((x) => x.classList.toggle('on', x === b));
  };
  $('#prof').onsubmit = (e) => {
    e.preventDefault();
    const f = e.target, creator = {};
    ['name', 'title', 'company', 'phone', 'email'].forEach((k) => { creator[k] = f.elements[k].value.trim(); });
    saveSettings({ creator, onboarded: true }); toast('Perfil guardado');
  };
  $('#grid').onchange = (e) => { saveSettings({ gridSize: +e.target.value }); toast('Se aplicará al abrir un plano'); };
  $('#exp').onclick = async () => download(`electrocad-respaldo-${new Date().toISOString().slice(0, 10)}.json`, JSON.stringify(await db.exportAll()), 'application/json');
  $('#imp').onchange = async (e) => {
    const f = e.target.files[0]; if (!f) return;
    try { await db.importAll(JSON.parse(await f.text())); applyTheme(); toast('Respaldo importado'); }
    catch (err) { toast(err.message || 'Archivo no válido'); }
  };
  $('#wipe').onclick = async () => {
    if (!(await confirmSheet('Borrar todo', 'Se eliminarán todos los planos, cuadros, presupuestos, proyectos e historial de este dispositivo.', 'Borrar todo'))) return;
    for (const st of STORES) await db.clear(st);
    toast('Datos borrados');
  };
  $('#install')?.addEventListener('click', promptInstall);
}
