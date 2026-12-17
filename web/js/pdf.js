// Exportación a PDF mediante el diálogo de impresión del navegador ("Guardar como PDF").
import { getSettings, saveSettings } from './db.js';
import { esc, sheet, fmt, money, dateStr, toast } from './ui.js';
import { standaloneSvg, resolveVars } from './render.js';
import { getSymbol, symbolPreview } from './symbols.js';
import { scheduleTotals, budgetTotals } from './elec.js';

const COLORS = ['#2563EB', '#0F172A', '#059669', '#7C3AED', '#E11D48', '#EA580C', '#CA8A04'];
const STYLES = [['moderno', 'Moderno'], ['clasico', 'Clásico'], ['industrial', 'Industrial']];

/** Pide estilo, color y nombre del creador. Devuelve null si se cancela. */
export async function pdfOptions(title = 'Exportar PDF', sec = '') {
  const s = getSettings();
  const v = await sheet({
    title, sec, confirm: 'Generar PDF',
    html: `<div class="field"><span>Estilo</span><div class="seg" id="st">${STYLES.map(([k, n]) => `<button type="button" data-v="${k}" class="${s.pdf.style === k ? 'on' : ''}">${n}</button>`).join('')}</div>
      <input type="hidden" name="style" value="${esc(s.pdf.style)}"></div>
      <div class="field"><span>Color principal</span><div class="row wrap" id="cl">${COLORS.map((c) => `<button type="button" class="chip ${s.pdf.color === c ? 'on' : ''}" data-v="${c}" style="--sec:${c};--on-sec:#fff"><span style="width:14px;height:14px;border-radius:50%;background:${c};display:inline-block;border:2px solid #fff"></span></button>`).join('')}
        <input type="color" name="color" value="${esc(s.pdf.color)}" style="width:44px;height:32px;border:0;background:none" aria-label="Color personalizado"></div></div>
      <label class="field"><span>Nombre del creador</span><input class="input" name="creator" value="${esc(s.creator.name)}" placeholder="Tu nombre"></label>
      <label class="field"><span>Cargo / título</span><input class="input" name="ctitle" value="${esc(s.creator.title)}"></label>
      <label class="row small"><input type="checkbox" name="def" checked> Usar como predeterminado</label>
      <p class="small muted" style="margin:0">Se abrirá el diálogo de impresión: elige <b>Guardar como PDF</b>.</p>`,
    onMount(form) {
      form.querySelector('#st').addEventListener('click', (e) => {
        const b = e.target.closest('button'); if (!b) return;
        form.querySelectorAll('#st button').forEach((x) => x.classList.toggle('on', x === b));
        form.elements.style.value = b.dataset.v;
      });
      form.querySelector('#cl').addEventListener('click', (e) => {
        const b = e.target.closest('button'); if (!b) return;
        form.querySelectorAll('#cl button').forEach((x) => x.classList.toggle('on', x === b));
        form.elements.color.value = b.dataset.v;
      });
    }
  });
  if (!v) return null;
  if (v.def) saveSettings({ pdf: { style: v.style, color: v.color }, creator: { ...s.creator, name: v.creator, title: v.ctitle } });
  return { style: v.style, color: v.color, creator: v.creator, ctitle: v.ctitle, company: s.creator.company, phone: s.creator.phone, email: s.creator.email };
}

function css(o, landscape) {
  const c = o.color;
  const ind = o.style === 'industrial', cls = o.style === 'clasico';
  return `@page { size: ${landscape ? 'A4 landscape' : 'A4'}; margin: 12mm; }
  * { box-sizing: border-box; -webkit-print-color-adjust: exact; print-color-adjust: exact; }
  body { margin: 0; font-family: ${cls ? 'Georgia, "Times New Roman", serif' : 'Inter, Arial, sans-serif'}; color: #111827; font-size: 11pt; }
  .pg { page-break-after: always; break-after: page; min-height: ${landscape ? '180mm' : '265mm'}; display: flex; flex-direction: column; }
  .pg:last-child { page-break-after: auto; break-after: auto; }
  .hd { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 10px 14px; margin-bottom: 12px;
    ${ind ? `background:#141414;color:#fff;border-top:6px solid ${c};` : cls ? `border-bottom:2px solid #111;` : `background:${c};color:#fff;border-radius:10px;`} }
  .hd h1 { margin: 0; font-size: 17pt; ${ind ? 'text-transform:uppercase;letter-spacing:.04em;' : ''} }
  .hd .k { font-size: 9pt; opacity: .85; text-transform: uppercase; letter-spacing: .08em; }
  .stripes { height: 8px; background: repeating-linear-gradient(-45deg, ${c} 0 10px, #141414 10px 20px); margin: -12px 0 12px; ${ind ? '' : 'display:none;'} }
  h2 { font-size: 12pt; margin: 14px 0 6px; color: ${cls ? '#111' : c}; ${ind ? 'text-transform:uppercase;' : ''} }
  table { width: 100%; border-collapse: collapse; font-size: 9.5pt; }
  th { text-align: left; padding: 6px 7px; ${cls ? 'border-bottom:1.5px solid #111;' : `background:${c}1A;color:${ind ? '#111' : c};`} font-size: 8.5pt; text-transform: uppercase; letter-spacing: .04em; }
  td { padding: 5px 7px; border-bottom: 1px solid #E5E7EB; }
  td.n, th.n { text-align: right; font-family: "JetBrains Mono", Consolas, monospace; }
  tr.t td { font-weight: 700; background: ${c}14; }
  .plan { flex: 1; border: 1px solid #D1D5DB; ${cls ? '' : 'border-radius:8px;'} display: flex; align-items: center; justify-content: center; padding: 6px; min-height: 0; }
  .plan svg { width: 100%; height: ${landscape ? '120mm' : '150mm'}; }
  .tb { display: grid; grid-template-columns: repeat(4, 1fr); border: 1px solid #111; margin-top: 8px; font-size: 8.5pt; }
  .tb div { padding: 4px 6px; border-right: 1px solid #111; border-bottom: 1px solid #111; }
  .tb b { display: block; font-size: 7pt; text-transform: uppercase; color: #6B7280; letter-spacing: .05em; }
  .lg { display: flex; flex-wrap: wrap; gap: 4px 14px; font-size: 8.5pt; margin-top: 6px; }
  .lg span { display: inline-flex; align-items: center; gap: 4px; }
  .kpis { display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; margin: 6px 0 10px; }
  .kpi { border: 1px solid #E5E7EB; border-radius: ${cls ? 0 : 8}px; padding: 8px; border-top: 3px solid ${c}; }
  .kpi b { font-family: "JetBrains Mono", Consolas, monospace; font-size: 13pt; display: block; }
  .kpi span { font-size: 7.5pt; text-transform: uppercase; color: #6B7280; letter-spacing: .05em; }
  .ft { margin-top: auto; padding-top: 10px; display: flex; justify-content: space-between; font-size: 8pt; color: #6B7280; border-top: 1px solid #E5E7EB; }
  .sig { margin-top: 26px; width: 60mm; border-top: 1px solid #111; text-align: center; font-size: 9pt; padding-top: 4px; }`;
}

function header(o, kind, title) {
  return `<div class="hd"><div><div class="k">${esc(kind)}</div><h1>${esc(title)}</h1></div>
    <div style="text-align:right;font-size:9pt">${o.company ? `<b>${esc(o.company)}</b><br>` : ''}${esc(o.creator || '')}${o.ctitle ? `<br>${esc(o.ctitle)}` : ''}</div></div><div class="stripes"></div>`;
}
function footer(o) {
  return `<div class="ft"><span>Elaborado por: <b>${esc(o.creator || '—')}</b>${o.phone ? ` · ${esc(o.phone)}` : ''}${o.email ? ` · ${esc(o.email)}` : ''}</span><span>ElectroCAD · ${dateStr()}</span></div>`;
}

export function planPage(plan, o) {
  const used = [...new Set(plan.elements.filter((e) => e.type === 'symbol').map((e) => e.sym))];
  const svg = resolveVars(standaloneSvg(plan.elements, { pad: 30 }));
  return `<section class="pg">${header(o, 'Plano eléctrico unifilar', plan.name)}
    <div class="plan">${plan.elements.length ? svg : '<p style="color:#6B7280">Plano vacío</p>'}</div>
    ${used.length ? `<div class="lg"><b style="width:100%;font-size:8pt;text-transform:uppercase;color:#6B7280">Simbología</b>${used.map((t) => `<span>${resolveVars(symbolPreview(t, 22))}${esc(getSymbol(t).name)}</span>`).join('')}
      <span><svg width="26" height="10"><path d="M1 5H25" stroke="#6D28D9" stroke-width="2"/></svg>Tubería por techo</span>
      <span><svg width="26" height="10"><path d="M1 5H25" stroke="#6D28D9" stroke-width="2" stroke-dasharray="6 4"/></svg>Tubería por piso</span></div>` : ''}
    <div class="tb"><div><b>Proyecto</b>${esc(plan.name)}</div><div><b>Cliente</b>${esc(plan.client || '—')}</div><div><b>Dirección</b>${esc(plan.address || '—')}</div><div><b>Escala</b>${esc(plan.scale || '1:50')}</div>
      <div><b>Elaboró</b>${esc(o.creator || '—')}</div><div><b>Fecha</b>${dateStr(plan.updatedAt)}</div><div><b>Elementos</b>${plan.elements.length}</div><div><b>Hoja</b>E-1</div></div>
    ${footer(o)}</section>`;
}

export function loadPage(s, o) {
  const t = scheduleTotals(s);
  return `<section class="pg">${header(o, 'Cuadro de carga', s.name)}
    <div style="font-size:9.5pt">Cliente: <b>${esc(s.client || '—')}</b> · Dirección: ${esc(s.address || '—')} · Sistema: <b>${esc(s.system)}</b></div>
    <div class="kpis"><div class="kpi"><b>${fmt(t.installed)}</b><span>VA instalados</span></div><div class="kpi"><b>${fmt(t.demand)}</b><span>VA demanda</span></div>
      <div class="kpi"><b>${fmt(t.current, 1)} A</b><span>Corriente total</span></div><div class="kpi"><b>${fmt(t.unbalance, 1)} %</b><span>Desbalance</span></div></div>
    <table><thead><tr><th>Cto.</th><th>Descripción</th><th class="n">VA</th><th class="n">V</th><th class="n">Polos</th><th class="n">I (A)</th><th class="n">Fase A</th><th class="n">Fase B</th><th class="n">Breaker</th><th class="n">AWG</th></tr></thead><tbody>
    ${s.circuits.map((c) => { const i = c.va / c.volts; const a = c.phase === 'A' ? c.va : c.phase === 'AB' ? c.va / 2 : 0; const b = c.phase === 'B' ? c.va : c.phase === 'AB' ? c.va / 2 : 0;
      return `<tr><td>${esc(c.num)}</td><td>${esc(c.desc)}</td><td class="n">${fmt(c.va)}</td><td class="n">${c.volts}</td><td class="n">${c.poles}</td><td class="n">${fmt(i, 1)}</td><td class="n">${a ? fmt(a) : ''}</td><td class="n">${b ? fmt(b) : ''}</td><td class="n">${c.breaker} A</td><td class="n">${esc(c.awg)}</td></tr>`; }).join('')}
    <tr class="t"><td colspan="2">Total instalado</td><td class="n">${fmt(t.installed)}</td><td></td><td class="n">${t.spaces}</td><td></td><td class="n">${fmt(t.a)}</td><td class="n">${fmt(t.b)}</td><td></td><td></td></tr></tbody></table>
    <h2>Resumen</h2>
    <table><tbody>
      <tr><td>Reserva (${s.reserve} %)</td><td class="n">${fmt(t.reserve)} VA</td><td>Factor de demanda</td><td class="n">${s.demand} %</td></tr>
      <tr><td>Carga de diseño</td><td class="n">${fmt(t.demand)} VA</td><td>Corriente fase A / B</td><td class="n">${fmt(t.ampsA, 1)} / ${fmt(t.ampsB, 1)} A</td></tr>
      <tr><td>Breaker principal</td><td class="n">${t.mainBreaker} A</td><td>Acometida (Cu THHN)</td><td class="n">${t.feeder} AWG</td></tr>
      <tr><td>Conductor de tierra</td><td class="n">${t.ground} AWG</td><td>Tablero sugerido</td><td class="n">${t.panel} espacios</td></tr>
    </tbody></table>
    <div class="sig">${esc(o.creator || 'Firma')}</div>${footer(o)}</section>`;
}

export function budgetPage(b, o) {
  const t = budgetTotals(b);
  const rows = (kind) => b.items.filter((i) => i.kind === kind).map((i) => `<tr><td>${esc(i.desc)}</td><td>${esc(i.unit)}</td><td class="n">${fmt(i.qty, 2)}</td><td class="n">${money(i.price)}</td><td class="n">${money(i.qty * i.price)}</td></tr>`).join('');
  return `<section class="pg">${header(o, 'Presupuesto', b.name)}
    <div style="font-size:9.5pt">Cliente: <b>${esc(b.client || '—')}</b> · Dirección: ${esc(b.address || '—')} · Fecha: ${dateStr(b.updatedAt)}</div>
    <h2>Materiales</h2><table><thead><tr><th>Descripción</th><th>Unidad</th><th class="n">Cant.</th><th class="n">P. unitario</th><th class="n">Subtotal</th></tr></thead><tbody>${rows('mat') || '<tr><td colspan="5">—</td></tr>'}
      <tr class="t"><td colspan="4">Subtotal materiales</td><td class="n">${money(t.mat)}</td></tr></tbody></table>
    <h2>Mano de obra</h2><table><thead><tr><th>Actividad</th><th>Unidad</th><th class="n">Cant.</th><th class="n">Tarifa</th><th class="n">Subtotal</th></tr></thead><tbody>${rows('lab') || '<tr><td colspan="5">—</td></tr>'}
      <tr class="t"><td colspan="4">Subtotal mano de obra</td><td class="n">${money(t.lab)}</td></tr></tbody></table>
    <h2>Total</h2><table style="width:60%;margin-left:auto"><tbody>
      <tr><td>Subtotal</td><td class="n">${money(t.sub)}</td></tr><tr><td>Imprevistos (${b.contingency} %)</td><td class="n">${money(t.cont)}</td></tr>
      <tr><td>Utilidad (${b.profit} %)</td><td class="n">${money(t.profit)}</td></tr><tr><td>Impuesto / IVA (${b.tax} %)</td><td class="n">${money(t.tax)}</td></tr>
      <tr class="t"><td>TOTAL</td><td class="n">${money(t.total)}</td></tr></tbody></table>
    ${b.notes ? `<h2>Observaciones</h2><p style="font-size:9.5pt;white-space:pre-wrap">${esc(b.notes)}</p>` : ''}
    <div class="sig">${esc(o.creator || 'Firma')}</div>${footer(o)}</section>`;
}

/** Abre el diálogo de impresión con las páginas dadas. */
export function printPages(title, pages, o, landscape = false) {
  const html = `<!DOCTYPE html><html lang="es"><head><meta charset="utf-8"><title>${esc(title)}</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Inter:wght@400;600;700&family=JetBrains+Mono:wght@400;600&display=swap">
    <style>${css(o, landscape)}</style></head><body>${pages.join('')}</body></html>`;
  const old = document.getElementById('print-frame');
  old?.remove();
  const frame = document.createElement('iframe');
  frame.id = 'print-frame';
  frame.setAttribute('aria-hidden', 'true');
  frame.style.cssText = 'position:fixed;right:0;bottom:0;width:0;height:0;border:0;visibility:hidden';
  document.body.appendChild(frame);
  const doc = frame.contentDocument;
  doc.open(); doc.write(html); doc.close();
  const go = () => {
    try { frame.contentWindow.focus(); frame.contentWindow.print(); }
    catch (e) {
      // Respaldo: abrir en pestaña nueva
      const w = window.open('', '_blank');
      if (w) { w.document.write(html); w.document.close(); setTimeout(() => w.print(), 500); } else toast('Permite ventanas emergentes para generar el PDF');
    }
  };
  if (doc.fonts?.ready) doc.fonts.ready.then(() => setTimeout(go, 150)); else setTimeout(go, 600);
}
