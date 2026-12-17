// Registro del service worker e instalación de la PWA
import { toast, sheet } from './ui.js';

let deferred = null;
window.addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault();
  deferred = e;
  document.getElementById('install')?.classList.remove('hidden');
});
window.addEventListener('appinstalled', () => { deferred = null; toast('ElectroCAD quedó instalada'); });

const isIOS = () => /iphone|ipad|ipod/i.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
const standalone = () => matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;

export const canInstall = () => !standalone() && (!!deferred || isIOS());

export async function promptInstall() {
  if (deferred) {
    deferred.prompt();
    await deferred.userChoice;
    deferred = null;
    return;
  }
  if (isIOS()) {
    sheet({
      title: 'Instalar en iPhone / iPad', confirm: 'Entendido', cancel: '',
      html: `<ol style="margin:0;padding-left:20px;line-height:1.8"><li>Abre esta página en <b>Safari</b>.</li><li>Toca el botón <b>Compartir</b> (cuadro con flecha).</li><li>Elige <b>Agregar a pantalla de inicio</b>.</li></ol>`
    });
  }
}

export function registerSW() {
  if (!('serviceWorker' in navigator) || location.protocol === 'file:') return;
  navigator.serviceWorker.register('sw.js').then((reg) => {
    reg.addEventListener('updatefound', () => {
      const w = reg.installing;
      w?.addEventListener('statechange', () => {
        if (w.state === 'installed' && navigator.serviceWorker.controller) toast('Nueva versión disponible: recarga para actualizar', 5000);
      });
    });
  }).catch(() => {});
}
