# prompts (app eletrocad; arreglar cierre al crear plano)

> Pega este prompt en Google AI Studio con el proyecto ElectroCAD abierto. Aplícalo **antes** del prompt de rediseño de Cuadro de carga y Presupuesto.

---

## Problema

La app **se cierra** cuando el usuario entra a crear un plano eléctrico: abre Planos, toca "Nuevo plano" o abre el editor. Esto debe quedar resuelto y además blindado, para que un dato dañado nunca vuelva a cerrar la app.

## Paso 1 — Encontrar la causa real (obligatorio)

1. Ejecuta la app en el emulador y repite el flujo con **Logcat abierto**:
   - Inicio → tarjeta "Planos" → "Nuevo plano" → escribir nombre → "Crear plano" → editor;
   - colocar un foco;
   - abrir la paleta de símbolos;
   - abrir propiedades.
2. Busca la línea `FATAL EXCEPTION` y lee el `Caused by:`. **Corrige esa causa en su origen.** Envolverla en un try/catch no basta. Al final, muéstrame el error que encontraste y el archivo y la línea que corregiste.
3. Repite la prueba **sin borrar los datos de la app**, con planos ya creados en versiones anteriores, y otra vez tras desinstalar e instalar de nuevo.

## Paso 2 — Puntos a revisar y blindar

Revisa cada uno. Si encuentras un problema, corrígelo:

1. **Base de datos (`data/AppDatabase.kt`)** — es la causa más común de cierre después de una actualización:
   - Si cambiaste cualquier `@Entity`, añadiste o quitaste un campo o una tabla (por ejemplo `layersJson` en `Project` o campos de ajustes en `Budget`), **sube `version`** y añade la `Migration` correspondiente **registrada** en `.addMigrations(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, …)`.
   - Cada migración debe dejar las tablas **exactamente** como las espera Room: mismos tipos, `NOT NULL`, valores por defecto e índices.
   - Añade `.fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)`.
   - Activa `exportSchema = true` (`room { schemaDirectory("$projectDir/schemas") }`) y crea una prueba con `MigrationTestHelper` que migre de 6 y de 7 a la versión actual.
   - Si abrir la base de datos lanza `IllegalStateException` (integridad o migración faltante), **no cierres la app**. Muestra una pantalla "No se pudieron cargar tus datos" con dos botones:
     - "Reintentar";
     - "Restablecer datos" (con confirmación; borra la BD y reinicia).
2. **Crear plano (`ui/plans/PlansViewModel.createPlan`)**:
   - envuelve la inserción en `try/catch`;
   - si falla, muestra un Snackbar "No se pudo crear el plano: <mensaje>" y no navegues;
   - llama a `onCreated(id)` solo si `id > 0`.
3. **Navegación en el hilo principal.** Toda llamada a `navController.navigate(...)` dentro de una corrutina debe ejecutarse en `Dispatchers.Main`. Revisa sobre todo:
   - `OnboardingScreen` (botón continuar, después de `saveCreatorProfile`);
   - `PlansListScreen` (callback de `createPlan`);
   - el asistente de Proyecto.
   Navegar desde otro hilo lanza `IllegalStateException: Method setCurrentState must be called on the main thread`.
4. **Abrir el editor (`MainActivity`, ruta `plans/editor/{id}`, `CadEditorViewModel.loadProject`)**:
   - si `id <= 0` o el plano no existe (fue borrado), muestra "Plano no encontrado" con un botón "Volver" en vez de un editor vacío o un cierre;
   - no vuelvas a cargar si ya está cargado el mismo id: `if (_currentProject.value?.id == projectId && projectJob?.isActive == true) return`.
5. **Dibujo del lienzo y miniaturas** (`CadCanvasDrawer.drawAllElements`, `drawPlanMiniPreview`, `CadPlanRenderer`):
   - dibuja cada elemento dentro de `runCatching { … }`, de modo que un elemento con datos raros (NaN, `pointsJson` mal formado, `symbolType` desconocido, color inválido) se omita y no cierre la app; registra el error con `Log.w`;
   - ignora coordenadas `NaN` o infinitas;
   - si `TextMeasurer` recibe un texto vacío, no lo dibujes.
6. **Gestos del editor** (si ya aplicaste el prompt de correcciones):
   - el nuevo `awaitEachGesture` / `detectDragGestures` no debe llamar a `consume()` sobre cambios ya consumidos;
   - no leas `elements.first { … }` sin `firstOrNull`;
   - todas las búsquedas por id deben tolerar que el elemento ya no exista, por ejemplo después de deshacer.
7. **Listas con `key`.** En cualquier `LazyColumn` o `LazyRow`, la `key` debe ser única. Si dos elementos pueden repetir id o tipo, usa `key = { "${it.type}_${it.id}" }`. Una clave repetida cierra la app.
8. **`!!` y `first()`.** Busca en `ui/cad`, `ui/plans` y `data` todos los `!!`, `.first()`, `.last()`, `.single()` y `[0]` sobre listas que pueden estar vacías. Cámbialos por versiones seguras (`firstOrNull`, `getOrNull`, `?.let`).

## Paso 3 — Reporte de errores dentro de la app

Para que cualquier error futuro se pueda ver sin computadora:

1. En `ElectroCADApp` (crea una clase `Application` si no existe y regístrala en el `AndroidManifest`), instala `Thread.setDefaultUncaughtExceptionHandler`. Este manejador:
   - guarda en `filesDir/last_crash.txt` la fecha, el modelo, la versión de Android, la versión de la app y el `stackTraceToString()` completo;
   - luego llama al manejador original.
2. Al abrir la app, si existe `last_crash.txt`, muestra una hoja inferior "La app se cerró la última vez" con:
   - el error en `JetBrains Mono` (desplazable);
   - botón "Copiar error" (portapapeles);
   - botón "Compartir" (Intent de texto);
   - botón "Cerrar" (borra el archivo).
3. Añade en Ajustes → "Diagnóstico" una opción "Ver último error".

## Paso 4 — Pruebas

1. Crea `app/src/test/java/com/example/AppCreatePlanCrashTest.kt` (Robolectric, `@Config(sdk = [28, 31, 34, 36])`). Debe:
   - marcar la bienvenida como completada con `AppSettingsRepository.saveCreatorProfile(..., true)`;
   - insertar un plano, lanzar `MainActivity` con `ActivityScenario` y `createEmptyComposeRule()`;
   - recorrer `home_card_plans` → `plan_card_1` → `cad_plan_canvas` → `cad_quick_sym_LAMP` → toque en el lienzo → `cad_all_symbols_btn`;
   - en los `waitUntil`, llamar a `shadowOf(Looper.getMainLooper()).idle()`.
2. Agrega un caso que cree una base de datos **versión 6** a mano y luego abra la app: debe migrar y abrir el plano sin cerrarse. Usa el SQL de creación de la v6: tablas `projects`, `cad_elements`, `custom_symbols`, `load_circuits`, `load_schedules`, `material_catalog`, `labor_rates`, `project_materials`, `project_labor`, `project_budget_configs`.
   - Inserta un elemento `SYMBOL` con `symbolType='SWITCH_BOX'` y `switchPositions='SIMPLE,SIMPLE,EMPTY'`.
   - Pon `user_version = 6`.
3. Ejecuta `./gradlew :app:testDebugUnitTest` y deja todo en verde.

Al terminar, dime:
- el error exacto que provocaba el cierre;
- cómo lo corregiste;
- la lista de archivos modificados.
