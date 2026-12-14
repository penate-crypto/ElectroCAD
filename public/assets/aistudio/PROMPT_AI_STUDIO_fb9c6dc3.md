# Prompt para Google AI Studio — Mejora de ElectroCAD

> Copia todo lo que está debajo de la línea y pégalo en AI Studio con el proyecto ElectroCAD abierto.

---

Eres un desarrollador Android senior experto en Kotlin, Jetpack Compose (Material 3) y en dibujo técnico de planos eléctricos residenciales. Vas a mejorar la app **ElectroCAD** (paquete `com.example`), un editor tipo CAD para planos eléctricos. Mantén toda la funcionalidad existente (proyectos, editor CAD, capas, cuadro de cargas, presupuesto y materiales, exportación PNG/PDF/SVG, compartir proyectos). No elimines pantallas ni funciones: mejóralas. Todo el texto de la interfaz debe quedar en español.

## 1. Nuevo diseño visual moderno

El tema actual (`ui/theme/Color.kt`, `Theme.kt`, `Type.kt`) es un morado oscuro genérico de Material, sin tipografía propia, y el tema claro es una copia del oscuro (`LightColorScheme = DarkColorScheme`). Rediseña así:

- **Paleta "Blueprint eléctrico"**: fondo azul noche (#0B1220), superficies #111A2E y #16223A, bordes #24324F, acento principal cian eléctrico (#22D3EE), acento secundario ámbar (#F59E0B) para iluminación, verde (#34D399) para tomacorrientes, violeta (#A78BFA) para interruptores, rojo (#F87171) para tableros/protecciones. Texto principal #E6EDF7 y secundario #8DA2C0.
- Crea un **tema claro real** (fondo #F5F7FB, superficies blancas, mismo acento) y respeta el modo del sistema, con opción manual Claro/Oscuro/Sistema en ajustes.
- Tipografía completa en `Type.kt` (títulos, cuerpo, etiquetas) con jerarquía clara; usa una fuente monoespaciada solo para cotas, coordenadas y etiquetas técnicas.
- Esquinas redondeadas de 16 dp en tarjetas y 12 dp en botones, elevaciones suaves, espaciado consistente de 8/12/16/24 dp.
- **Pantalla de proyectos** (`ProjectsListScreen.kt`): tarjetas con miniatura del plano, cliente, fecha y contador de elementos; encabezado grande, buscador, botón flotante extendido "Nuevo plano" y estado vacío con ilustración y llamada a la acción.
- **Editor CAD** (`CadEditorScreen.kt`): barra superior compacta (nombre del proyecto, deshacer/rehacer, exportar), barra de herramientas lateral flotante con íconos y tooltips, panel inferior deslizable (bottom sheet) para la paleta de símbolos y otro para las propiedades del elemento seleccionado. Cuadrícula sutil tipo papel milimetrado, indicador de zoom y de escala, minimapa opcional.
- Animaciones suaves (transiciones entre pantallas, aparición de paneles, resaltado del elemento seleccionado) sin afectar el rendimiento del lienzo.
- Íconos de Material Symbols coherentes en toda la app. Divide `CadEditorScreen.kt` (más de 2500 líneas) en componentes más pequeños en archivos separados (barra de herramientas, paleta, panel de propiedades, diálogos).

## 2. Simbología eléctrica UNIFILAR (corregir y unificar)

Los símbolos actuales están mal: el interruptor se dibuja como un círculo con un mástil y rayitas, la lámpara de emergencia como dos rectángulos, el detector de gas con un arco, y el SVG exportado solo escribe las 2 primeras letras del tipo. Además, los símbolos se dibujan con **dos códigos distintos** (`CadSymbolDrawer.kt` para pantalla y `drawNativeSymbol` en `CadExporter.kt` para exportar), así que no coinciden.

### 2.1 Arquitectura
- Crea **una única definición de cada símbolo** (por ejemplo `ElectricalSymbols.kt`) basada en primitivas geométricas (líneas, círculos, arcos, polígonos, texto) en coordenadas normalizadas. A partir de ella generan su salida: el lienzo de Compose, el Canvas nativo para PNG/PDF y el SVG. Así lo que se ve en pantalla es idéntico a lo exportado.
- El texto de los símbolos (S, S2, S3, letras de control, números de circuito) se dibuja con texto real, centrado, que **no gira de cabeza** cuando el símbolo se rota (siempre legible).
- Grosores de línea en proporción al tamaño del símbolo y escala del plano.

### 2.2 Interruptores (apagadores / switch) — notación con "S"
En planos unifilares el interruptor se representa con la letra **S** y un número o subíndice que indica su tipo:

| Código | Símbolo en plano | Significado |
|---|---|---|
| `SWITCH_SIMPLE` | **S** | Interruptor sencillo (1 polo, 1 vía) |
| `SWITCH_DOUBLE` | **S2** | Interruptor doble (2 interruptores en una placa) |
| `SWITCH_TRIPLE` | **S3** ⚠ ver nota | Interruptor triple (3 en una placa) |
| `SWITCH_3WAY` | **S3V** (o S₃ según norma elegida) | Interruptor de 3 vías / escalera / conmutador |
| `SWITCH_4WAY` | **S4V** (o S₄) | Interruptor de 4 vías / cruzamiento / intermedio |
| `SWITCH_DIMMER` (nuevo) | **SD** | Atenuador (dimmer) |
| `SWITCH_PILOT` (nuevo) | **SP** | Interruptor con luz piloto |
| `SWITCH_WP` (nuevo) | **S** + "WP" | Interruptor a prueba de intemperie |

- Dibujo: la letra **S** en negrita, con el número como subíndice a la derecha (S₂, S₃…), dentro de un pequeño círculo o sin círculo según una opción de ajustes "Estilo de interruptor".
- Como "S3" puede confundirse entre *triple* y *3 vías*, agrega en Ajustes una opción **"Norma de simbología"** con dos modos: (a) *Número = cantidad de interruptores* (S, S2, S3) y 3 vías/4 vías como S3V/S4V; (b) *Número = vías* (S, S3, S4) y dobles/triples como 2S/3S. La leyenda del plano debe reflejar el modo elegido.
- Cada interruptor tiene un campo **"Controla"** con una o varias letras minúsculas (a, b, c…) que se escriben junto a la S. Cada luminaria tiene el mismo campo; así se identifica qué interruptor enciende qué foco (convención estándar de planos unifilares). Sugiere automáticamente la siguiente letra libre.
- Reemplaza el sistema actual de `switchPositions` ("SIMPLE,THREE_WAY,EMPTY") por el tipo + letras de control, migrando los datos existentes (no borres los planos del usuario).

### 2.3 Iluminación (focos)
- `LAMP` — **Centro de luz / foco incandescente o LED de techo**: círculo con una X inscrita. Letra de control (a, b…) a un costado y potencia opcional (p. ej. "60W").
- `LED_LAMP` — Luminaria LED / empotrada (ojo de buey): círculo con un círculo interior relleno pequeño.
- `WALL_LAMP` (nuevo) — **Arbotante / aplique de pared**: semicírculo apoyado en el muro con línea de fijación.
- `FLUORESCENT` (nuevo) — Luminaria lineal/fluorescente: rectángulo alargado con línea central.
- `REFLECTOR` — Reflector: círculo con un triángulo/abanico que indica la dirección.
- `EMERGENCY_LAMP` — Luminaria de emergencia: círculo con X y la sigla "E" o sector relleno.
- `CEILING_FAN` — Ventilador de techo con luz: círculo con 3 o 4 aspas y centro de luz.
- `EXTRACTOR` — Extractor: círculo con aspas inclinadas y letra "EX".

### 2.4 Tomacorrientes
- `OUTLET_SIMPLE` — Tomacorriente sencillo: círculo con **una** línea que lo atraviesa.
- `OUTLET_DOUBLE` — Tomacorriente doble (dúplex): círculo con **dos líneas paralelas** que lo atraviesan.
- `OUTLET_GFCI` — Igual que el dúplex con texto "GFCI".
- `OUTLET_240V` — Tomacorriente 240 V / 220 V: círculo con tres líneas o triángulo y texto "240V".
- `OUTLET_EXTERIOR` — Dúplex con texto "WP" (intemperie).
- `OUTLET_FLOOR` — Tomacorriente de piso: dúplex dentro de un cuadrado.
- Especiales (cocina, lavandería, A/C, refrigeradora, horno): dúplex con un círculo relleno pequeño y sus siglas (C, L, AC, R, H) legibles.
- Todos los tomacorrientes muestran opcionalmente su altura de montaje (p. ej. "h=0.30") y número de circuito.

### 2.5 Tableros, canalización y otros
- `MAIN_PANEL` — Tablero principal: rectángulo con la mitad rellena en diagonal + etiqueta "TP" o el nombre.
- `SUB_PANEL` — Subtablero: rectángulo con rayado + "ST".
- `METER` — Medidor: círculo con "M" o "kWh".
- `SERVICE_ENTRANCE` — Acometida: flecha entrando a un círculo.
- Canalización por **techo/losa = línea continua**; por **piso = línea discontinua**. Cada tramo muestra **marcas de conductores** (rayitas oblicuas: una por conductor; la del neutro más larga y la de tierra con un punto o forma distinta), calculadas a partir de `conduitCables`.
- **Retorno al tablero (home run)**: flecha al final del tramo con el número de circuito (p. ej. "C-3").
- Subida/bajada de tubería, cajas (octagonal, cuadrada, rectangular) y detectores (humo "H", gas "G", movimiento "PIR", fotocelda, timbre) con dibujos claros y siglas legibles.

### 2.6 Leyenda y biblioteca
- `SymbolLibraryScreen.kt`: muestra una vista previa grande de cada símbolo con su nombre, código y descripción, organizada por categorías, con buscador. La categoría Interruptores debe mostrar claramente S, S2, S3V, S4V, etc.
- Genera automáticamente un **cuadro de simbología (leyenda)** en el PDF/PNG exportado con solo los símbolos usados en el plano y su cantidad.

## 3. Correcciones de funcionamiento a revisar

1. **Base de datos**: `AppDatabase.kt` usa `fallbackToDestructiveMigration()`, lo que borra todos los proyectos del usuario al cambiar el esquema. Sube la versión y escribe **migraciones reales** (`Migration`) para los nuevos campos; nunca pierdas datos.
2. **Exportación SVG**: hoy los símbolos se exportan como 2 letras; deben exportarse con su dibujo real a partir de la definición única.
3. **Consistencia pantalla/exportación**: colores, grosores y tamaños idénticos en lienzo, PNG, PDF y SVG.
4. **Selección y toque**: verifica que tocar un símbolo pequeño lo seleccione (área táctil mínima de 48 dp independientemente del zoom), que mover, rotar, escalar, voltear, duplicar, copiar/pegar, bloquear y deshacer/rehacer funcionen con los nuevos símbolos.
5. **Presupuesto y materiales**: el conteo de interruptores, focos y tomacorrientes debe usar los nuevos tipos (S, S2, S3V…) y seguir calculando cajas y cable correctamente.
6. **Cuadro de cargas**: permite asignar cada símbolo a un circuito y que la carga (W) de focos y tomacorrientes se sume al circuito correspondiente.
7. **Rendimiento**: evita recrear `Path`/`Paint` en cada frame; cachea lo que se pueda para que el zoom y el desplazamiento sean fluidos con cientos de elementos.
8. Elimina el estado global mutable `CadConfig` (objeto con `var`) y pásalo como estado de ajustes persistido (DataStore) para que no se pierda al cerrar la app.

## 4. Verificación obligatoria

- El proyecto debe compilar sin errores ni advertencias nuevas (`./gradlew assembleDebug`).
- Agrega pruebas unitarias para: definición de símbolos (cada tipo tiene dibujo y etiqueta), notación de interruptores en ambos modos de norma, cálculo de marcas de conductores y migraciones de la base de datos (de la versión 6 a la nueva sin perder datos).
- Actualiza las pruebas de captura (Roborazzi) con una pantalla de la biblioteca de símbolos y un plano de ejemplo con: 3 focos (a, a, b), un S2 que controla a y b, un par de S3V en escalera controlando un foco c, 4 tomacorrientes dúplex, un GFCI, el tablero y los retornos con número de circuito.
- Al terminar, entrega un resumen de los archivos modificados y de cada cambio.
