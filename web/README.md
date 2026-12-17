# ElectroCAD Web (PWA)

Versión web instalable de ElectroCAD. Funciona en celular, tableta y computadora (Chrome, Edge, Safari, Firefox), **sin internet** después de la primera visita.

## Módulos
- **Planos eléctricos** — editor unifilar: muros, puertas, ventanas, cotas, textos, tuberías (techo/piso, retorno al tablero, número de conductores) y simbología: focos, apagadores S, S₂, S₃, S₃V, S₄V con letra de control, tomacorrientes, tablero TP, etc. Zoom con dos dedos o rueda, imán a la cuadrícula, deshacer/rehacer, exportar PDF, PNG, SVG y JSON.
- **Calculadora eléctrica** — ley de Ohm, potencia, HP↔W, factor de potencia y su corrección, corriente, kVA, caída de tensión, calibre de cable, breaker, motores, consumo y resistencias en serie/paralelo.
- **Cuadros de carga** — circuitos, balance de fases, breaker principal, acometida y vista de tablero. Se pueden generar desde un plano.
- **Presupuestos** — materiales, mano de obra, imprevistos, utilidad e IVA. Se pueden generar desde un plano.
- **Proyectos** — plano → cuadro de carga → presupuesto, y "Entregar todo junto" en un solo PDF.

Los PDF permiten elegir estilo (moderno, clásico, industrial), color y nombre del creador. Tema claro "Profesional" y oscuro "Industrial Voltaje".

## Probar en tu computadora
```bash
cd web
python3 -m http.server 8080
```
Abre http://localhost:8080. (El service worker necesita `http://localhost` o `https://`; abrir `index.html` con doble clic no sirve.)

## Publicar
Cualquier hosting estático con HTTPS sirve: GitHub Pages, Netlify, Vercel, Cloudflare Pages. Sube el contenido de la carpeta `web/`.

Con GitHub Pages: en el repositorio, **Settings → Pages → Source: GitHub Actions**. El flujo `.github/workflows/pages.yml` publica `web/` cada vez que cambia en `main`.

Al publicar cambios, sube `VERSION` en `sw.js` para que los usuarios reciban la actualización.

## Instalar como app
- **Android (Chrome):** menú ⋮ → *Instalar app*, o el botón *Instalar* en la pantalla de inicio.
- **iPhone/iPad (Safari):** Compartir → *Agregar a pantalla de inicio*.
- **PC/Mac (Chrome/Edge):** ícono de instalar en la barra de direcciones.

## Datos
Todo se guarda en el navegador del dispositivo (IndexedDB). No se sincroniza entre equipos: usa **Ajustes → Respaldo** para exportar e importar.
