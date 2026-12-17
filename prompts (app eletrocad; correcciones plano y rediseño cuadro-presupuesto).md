# prompts (app eletrocad; correcciones plano y rediseño cuadro-presupuesto)

> Pega este prompt completo en Google AI Studio con el proyecto ElectroCAD abierto.
> Tiene 3 partes: **A) arreglar el editor de planos**, **B) rediseñar Cuadro de carga y Presupuesto**, **C) pruebas y verificación**.
> No cambies nada fuera de lo que se pide. Mantén Kotlin + Jetpack Compose + Material 3 + Room y el sistema de diseño actual (`ElectroTheme`, "Claro Profesional" / "Industrial Voltaje").

---

## Contexto (diagnóstico ya hecho)

Compilé el código actual (`origin/main`, commit `3bcb571`). La compilación funciona y las 34 pruebas unitarias existentes pasan. Luego escribí una prueba Robolectric que arma un plano de principio a fin: crear plano → abrir editor → colocar símbolos → dibujar muro y tubo → seleccionar → mover → deshacer. Resultados medidos:

| Acción | Resultado esperado | Resultado real |
|---|---|---|
| Colocar foco/apagador/tomacorriente con un toque | Se crea | ✅ Se crea |
| Dibujar muro y tubería arrastrando | Se crea | ✅ Se crea |
| `moveSelectedElements(5f,0f)` llamado 10 veces | x + 50 | ❌ x + 5 (se pierden 9 de 10 movimientos) |
| Arrastrar el dedo 100 px en **modo mover** | el elemento sigue al dedo | ❌ se movió **3.4 px** |
| Deshacer (`undo`) | mismos elementos, mismos IDs | ❌ **todos los IDs cambian** (1,2,3 → 4,5,6); la selección y las propiedades quedan apuntando a elementos que ya no existen |
| Un toque en el lienzo | respuesta inmediata | ⚠️ cada toque espera ~300 ms (por el detector de doble toque) y además **cancela el modo mover** |

Por eso "armar el plano" falla: los elementos casi no se pueden mover, y después de deshacer la selección se rompe. Además, en la barra solo hay Seleccionar, Muro, Tubo y Texto: **no se pueden dibujar puertas ni ventanas** aunque el ViewModel y el dibujante ya las soportan.

---

## PARTE A — Arreglar el editor de planos (`ui/cad/`)

### A1. Mover elementos sin perder movimiento (error principal)
Archivo: `CadEditorViewModel.kt`, funciones `startMovingSession`, `moveSelectedElements`, `snapSelectedElements`, `saveMovingSession`, `cancelMovingSession`.

Problema: cada evento de arrastre lanza una corrutina que lee `_elements.value` (todavía sin actualizar desde Room) y escribe `x1 + dx`. Las escrituras se pisan entre sí y casi todo el desplazamiento se pierde. `snapSelectedElements()` también ajusta a la cuadrícula usando valores viejos.

Solución:
1. Añade un estado en memoria para la sesión de movimiento:
   `private val _dragOffset = MutableStateFlow(Offset.Zero)` y `val dragOffset: StateFlow<Offset>`.
   Guarda también `movingOriginals: List<CadElement>`, una copia de los seleccionados al iniciar.
2. En `moveSelectedElements(dx, dy)` **no escribas en la base de datos**: solo `_dragOffset.value += Offset(dx, dy)`.
3. Expón `val elementsForDisplay: StateFlow<List<CadElement>>` = `combine(_elements, _selectedIds, _dragOffset, isMovingMode)`. Mientras se mueve, devuelve los seleccionados desplazados por `dragOffset` (x1/y1 y, para WALL, DOOR, WINDOW, CONDUIT, DIMENSION y STAIRS, también x2/y2). Si el elemento tiene `pointsJson`, desplaza todos sus puntos. `CadEditorScreen` debe dibujar `elementsForDisplay`, no `elements`.
4. En `saveMovingSession()` (botón ✓ o al soltar el dedo, ver A2): calcula una sola vez la posición final, desde `movingOriginals` + `dragOffset`, con ajuste a la cuadrícula si `snapToGrid` está activo. Escríbela en **una sola transacción**: añade a `CadElementDao` un `@Update suspend fun updateElements(list: List<CadElement>)` y llámalo desde el repositorio. Luego `_dragOffset.value = Offset.Zero` e `isMovingMode = false`.
5. `cancelMovingSession()`: `_dragOffset.value = Offset.Zero` y salir del modo mover, sin escribir en la BD. Quita el `saveHistoryState()` que se hace al iniciar; el historial se guarda solo en `saveMovingSession()` si el desplazamiento es distinto de cero.
6. Elimina `snapSelectedElements()` del `onDragEnd`. El ajuste a la cuadrícula ahora ocurre dentro de `saveMovingSession()`.
7. Los botones del D-pad (`onMoveStep(±10f)`) siguen llamando a `moveSelectedElements`, que ahora solo suma al offset.

### A2. Gestos del lienzo
Archivo: `CadEditorScreen.kt`, el `gestureModifier`.

1. **Arrastrar sobre un elemento seleccionado lo mueve directamente**, sin tener que entrar antes al "modo mover":
   - en herramienta SELECT, si `onDragStart` cae a menos de `minTouchRadiusPx` del elemento seleccionado (usa `viewModel.findElementAt`), inicia la sesión de movimiento, acumula en `onDrag` y guarda en `onDragEnd`;
   - si el arrastre empieza en vacío, hace paneo;
   - el pellizco (dos dedos) siempre hace zoom.
   Implementa todo con un único `awaitEachGesture` o, si lo prefieres, un `detectDragGestures` + `detectTransformGestures` bien coordinados. No dejes dos detectores compitiendo por el mismo arrastre.
2. Quita `zoom`, `panX` y `panY` de las claves del `pointerInput` del toque. Lee `viewModel.zoom.value`, `panX.value` y `panY.value` dentro del callback, como ya se hace en el arrastre. Si no, el detector se reinicia cada vez que haces zoom o paneo y se pierden toques.
3. Registra `onDoubleTap` **solo** cuando `activeTool == "SELECT"` (pasa `null` en las demás herramientas). Así colocar símbolos responde al instante, sin la espera de 300 ms.
4. En `handleCanvasTap`, si `isMovingMode` es verdadero, **guarda** el movimiento (`saveMovingSession()`) y no hagas nada más con ese toque. Así un toque no deshace ni interrumpe el movimiento por accidente.
5. Con herramientas de segmento (WALL, CONDUIT, DOOR, WINDOW, DIMENSION, STAIRS), dos dedos deben seguir haciendo zoom y paneo. Hoy solo existe `detectDragGestures` y no se puede navegar el plano mientras se dibuja.
6. El D-pad de "MODO MOVER" (abajo a la derecha) tapa parte del lienzo en pantallas chicas. Hazlo compacto: una fila horizontal ← ↑ ↓ → ✓ ✕ de 40 dp de alto, anclada abajo al centro, con `padding(bottom = 10.dp)`.

### A3. Deshacer/Rehacer sin cambiar los IDs
Archivo: `CadEditorViewModel.kt`, funciones `replaceElementsInDb`, `undo` y `redo`.

Problema: borra todos los elementos y los reinserta con `id = 0`, así que todos los IDs cambian.

Solución: en `replaceElementsInDb(target)`, dentro de una transacción (`@Transaction` en el DAO):
- borra solo los IDs que están en la BD pero no en `target`;
- haz upsert de `target` **conservando sus IDs** (`insertElements` ya usa `OnConflictStrategy.REPLACE`, así que basta con no poner `id = 0`).

Después conserva en `_selectedIds` los IDs que sigan existiendo. Guarda en el historial como máximo 50 estados.

No guardes historial si la acción no hizo nada:
- en `handleToolDrawingAction`, llama a `saveHistoryState()` solo cuando la herramienta realmente inserte algo (SYMBOL, ROOM_LABEL, TEXT, COLUMN); hoy se guarda aunque el toque no haga nada;
- en `addLineSegment`, solo si el segmento mide más de 8 px.

### A4. Herramientas que faltan en la barra
Archivo: `CadToolbars.kt`, la lista de `CadToolItem` (hoy solo SELECT, WALL, CONDUIT y ROOM_LABEL). Añade:
- `DOOR` "Puerta" (icono `Icons.Rounded.DoorFront`);
- `WINDOW` "Ventana" (icono `Icons.Rounded.Window`);
- `DIMENSION` "Cota" (icono `Icons.Rounded.Straighten`);
- `COLUMN` "Columna" (icono `Icons.Rounded.CropSquare`);
- `TEXT` "Nota" (icono `Icons.Rounded.StickyNote2`).

Si no caben en el riel vertical, agrupa Muro / Puerta / Ventana / Columna en un botón "Arquitectura" que abra un menú desplegable, y deja Tubo, Texto y Símbolos visibles.

### A5. Selección: los símbolos tienen prioridad
En `findElementAt`, si hay un símbolo (SYMBOL, ROOM_LABEL o TEXT) dentro del radio de toque, elígelo antes que un muro o tubo que pase por el mismo punto. Por ejemplo, un foco colocado encima de un muro debe poder seleccionarse.

### A6. No reiniciar el editor al girar la pantalla
En `MainActivity.kt`, la ruta `plans/editor/{id}` ejecuta `LaunchedEffect(planId) { editorVm.loadProject(planId) }`. Esto se vuelve a ejecutar al recrear la composición, por ejemplo al girar la pantalla, y borra zoom, herramienta y deshacer.

En `loadProject`, añade al inicio: `if (_currentProject.value?.id == projectId && projectJob?.isActive == true) return`.

### A7. Capas persistentes
`createLayer`, `deleteLayer`, `toggleLayerVisibility` y `toggleLayerLock` solo viven en memoria y se pierden al salir. Guarda el mapa de capas en `Project.pdfStyleJson` o, mejor, en un campo nuevo `layersJson` (requiere `MIGRATION_8_9`, ver A8). Respeta `activeLayer`: hoy se ignora al crear elementos; el elemento debe ir a la capa activa si el usuario eligió una distinta de la predeterminada.

### A8. Base de datos (prevención de cierres)
En `AppDatabase` (versión 8, solo `MIGRATION_6_7` y `MIGRATION_7_8`):
- Añade `.fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)`.
- Si añades `layersJson`, sube a versión 9 con `MIGRATION_8_9`: `ALTER TABLE projects ADD COLUMN layersJson TEXT NOT NULL DEFAULT ''`.
- Activa `exportSchema = true` con `room { schemaDirectory("$projectDir/schemas") }` y añade una prueba `MigrationTestHelper` de 6→último y de 7→último.

---

## PARTE B — Rediseño de Cuadro de carga y Presupuesto

Estas pantallas todavía usan el estilo viejo:
- `Scaffold` + `TabRow`;
- `Card` genéricas;
- `AlertDialog` con `OutlinedTextField`;
- iconos `Icons.Default`.

Deben verse como Inicio, Planos y Calculadora, que ya usan `ElectroCard`, `ElectroTitle`, `ElectroSectionIconBox` y `ElectroTheme`.

**Regla general:** no uses colores fijos (`Color(0x…)`). Todo sale de `ElectroTheme.colors`, `ElectroTheme.style` y `MaterialTheme.colorScheme`.

### B0. Componentes compartidos nuevos (`ui/theme/ElectroComponents.kt`)
Créalos una vez y úsalos en las dos secciones:

1. `ElectroModuleTopBar(title, subtitle, sectionColor, onBack, actions)`:
   - fondo `background`;
   - título con `ElectroTitle` (MAYÚSCULAS en Industrial);
   - subtítulo en `bodySmall` `onSurfaceVariant`;
   - una línea inferior de 3 dp del color de sección **solo en el tema oscuro**.
2. `ElectroSegmentedTabs(items: List<Pair<String, ImageVector>>, selected, sectionColor, onSelect)`. Reemplaza a `TabRow`. Es una "píldora" segmentada:
   - fondo `surfaceVariant`, borde `outline`, radio `chipRadius`;
   - la pestaña activa se rellena con el color de sección y el texto/icono usa `onPrimary` (claro) o `#141414` (oscuro);
   - las inactivas usan texto `onSurfaceVariant`;
   - alto 44 dp; desplazable horizontalmente si no cabe.
3. `ElectroMetricTile(label, value, unit, sectionColor, emphasis = false)`:
   - valor en **JetBrains Mono** 22 sp semibold;
   - etiqueta en `labelSmall` MAYÚSCULAS `onSurfaceVariant`;
   - fondo `surfaceVariant`, radio `iconBoxRadius`;
   - si `emphasis`, borde de 1.5 dp del color de sección.
4. `ElectroDataTable(columns, rows, sectionColor)`:
   - encabezado con fondo `sectionColor` al 10 % (claro) o `surfaceVariant` con texto del color de sección (oscuro);
   - filas alternas `surface` / `surfaceVariant`;
   - números alineados a la derecha en JetBrains Mono;
   - desplazamiento horizontal con primera columna fija.
5. `ElectroFormSheet(title, sectionColor, onDismiss, onConfirm, confirmLabel, content)`. Es un `ModalBottomSheet` que **reemplaza a todos los AlertDialog de formularios**:
   - campos `OutlinedTextField` con radio `fieldRadius` y foco en el color de sección;
   - botón principal de ancho completo, alto 52 dp, radio `buttonRadius`;
   - botón "Cancelar" de texto.
6. `ElectroStatusChip(text, kind: OK/WARN/ERROR)`: usa `success`, `warning` y `error` al 12 % de fondo, con texto del mismo color.
7. `ElectroEmptyState(icon, title, message, actionLabel, onAction, sectionColor)`.

### B1. Cuadro de carga — color de sección `ElectroTheme.colors.sections.loads`
Verde `#059669` en claro y `#4ADE80` en oscuro.

**Lista (`LoadSchedulesListScreen.kt`):**
- Igual que `PlansListScreen`:
  - `ElectroModuleTopBar("Cuadros de carga", "N cuadros guardados")`;
  - buscador con radio `fieldRadius`;
  - FAB extendido "Nuevo cuadro" con color de sección.
- Cada cuadro es una `ElectroCard(topAccentColor = loads)` con:
  - `ElectroSectionIconBox(Icons.Rounded.ElectricMeter)`;
  - nombre y cliente;
  - fila de 3 mini-métricas en JetBrains Mono: circuitos · VA demanda · A totales;
  - chip del sistema (120/240 V 1F-3H, etc.);
  - chip "Vinculado a: <proyecto>" si `projectId` existe;
  - menú ⋮: Duplicar, Exportar PDF, Eliminar (con hoja de confirmación).
- Estado vacío con `ElectroEmptyState`.

**Detalle (`LoadScheduleScreen.kt`), 3 pestañas con `ElectroSegmentedTabs`:** "Circuitos" (`Icons.Rounded.List`), "Tablero" (`Icons.Rounded.GridView`) y "Análisis" (`Icons.Rounded.Insights`).

- **Cabecera fija bajo la barra** (visible en todas las pestañas): `ElectroCard` con 4 `ElectroMetricTile` en cuadrícula 2×2:
  - Carga instalada (VA);
  - Demanda (VA) — `emphasis`;
  - Corriente total (A);
  - Desbalance (%).
  - Debajo, una barra de balance de fases A/B: dos barras horizontales proporcionales a `phaseAVA` y `phaseBVA`, con `ElectroStatusChip`: OK si el desbalance es ≤ 5 %, WARN hasta 10 % y ERROR si es mayor.
- **Pestaña Circuitos:**
  - Lista de `CircuitRow` rediseñadas. Cada una lleva:
    - a la izquierda, una "pastilla" con el número de circuito (C-1) en JetBrains Mono sobre el color de sección;
    - en el centro, la descripción y una línea secundaria "20 A · 2P · 12 AWG · Negro";
    - a la derecha, el VA en mono y los amperios de la fase A/B en dos mini-chips.
  - Deslizar a la izquierda para eliminar y a la derecha para editar.
  - Botones ↑ ↓ para reordenar en un menú ⋮.
  - Al final, una tarjeta de totales con `CalculationRow` en mono: Subtotal, Reserva %, Total + reserva, Factor de demanda, Demanda.
  - Los campos de reserva y factor de demanda son editables con un `Slider` + campo numérico.
  - Botón "Sincronizar desde plano" (si hay plano vinculado), en un `OutlinedButton` con el color de sección; muestra un Snackbar con "N circuitos importados".
  - FAB "Agregar circuito".
- **Pestaña Tablero:**
  - Dibujo del tablero en un `Canvas`, como un panel real:
    - marco con radio `cardRadius`;
    - barra central de fases A/B;
    - espacios en 2 columnas numeradas (impares a la izquierda, pares a la derecha);
    - cada breaker se dibuja como un rectángulo con el amperaje en mono;
    - el color del breaker indica la fase (A = color de sección, B = `primary`);
    - los espacios libres son rectángulos punteados `outline`.
  - Debajo: selector de tamaño de gabinete (chips 4/8/12/16/20/24/30/42), interruptor "Empotrado/Sobrepuesto" y marca del principal.
- **Pestaña Análisis:**
  - Tarjetas `ElectroCard` con `RecommendationItem` rediseñado: icono en `ElectroSectionIconBox` pequeño (32 dp), etiqueta y valor en mono. Incluye:
    - breaker principal;
    - calibre de acometida;
    - tierra;
    - tamaño de gabinete;
    - espacios libres.
  - Los avisos van en `ElectroStatusChip`.
  - Botón grande "Exportar PDF" (abre el personalizador de PDF actual).
- **Formulario de circuito:** reemplaza `AddEditCircuitDialog` por `ElectroFormSheet`, con secciones agrupadas:
  - "Identificación": número y descripción;
  - "Eléctrico": voltaje con chips 120/208/240, polos con chips 1/2/3, VA, amperios automáticos/manual con un switch;
  - "Protección y conductor": breaker en un dropdown 15–100 A, calibre AWG y color de conductor con muestras de color.
  - Muestra una vista previa en vivo de la corriente calculada en mono.

### B2. Presupuesto — color de sección `ElectroTheme.colors.sections.budgets`
Violeta `#7C3AED` en claro y azul `#60A5FA` en oscuro.

**Lista (`BudgetsListScreen.kt`):** el mismo patrón que la lista de cuadros.
- `ElectroModuleTopBar("Presupuestos", "N presupuestos")`.
- Cada tarjeta lleva:
  - `ElectroSectionIconBox(Icons.Rounded.RequestQuote)`;
  - nombre y cliente;
  - **total grande** en JetBrains Mono (con moneda);
  - fila Materiales / Mano de obra en mono pequeño;
  - fecha;
  - chip de proyecto vinculado;
  - menú ⋮: Duplicar, PDF, Eliminar.
- FAB "Nuevo presupuesto".

**Detalle (`BudgetAndMaterialsScreen.kt`):**
- 4 pestañas con `ElectroSegmentedTabs`:
  - "Resumen" (`Icons.Rounded.Dashboard`);
  - "Materiales" (`Icons.Rounded.Inventory2`);
  - "Mano de obra" (`Icons.Rounded.Engineering`);
  - "Catálogo" (`Icons.Rounded.MenuBook`).
- Quita el `TabRow` interno "Precios/Tarifas" del Catálogo y usa un segundo `ElectroSegmentedTabs` pequeño (alto 36 dp).
- **Resumen:**
  - "Hero" con el **total general** en JetBrains Mono 34 sp.
    - Claro: fondo con degradado suave del color de sección al 8 %.
    - Oscuro: tarjeta con borde superior de 3 dp y franja de peligro `HazardStripesCanvas` fina a la izquierda.
  - Barra apilada Materiales vs Mano de obra (proporcional) con leyenda.
  - Tarjeta de ajustes:
    - % de imprevistos;
    - % de utilidad;
    - % de impuesto (IVA) con `Slider` + campo;
    - moneda en chips (Q, $, €, MXN…).
  - Tabla final con `ElectroDataTable`: Materiales, Mano de obra, Subtotal, Imprevistos, Utilidad, Impuesto, **TOTAL** (fila resaltada).
  - Botones de ancho completo:
    - "Importar desde proyecto vinculado" (si existe);
    - "Exportar PDF" (color de sección).
- **Materiales:**
  - Buscador y chips de categoría (Tubería, Cable, Cajas, Protecciones, Iluminación, Accesorios).
  - Filas con:
    - nombre;
    - unidad;
    - stepper de cantidad (– cantidad +) en mono;
    - precio unitario;
    - subtotal en mono a la derecha.
  - Deslizar para eliminar; tocar para editar en `ElectroFormSheet`.
  - Barra fija inferior con "Subtotal materiales" en mono y el botón "Agregar".
  - "Agregar" abre un `ElectroFormSheet` con dos modos en `ElectroSegmentedTabs`:
    - "Desde catálogo": lista buscable con selección múltiple y cantidades;
    - "Manual": formulario.
- **Mano de obra:** el mismo patrón. Cada fila lleva:
  - actividad;
  - unidad (punto, ml, global, hora);
  - cantidad × tarifa = subtotal.
  - Atajos tipo chips: "Salida de iluminación", "Salida de tomacorriente", "Instalación de tablero", "Acometida", que agregan la línea con la tarifa del catálogo.
- **Catálogo:**
  - Dos sub-pestañas, "Precios de materiales" y "Tarifas de mano de obra", con `ElectroDataTable` editable.
  - Botón "Importar CSV" (reutiliza la lógica de `ImportCsvDialog`, pero en un `ElectroFormSheet`).
  - Botón "Auditar catálogo" (`runCatalogAudit`) que muestra el resultado en un Snackbar.
- **Formularios:** convierte a `ElectroFormSheet` todos estos `AlertDialog`:
  - `AddMaterialDialog`, `EditMaterialDialog`;
  - `AddLaborDialog`, `EditLaborDialog`;
  - `AddCatalogMaterialDialog`, `EditCatalogMaterialDialog`;
  - `AddCatalogRateDialog`, `EditCatalogRateDialog`;
  - `ImportCsvDialog`.
  - Valida números: muestra el error bajo el campo y no permitas guardar con cantidades ≤ 0 o precios negativos.

### B3. Detalles comunes
- Todos los números (VA, A, cantidades, precios, totales) van en **JetBrains Mono** con `Locale` del dispositivo y 2 decimales en dinero.
- Las animaciones son suaves: `animateContentSize` en tarjetas que se expanden, y `AnimatedContent` al cambiar de pestaña (fade 150 ms).
- Tamaños táctiles mínimos de 48 dp; añade `contentDescription` en todos los iconos accionables.
- En tablet (`widthDp ≥ 840`), la pestaña Circuitos y la de Materiales se muestran en dos columnas: lista a la izquierda y totales/tablero a la derecha.
- **No cambies la lógica de cálculo** de `LoadScheduleViewModel` ni de `BudgetAndMaterialsViewModel`. Solo puedes añadir los campos de ajuste del presupuesto (imprevistos/utilidad/impuesto/moneda) si no existen. Si los añades a la entidad `Budget`, incluye la migración Room correspondiente.
- Conserva todos los `testTag` existentes y añade estos:
  - `load_tab_circuits`, `load_tab_panel`, `load_tab_analysis`;
  - `budget_tab_summary`, `budget_tab_materials`, `budget_tab_labor`, `budget_tab_catalog`;
  - `circuit_form_sheet`, `material_form_sheet`.
- Agrega `@Preview` de cada pantalla en los dos temas (`ThemeMode.LIGHT` y `ThemeMode.DARK`) con datos de ejemplo.

---

## PARTE C — Pruebas y verificación

1. Crea `app/src/test/java/com/example/PlanEditorFlowTest.kt` (Robolectric, `@Config(sdk = [36])`, `@GraphicsMode(NATIVE)`, `createComposeRule`). Primero hace `setContent { ElectroCADTheme(ThemeMode.LIGHT) { CadEditorScreen(vm, onBack = {}) } }`. Después:
   - inserta un `Project` con `CadRepository(AppDatabase.getDatabase(app)).insertProject(...)` dentro de `runBlocking` y llama a `vm.loadProject(id)`;
   - en los `waitUntil`, llama a `shadowOf(Looper.getMainLooper()).idle()` para que corran las corrutinas de Room;
   - coloca un foco con `activeTool="SYMBOL"` + un clic en `cad_plan_canvas`, y comprueba que hay 1 elemento;
   - dibuja un muro con `swipe` y `activeTool="WALL"`, y comprueba que hay 2 elementos;
   - selecciona el foco tocándolo (adelanta `mainClock` 600 ms) y **arrástralo 100 px**: comprueba que `x1` aumentó entre 90 y 110 px, o el múltiplo de la cuadrícula más cercano si el ajuste está activo;
   - llama 10 veces a `moveSelectedElements(5f, 0f)` en modo mover y luego a `saveMovingSession()`: comprueba que `x1` aumentó 50 (sin ajuste a la cuadrícula);
   - llama a `undo()`: comprueba que **los IDs no cambian** y que la posición vuelve a la anterior;
   - cambia a `DOOR` y `WINDOW` desde la barra (por testTag) y dibuja una de cada una.
2. Agrega una prueba de captura (Roborazzi) para `LoadScheduleScreen` y `BudgetAndMaterialsScreen` en los dos temas.
3. Ejecuta `./gradlew :app:testDebugUnitTest` y deja **todas** las pruebas en verde (hoy hay 34 que pasan; no rompas ninguna).
4. Verificación manual en un teléfono:
   - crear plano → colocar 3 focos, 2 apagadores S₂ y 1 tablero;
   - dibujar muros, una puerta y una ventana;
   - mover un foco arrastrándolo con el dedo; debe seguir el dedo sin saltos;
   - deshacer y rehacer 5 veces y luego abrir propiedades del foco; no debe cerrarse ni quedar vacío;
   - girar el teléfono; el zoom y la herramienta deben mantenerse;
   - abrir Cuadro de carga y Presupuesto en tema claro y oscuro y confirmar que se ven igual que Inicio/Planos (tarjetas, colores de sección, números en mono, hojas inferiores en lugar de diálogos).

Al terminar, dame un resumen de los archivos modificados y cualquier punto que no se haya podido completar.
