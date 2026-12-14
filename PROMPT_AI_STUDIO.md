# Prompt para Google AI Studio — Rediseño de ElectroCAD (v2)

> Copia todo lo que está debajo de la línea y pégalo en AI Studio con el proyecto ElectroCAD abierto.

---

Eres un desarrollador Android senior experto en Kotlin, Jetpack Compose (Material 3), Room y en dibujo técnico de instalaciones eléctricas residenciales. Vas a reestructurar y mejorar la app **ElectroCAD** (paquete `com.example`). Todo el texto de la interfaz debe quedar en español. Al final la app debe compilar y funcionar completa.

## 0. Resumen de lo que hay que hacer

1. Pantalla de **bienvenida** y luego una pantalla de **inicio con tarjetas** (cuadros grandes). Cada tarjeta abre una sección independiente:
   - **Planos eléctricos**
   - **Calculadora eléctrica**
   - **Crear cuadro de carga**
   - **Crear presupuestos**
   - **Proyecto** (une plano → cuadro de carga → presupuesto y lo entrega todo junto)
2. **Quitar** el cuadro de carga y los costos/presupuesto de donde están ahora (hoy cuelgan de cada plano en `ProjectsListScreen.kt` mediante `onLoadScheduleClick` y `onBudgetClick`). Pasan a ser **secciones independientes**, cada una con su propia lista de documentos.
3. Al exportar a PDF (plano, cuadro de carga, presupuesto y proyecto completo), se debe poder **personalizar el estilo, la paleta de colores y el nombre del creador**.
4. Nuevo diseño visual moderno y **simbología eléctrica unifilar corregida** (interruptores con "S" y número).

## 1. Navegación nueva

- **Bienvenida (splash)**: logo de ElectroCAD animado, texto "Bienvenido a ElectroCAD", máximo 1.5 s, después pasa sola al inicio. Usa la API `SplashScreen` de AndroidX.
- **Primera vez (onboarding)**: solo la primera vez que se abre la app aparece un paso corto que pide el **perfil del creador**: nombre completo (obligatorio), título o cargo (Ing. electricista, técnico electricista…), empresa, teléfono, correo, número de registro o carnet y logo opcional. Se guarda en DataStore y se puede editar después en Ajustes. Es el valor por defecto de "creador" en todos los PDF.
- **Inicio**: saludo "Hola, {nombre}", cuadrícula de 2 columnas (1 en pantallas muy angostas, 3 en tablets) con las 5 tarjetas. Cada tarjeta tiene un ícono grande, un título, una descripción de una línea, un color de acento propio y el número de documentos guardados. Debajo, una sección "Recientes" con los últimos 5 documentos de cualquier sección. Un ícono de engranaje lleva a **Ajustes** (perfil del creador, tema claro/oscuro/sistema, norma de simbología, estilo PDF por defecto).
- Reescribe la navegación en `MainActivity.kt` con rutas: `splash`, `onboarding`, `home`, `plans`, `plans/editor/{id}`, `calculator`, `calculator/{tool}`, `loads`, `loads/{id}`, `budgets`, `budgets/{id}`, `projects`, `projects/{id}`, `settings`, `symbols`. Usa `hiltViewModel()` o `viewModel()` por pantalla; no crees los ViewModels en la Activity como ahora.

## 2. Sección "Planos eléctricos"

- Lista de planos (tarjetas con miniatura del plano, nombre, cliente, fecha, número de elementos), buscador y botón "Nuevo plano".
- Abre el editor CAD actual (`CadEditorScreen.kt`) **sin** los accesos a cuadro de carga ni presupuesto.
- Exportar plano a PDF/PNG/SVG con el diálogo de personalización (sección 7).

## 3. Sección "Calculadora eléctrica"

Pantalla con tarjetas por fórmula. En cada calculadora el usuario llena los datos que conoce y la app calcula los que faltan. Siempre muestra **la fórmula usada y el paso a paso** con los valores sustituidos, permite cambiar unidades (mA/A, W/kW, Ω/kΩ, V/kV) y tiene un botón para copiar el resultado. Guarda un historial de los últimos cálculos.

Calculadoras mínimas (fórmulas exactas):

| Calculadora | Fórmulas |
|---|---|
| Ley de Ohm | V = I·R; I = V/R; R = V/I (con 2 datos cualesquiera calcula el tercero) |
| Potencia (DC) | P = V·I = I²·R = V²/R (con 2 datos cualesquiera calcula los demás) |
| Potencia AC monofásica | P(W) = V·I·FP; S(VA) = V·I; Q(VAR) = √(S² − P²) |
| Potencia AC trifásica | P(W) = √3·V<sub>L</sub>·I·FP; S(VA) = √3·V<sub>L</sub>·I |
| HP ↔ Watts | 1 HP = 745.7 W; 1 CV = 735.5 W; kW = HP × 0.7457. Opción "motor": potencia eléctrica de entrada = HP·745.7/η |
| Corriente de motor | Monofásico: I = HP·745.7/(V·η·FP); trifásico: I = HP·745.7/(√3·V·η·FP) |
| Factor de potencia | FP = P/S = cos φ. Con P y S, con P y Q (FP = P/√(P²+Q²)), o con V, I y P. Muestra el ángulo φ y si es bueno (≥ 0.9) o malo |
| Corrección del FP | Q<sub>c</sub> = P·(tan φ₁ − tan φ₂) en kVAR; capacitancia C = Q<sub>c</sub>/(2π·f·V²); frecuencia 60 Hz por defecto, editable |
| kW ↔ kVA ↔ Amperios | kVA = kW/FP; I = kVA·1000/V (mono) o kVA·1000/(√3·V) (tri) |
| Caída de tensión | Monofásica: ΔV = 2·L·I·R/1000; trifásica: ΔV = √3·L·I·R/1000 (R en Ω/km según calibre, L en m). Muestra % y avisa si supera 3 % (circuito derivado) o 5 % (total) |
| Calibre de conductor | Por corriente, con tabla de ampacidad de cobre THHN a 75 °C (14 AWG 20 A con protección máx. 15 A, 12 AWG 25 A/20 A, 10 AWG 35 A/30 A, 8 AWG 50 A, 6 AWG 65 A, 4 AWG 85 A, 3 AWG 100 A, 2 AWG 115 A, 1 AWG 130 A, 1/0 150 A, 2/0 175 A, 3/0 200 A, 4/0 230 A). Aplica 125 % para carga continua |
| Capacidad del breaker | I<sub>breaker</sub> ≥ 1.25 × I<sub>carga continua</sub>, redondeada al tamaño comercial siguiente (15, 20, 30, 40, 50, 60, 70, 100 A…) |
| Consumo y costo de energía | kWh = W·horas/1000; costo = kWh × tarifa (por día, mes y año) |
| Resistencias | Serie: R<sub>T</sub> = R₁ + R₂ + …; paralelo: 1/R<sub>T</sub> = 1/R₁ + 1/R₂ + … (lista dinámica) |
| Iluminación (método de lúmenes) | N = (E·A)/(Φ·CU·FM): número de luminarias para un nivel de lux en un área |

Coloca todas las fórmulas en una clase pura de Kotlin (`ElectricalFormulas.kt`) sin dependencias de Android, para poder probarla con pruebas unitarias. Valida divisiones entre cero, valores negativos y FP fuera de 0–1, y muestra mensajes claros.

## 4. Sección "Crear cuadro de carga" (independiente)

- Lista propia de cuadros de carga con "Nuevo cuadro de carga". Cada cuadro tiene datos propios: nombre, cliente, dirección, fecha, sistema (monofásico 120/240 V o trifásico), tablero (espacios, marca, empotrado/superficial), % de reserva y factor de demanda.
- Reutiliza la lógica actual de `LoadScheduleViewModel.kt`/`LoadScheduleScreen.kt` (circuitos, polos, corriente por fase A/B, breaker, calibre, color de conductor, balance de fases, recomendación del tablero), pero el cuadro **ya no depende de un plano**.
- Exporta a PDF con el diálogo de personalización (sección 7).

## 5. Sección "Crear presupuestos" (independiente)

- Lista propia de presupuestos con "Nuevo presupuesto". Datos: nombre, cliente, dirección, fecha, validez de la oferta, moneda, impuestos, descuento y notas/condiciones.
- Reutiliza el catálogo de materiales y mano de obra actual (`BudgetEntities.kt`, `BudgetAndMaterialsViewModel.kt`): agregar materiales del catálogo o manuales, mano de obra, subtotales por categoría, impuestos, total.
- El presupuesto **ya no depende de un plano**.
- Exporta a PDF con el diálogo de personalización (sección 7).

## 6. Sección "Proyecto" (flujo completo de 3 pasos)

- Lista de proyectos y "Nuevo proyecto" (nombre, cliente, dirección, ciudad, departamento, país, fecha, escala).
- Dentro del proyecto se ve un **asistente de 3 pasos** con barra de progreso:
  1. **Plano eléctrico**: abre el editor CAD para este proyecto.
  2. **Cuadro de carga**: se habilita cuando el plano tiene al menos un elemento. Botón "Importar del plano": crea los circuitos a partir de los símbolos del plano (focos y tomacorrientes agrupados por número de circuito, con la potencia de cada símbolo), y el usuario puede editarlos.
  3. **Presupuesto**: se habilita cuando el cuadro de carga tiene al menos un circuito. Botón "Importar del plano y del cuadro de carga": cuenta focos, interruptores, tomacorrientes, cajas y metros de tubería y cable del plano, más breakers y tablero del cuadro de carga, con los precios del catálogo.
- Cada paso muestra su estado (pendiente / en progreso / completo) y se puede volver a cualquier paso ya completado.
- Botón final **"Entregar proyecto"**: genera **un solo PDF** con portada, índice, plano, cuadro de simbología, cuadro de carga y presupuesto, todo con el mismo estilo (sección 7). También permite compartir cada documento por separado.
- Un plano, cuadro o presupuesto creado dentro de un proyecto también aparece en su sección individual, marcado con el nombre del proyecto.

## 7. Personalización de los PDF

Antes de exportar cualquier PDF (plano, cuadro de carga, presupuesto o proyecto completo) se abre el diálogo **"Personalizar PDF"** con **vista previa en vivo** de la primera página:

- **Estilo / plantilla**: Clásico, Moderno, Minimalista y Técnico (estilo plano azul). Cada plantilla cambia la portada, los encabezados, las tablas y el cuadro de rótulo del plano.
- **Paleta de colores**: 6 paletas predefinidas (Azul eléctrico, Ámbar, Verde, Grafito, Rojo, Violeta) y opción personalizada con selector de color primario y secundario. Se aplica a encabezados, bordes de tablas, filas alternas y portada.
- **Datos del creador**: nombre del creador (prellenado con el perfil, editable), título, empresa, contacto, número de registro, logo y firma opcional (imagen).
- **Hoja**: Carta, Oficio, A4 o Doble carta; vertical u horizontal; márgenes.
- Pie de página con fecha, "Elaborado por {nombre}" y "Página X de Y".
- Casilla "Guardar como predeterminado". Cada documento recuerda la última configuración que usó.
- Toda la generación de PDF (`CadExporter.kt`, `BudgetExporter.kt` y el PDF del cuadro de carga) usa un único `PdfStyle` (plantilla + paleta + creador + hoja) y una única clase que dibuja encabezados, tablas y pies, para que todos los documentos se vean iguales.

## 8. Diseño visual moderno

El tema actual (`ui/theme/`) es un morado oscuro genérico sin tipografía propia, y el tema claro es una copia del oscuro (`LightColorScheme = DarkColorScheme`). Rediseña así:

- Paleta "Blueprint eléctrico": fondo #0B1220, superficies #111A2E/#16223A, bordes #24324F, acento cian #22D3EE. Colores por sección: Planos cian #22D3EE, Calculadora ámbar #F59E0B, Cuadro de carga verde #34D399, Presupuestos violeta #A78BFA, Proyecto rojo coral #F87171. Texto #E6EDF7 y secundario #8DA2C0.
- **Tema claro real** (fondo #F5F7FB, superficies blancas) y opción Claro/Oscuro/Sistema.
- Tipografía completa en `Type.kt`, con fuente monoespaciada solo para valores técnicos, cotas y resultados de la calculadora.
- Esquinas de 16 dp en tarjetas y 12 dp en botones, sombras suaves, espaciado de 8/12/16/24 dp, transiciones animadas entre pantallas y estados vacíos con ilustración y botón de acción.
- Editor CAD: barra superior compacta, barra de herramientas flotante con tooltips, paneles inferiores deslizables (bottom sheets) para símbolos y propiedades, cuadrícula sutil e indicador de zoom y escala.
- Divide `CadEditorScreen.kt` (más de 2500 líneas), `BudgetAndMaterialsScreen.kt` y `LoadScheduleScreen.kt` en componentes más pequeños en archivos separados.

## 9. Simbología eléctrica UNIFILAR (corregir y unificar)

Hoy el interruptor se dibuja como un círculo con un mástil y rayitas. Además, los símbolos se dibujan con dos códigos distintos (`CadSymbolDrawer.kt` para pantalla y `drawNativeSymbol` en `CadExporter.kt` para exportar) que no coinciden, y el SVG exporta solo las 2 primeras letras del tipo.

### 9.1 Arquitectura
- Una **única definición de cada símbolo** (`ElectricalSymbols.kt`) con primitivas (líneas, círculos, arcos, polígonos, texto) en coordenadas normalizadas. De ella se generan el lienzo Compose, el Canvas nativo (PNG/PDF) y el SVG.
- El texto de los símbolos siempre se lee derecho aunque el símbolo esté rotado.

### 9.2 Interruptores: notación con "S" y número

| Código | En el plano | Significado |
|---|---|---|
| `SWITCH_SIMPLE` | **S** | Interruptor sencillo |
| `SWITCH_DOUBLE` | **S2** | Interruptor doble (2 en una placa) |
| `SWITCH_TRIPLE` | **S3** | Interruptor triple (3 en una placa) |
| `SWITCH_3WAY` | **S3V** | Interruptor de 3 vías / escalera / conmutador |
| `SWITCH_4WAY` | **S4V** | Interruptor de 4 vías / cruzamiento |
| `SWITCH_DIMMER` (nuevo) | **SD** | Atenuador (dimmer) |
| `SWITCH_PILOT` (nuevo) | **SP** | Interruptor con luz piloto |
| `SWITCH_WP` (nuevo) | **S** + "WP" | Interruptor para intemperie |

- La S va en negrita y el número como subíndice (S₂, S₃).
- En Ajustes, opción **"Norma de simbología"**: (a) número = cantidad de interruptores (S, S2, S3; 3 y 4 vías como S3V/S4V), o (b) número = vías (S, S3, S4; doble y triple como 2S/3S). La leyenda del PDF sigue la norma elegida.
- Campo **"Controla"** con letras minúsculas (a, b, c…) junto a la S. Cada foco tiene la misma letra, para identificar qué interruptor enciende qué foco. La app sugiere la siguiente letra libre.
- Reemplaza `switchPositions` ("SIMPLE,THREE_WAY,EMPTY") por tipo + letras de control, **migrando** los datos existentes.

### 9.3 Iluminación
- `LAMP` foco / centro de luz: círculo con X inscrita, con su letra de control y potencia opcional ("60W").
- `LED_LAMP` luminaria LED empotrada: círculo con círculo interior relleno.
- `WALL_LAMP` (nuevo) arbotante: semicírculo pegado al muro.
- `FLUORESCENT` (nuevo) luminaria lineal: rectángulo alargado con línea central.
- `REFLECTOR`, `EMERGENCY_LAMP` (círculo con X y "E"), `CEILING_FAN`, `EXTRACTOR` ("EX") con dibujos claros.

### 9.4 Tomacorrientes
- `OUTLET_SIMPLE`: círculo con **una** línea que lo atraviesa. `OUTLET_DOUBLE` (dúplex): círculo con **dos líneas paralelas**.
- `OUTLET_GFCI` ("GFCI"), `OUTLET_240V` ("240V"), `OUTLET_EXTERIOR` ("WP"), `OUTLET_FLOOR` (dúplex dentro de un cuadrado), y especiales con sus siglas (C, L, AC, R, H).
- Cada símbolo tiene propiedades: número de circuito, potencia (W/VA) y altura de montaje. El cuadro de carga del proyecto las usa al importar del plano.

### 9.5 Tableros y canalización
- Tablero principal: rectángulo con mitad rellena en diagonal + "TP". Subtablero: rectángulo rayado + "ST". Medidor: círculo con "M". Acometida: flecha entrando a un círculo.
- Tubería por techo: línea continua. Por piso: línea discontinua. **Marcas de conductores** (rayitas oblicuas, una por conductor; neutro más larga y tierra diferente), calculadas desde `conduitCables`.
- **Retorno al tablero**: flecha con número de circuito ("C-3").
- Biblioteca de símbolos (`SymbolLibraryScreen.kt`) con vista previa grande, código, descripción y buscador.
- Cuadro de simbología automático en el PDF del plano, con solo los símbolos usados y su cantidad.

## 10. Datos y correcciones

1. `AppDatabase.kt` usa `fallbackToDestructiveMigration()`, que **borra todos los datos** al cambiar el esquema. Elimínalo. Sube la versión (hoy 6) y escribe **migraciones reales**:
   - `LoadSchedule` (hoy su clave primaria es `projectId`) y `LoadCircuit` pasan a tener su propio `id` y un `projectId` **opcional** (null = cuadro independiente).
   - `ProjectBudgetConfig`, `ProjectMaterial` y `ProjectLabor` pasan a colgar de una entidad `Budget` con su propio `id` y `projectId` opcional.
   - Los planos (`Project`/`CadElement`) pasan a una entidad `Plan` con `projectId` opcional, o se conservan y se agrega la entidad `ElectricalProject` que referencia plano, cuadro y presupuesto.
   - Los datos que ya existen se migran: cada proyecto actual queda como un "Proyecto" con su plano, su cuadro y su presupuesto.
2. Elimina el objeto global mutable `CadConfig` (`var`) y guarda esos ajustes en DataStore.
3. Área táctil mínima de 48 dp para seleccionar símbolos a cualquier zoom. Mover, rotar, escalar, voltear, duplicar, copiar/pegar, bloquear y deshacer/rehacer deben funcionar con los nuevos símbolos.
4. Rendimiento: no recrear `Path`/`Paint` en cada frame; el zoom y el desplazamiento deben ser fluidos con cientos de elementos.
5. Actualiza `ProjectSharingManager.kt` para compartir/importar planos, cuadros, presupuestos y proyectos completos.

## 11. Verificación obligatoria

- `./gradlew assembleDebug` compila sin errores.
- Pruebas unitarias de: todas las fórmulas de `ElectricalFormulas.kt` (con valores conocidos, por ejemplo 1 HP = 745.7 W; 120 V y 10 A con FP 0.9 dan 1080 W; P = 8 kW y S = 10 kVA dan FP = 0.8), notación de interruptores en ambas normas, cálculo de marcas de conductores, importación plano → cuadro de carga → presupuesto, y migración de la base de datos desde la versión 6 sin perder datos.
- Pruebas de captura (Roborazzi): bienvenida, inicio con las 5 tarjetas, calculadora de ley de Ohm, biblioteca de símbolos, diálogo "Personalizar PDF" y un plano de ejemplo con 3 focos (a, a, b), un S2 que controla a y b, dos S3V en escalera que controlan un foco c, 4 tomacorrientes dúplex, un GFCI, el tablero y los retornos con número de circuito.
- Al terminar, entrega un resumen de los archivos creados, modificados y eliminados, y de cada cambio.
