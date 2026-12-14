package com.example.ui.cad

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppSettings
import com.example.data.CadElement
import com.example.data.Project
import com.example.data.SwitchNotationMode
import com.example.data.ThemeMode
import com.example.ui.theme.ElectroCADTheme
import com.example.ui.theme.ElectroTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TechnicalTagStyle
import kotlin.math.roundToInt

@Composable
fun CadEditorScreen(
    viewModel: CadEditorViewModel,
    onBack: () -> Unit
) {
    val project by viewModel.currentProject.collectAsStateWithLifecycle()
    val elements by viewModel.elements.collectAsStateWithLifecycle()
    val circuits by viewModel.circuits.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val layerSettings by viewModel.layerSettings.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
    val selectedSymbolType by viewModel.selectedSymbolType.collectAsStateWithLifecycle()
    val selectedConduitMount by viewModel.selectedConduitMount.collectAsStateWithLifecycle()
    val selectedConduitHomeRun by viewModel.selectedConduitHomeRun.collectAsStateWithLifecycle()
    val activeLayer by viewModel.activeLayer.collectAsStateWithLifecycle()
    val zoom by viewModel.zoom.collectAsStateWithLifecycle()
    val panX by viewModel.panX.collectAsStateWithLifecycle()
    val panY by viewModel.panY.collectAsStateWithLifecycle()
    val showGrid by viewModel.showGrid.collectAsStateWithLifecycle()
    val snapToGrid by viewModel.snapToGrid.collectAsStateWithLifecycle()
    val isMovingMode by viewModel.isMovingMode.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val hasClipboard by viewModel.hasClipboard.collectAsStateWithLifecycle()

    val eColors = ElectroTheme.colors
    val density = LocalDensity.current
    val minTouchRadiusPx = with(density) { 24.dp.toPx() }

    var showSymbolPalette by remember { mutableStateOf(false) }
    var showPropertiesSheet by remember { mutableStateOf(false) }
    var showLayerDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    var draftStartWorld by remember { mutableStateOf<Offset?>(null) }
    var draftCurrentWorld by remember { mutableStateOf<Offset?>(null) }

    val selectedElement = remember(elements, selectedIds) {
        val id = selectedIds.firstOrNull()
        elements.firstOrNull { it.id == id }
    }

    BackHandler(enabled = showPropertiesSheet || showSymbolPalette || isMovingMode) {
        when {
            isMovingMode -> viewModel.cancelMovingSession()
            showPropertiesSheet -> showPropertiesSheet = false
            showSymbolPalette -> showSymbolPalette = false
        }
    }

    val isSegmentTool = activeTool in listOf("WALL", "DOOR", "WINDOW", "CONDUIT", "DIMENSION", "STAIRS")

    val gestureModifier = Modifier
        .pointerInput(activeTool, zoom, panX, panY, minTouchRadiusPx) {
            detectTapGestures(
                onTap = { tapScreen ->
                    val worldPt = Offset(
                        (tapScreen.x - panX) / zoom,
                        (tapScreen.y - panY) / zoom
                    )
                    viewModel.cursorX.value = worldPt.x
                    viewModel.cursorY.value = worldPt.y
                    viewModel.handleCanvasTap(worldPt, minTouchRadiusPx)
                },
                onDoubleTap = { tapScreen ->
                    if (activeTool == "SELECT") {
                        val worldPt = Offset(
                            (tapScreen.x - panX) / zoom,
                            (tapScreen.y - panY) / zoom
                        )
                        viewModel.handleCanvasTap(worldPt, minTouchRadiusPx)
                        if (viewModel.selectedIds.value.isNotEmpty()) {
                            showPropertiesSheet = true
                        }
                    }
                }
            )
        }
        .pointerInput(activeTool, isSegmentTool, isMovingMode) {
            if (isSegmentTool) {
                detectDragGestures(
                    onDragStart = { startScreen ->
                        val z = viewModel.zoom.value
                        val px = viewModel.panX.value
                        val py = viewModel.panY.value
                        val w = Offset((startScreen.x - px) / z, (startScreen.y - py) / z)
                        draftStartWorld = if (viewModel.snapToGrid.value) viewModel.snapPoint(w) else w
                        draftCurrentWorld = draftStartWorld
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val z = viewModel.zoom.value
                        val px = viewModel.panX.value
                        val py = viewModel.panY.value
                        val w = Offset((change.position.x - px) / z, (change.position.y - py) / z)
                        draftCurrentWorld = if (viewModel.snapToGrid.value) viewModel.snapPoint(w) else w
                    },
                    onDragEnd = {
                        val s = draftStartWorld
                        val e = draftCurrentWorld
                        if (s != null && e != null && (e - s).getDistance() > 8f) {
                            viewModel.addLineSegment(s, e, activeTool)
                        }
                        draftStartWorld = null
                        draftCurrentWorld = null
                    },
                    onDragCancel = {
                        draftStartWorld = null
                        draftCurrentWorld = null
                    }
                )
            } else if (isMovingMode) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val z = viewModel.zoom.value.coerceAtLeast(0.15f)
                        viewModel.moveSelectedElements(dragAmount.x / z, dragAmount.y / z)
                    },
                    onDragEnd = {
                        viewModel.snapSelectedElements()
                    }
                )
            } else {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    val newZoom = (viewModel.zoom.value * gestureZoom).coerceIn(0.25f, 4.5f)
                    viewModel.zoom.value = newZoom
                    viewModel.panX.value += pan.x
                    viewModel.panY.value += pan.y
                }
            }
        }

    CadEditorContent(
        project = project,
        elements = elements,
        layerSettings = layerSettings,
        selectedElement = selectedElement,
        activeTool = activeTool,
        selectedSymbolType = selectedSymbolType,
        selectedConduitMount = selectedConduitMount,
        selectedConduitHomeRun = selectedConduitHomeRun,
        zoom = zoom,
        panOffset = Offset(panX, panY),
        showGrid = showGrid,
        snapToGrid = snapToGrid,
        isMovingMode = isMovingMode,
        canUndo = canUndo,
        canRedo = canRedo,
        settings = settings,
        draftLine = if (draftStartWorld != null && draftCurrentWorld != null) {
            Pair(draftStartWorld!!, draftCurrentWorld!!)
        } else null,
        canvasGestureModifier = gestureModifier,
        onBack = onBack,
        onUndo = viewModel::undo,
        onRedo = viewModel::redo,
        onToggleGrid = { viewModel.showGrid.value = !showGrid },
        onToggleSnap = { viewModel.snapToGrid.value = !snapToGrid },
        onOpenLayers = { showLayerDialog = true },
        onOpenExport = { showExportDialog = true },
        onOpenSettings = { showSettingsDialog = true },
        onSelectTool = { tool ->
            viewModel.activeTool.value = tool
            if (tool != "SELECT") viewModel.saveMovingSession()
        },
        onSelectSymbolQuick = { sym ->
            viewModel.selectedSymbolType.value = sym
            viewModel.activeTool.value = "SYMBOL"
        },
        onOpenFullSymbolPalette = { showSymbolPalette = true },
        onResetViewport = viewModel::resetViewport,
        onConduitMountChange = { viewModel.selectedConduitMount.value = it },
        onToggleConduitHomeRun = { viewModel.selectedConduitHomeRun.value = !selectedConduitHomeRun },
        onRotateSelected = { viewModel.rotateSelected(45f) },
        onStartMoveSelected = { selectedElement?.let { viewModel.startMovingSession(it) } },
        onOpenProperties = { showPropertiesSheet = true },
        onMoveStep = viewModel::moveSelectedElements,
        onSaveMove = viewModel::saveMovingSession,
        onCancelMove = viewModel::cancelMovingSession
    )

    if (showSymbolPalette) {
        CadSymbolPaletteSheet(
            selectedSymbolType = selectedSymbolType,
            settings = settings,
            onSelectSymbol = { sym ->
                viewModel.selectedSymbolType.value = sym
                viewModel.activeTool.value = "SYMBOL"
            },
            onDismiss = { showSymbolPalette = false }
        )
    }

    if (showPropertiesSheet && selectedElement != null) {
        CadPropertiesSheet(
            element = selectedElement,
            circuits = circuits,
            settings = settings,
            hasClipboard = hasClipboard,
            suggestedNextLetter = viewModel.suggestNextControlLetter(),
            onUpdate = viewModel::updateSelectedElementProperty,
            onStartMove = { viewModel.startMovingSession(selectedElement) },
            onRotate = viewModel::rotateSelected,
            onScale = viewModel::scaleSelected,
            onFlipH = viewModel::flipHorizontalSelected,
            onFlipV = viewModel::flipVerticalSelected,
            onDuplicate = viewModel::duplicateSelected,
            onCopy = viewModel::copySelected,
            onPaste = viewModel::pasteSelected,
            onToggleLock = viewModel::lockUnlockSelected,
            onDelete = viewModel::deleteSelected,
            onDismiss = { showPropertiesSheet = false }
        )
    }

    if (showLayerDialog) {
        LayerManagerDialog(
            layers = layerSettings,
            activeLayer = activeLayer,
            onSelectActiveLayer = { viewModel.activeLayer.value = it },
            onToggleVisibility = viewModel::toggleLayerVisibility,
            onToggleLock = viewModel::toggleLayerLock,
            onCreateLayer = viewModel::createLayer,
            onDeleteLayer = viewModel::deleteLayer,
            onDismiss = { showLayerDialog = false }
        )
    }

    if (showSettingsDialog) {
        CadSettingsDialog(
            settings = settings,
            onThemeChange = viewModel::updateThemeMode,
            onNotationChange = viewModel::updateSwitchNotationMode,
            onSwitchCircleChange = viewModel::updateSwitchWithCircle,
            onSymbolScaleChange = viewModel::updateSymbolScale,
            onConduitThicknessChange = viewModel::updateConduitThickness,
            onLineThicknessChange = viewModel::updateLineThickness,
            onGridSizeChange = viewModel::updateGridSize,
            onShowMinimapChange = viewModel::updateShowMinimap,
            onReset = viewModel::resetSettings,
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showExportDialog) {
        ExportPlanDialog(
            project = project,
            elements = elements,
            layerSettings = layerSettings,
            isDarkMode = eColors.isDark,
            settings = settings,
            onSavePdfStyle = viewModel::savePlanPdfStyle,
            onDismiss = { showExportDialog = false }
        )
    }
}

@Composable
fun CadEditorContent(
    project: Project?,
    elements: List<CadElement>,
    layerSettings: Map<String, LayerState>,
    selectedElement: CadElement?,
    activeTool: String,
    selectedSymbolType: String,
    selectedConduitMount: String,
    selectedConduitHomeRun: Boolean,
    zoom: Float,
    panOffset: Offset,
    showGrid: Boolean,
    snapToGrid: Boolean,
    isMovingMode: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    settings: AppSettings,
    draftLine: Pair<Offset, Offset>? = null,
    canvasGestureModifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onToggleGrid: () -> Unit = {},
    onToggleSnap: () -> Unit = {},
    onOpenLayers: () -> Unit = {},
    onOpenExport: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onSelectTool: (String) -> Unit = {},
    onSelectSymbolQuick: (String) -> Unit = {},
    onOpenFullSymbolPalette: () -> Unit = {},
    onResetViewport: () -> Unit = {},
    onConduitMountChange: (String) -> Unit = {},
    onToggleConduitHomeRun: () -> Unit = {},
    onRotateSelected: () -> Unit = {},
    onStartMoveSelected: () -> Unit = {},
    onOpenProperties: () -> Unit = {},
    onMoveStep: (Float, Float) -> Unit = { _, _ -> },
    onSaveMove: () -> Unit = {},
    onCancelMove: () -> Unit = {}
) {
    val eColors = ElectroTheme.colors
    val eStyle = ElectroTheme.style

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadEditorTopBar(
                project = project,
                canUndo = canUndo,
                canRedo = canRedo,
                showGrid = showGrid,
                snapToGrid = snapToGrid,
                onBack = onBack,
                onUndo = onUndo,
                onRedo = onRedo,
                onToggleGrid = onToggleGrid,
                onToggleSnap = onToggleSnap,
                onOpenLayers = onOpenLayers,
                onOpenExport = onOpenExport,
                onOpenSettings = onOpenSettings
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Lienzo con borde y esquinas según el tema
            Surface(
                shape = RoundedCornerShape(eStyle.cardRadius),
                color = eColors.plan.canvasBackground,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    CadPlanCanvas(
                        elements = elements,
                        layerSettings = layerSettings,
                        selectedElementId = selectedElement?.id,
                        zoom = zoom,
                        panOffset = panOffset,
                        showGrid = showGrid,
                        settings = settings,
                        project = project,
                        draftLine = draftLine,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(canvasGestureModifier)
                    )

                    // Barra de herramientas flotante vertical a la izquierda
                    CadFloatingToolRail(
                        activeTool = activeTool,
                        selectedSymbolType = selectedSymbolType,
                        settings = settings,
                        onSelectTool = onSelectTool,
                        onOpenSymbolPalette = onOpenFullSymbolPalette,
                        onOpenLayers = onOpenLayers,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 10.dp)
                    )

                    // Indicador de zoom arriba a la derecha en JetBrains Mono + Minimapa opcional
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(eStyle.fieldRadius),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${(zoom * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = onResetViewport,
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CenterFocusStrong,
                                        contentDescription = "Centrar vista",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = settings.showMinimap) {
                            val minimapCache = remember { CadCanvasRenderCache() }
                            Surface(
                                shape = RoundedCornerShape(eStyle.fieldRadius),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.size(width = 128.dp, height = 88.dp)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    CadCanvasDrawer.drawPlanMiniPreview(
                                        drawScope = this,
                                        elements = elements,
                                        isDark = eColors.isDark,
                                        settings = settings,
                                        cache = minimapCache
                                    )
                                }
                            }
                        }
                    }

                    // Opciones rápidas de tubería cuando CONDUIT está activo
                    androidx.compose.animation.AnimatedVisibility(
                        visible = activeTool == "CONDUIT",
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp, start = 68.dp, end = 10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(eStyle.fieldRadius),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = selectedConduitMount == "CEILING",
                                    onClick = { onConduitMountChange("CEILING") },
                                    label = { Text("Techo ───") }
                                )
                                FilterChip(
                                    selected = selectedConduitMount == "FLOOR",
                                    onClick = { onConduitMountChange("FLOOR") },
                                    label = { Text("Piso - - -") }
                                )
                                FilterChip(
                                    selected = selectedConduitHomeRun,
                                    onClick = onToggleConduitHomeRun,
                                    label = { Text("Retorno ▸") }
                                )
                            }
                        }
                    }

                    // Píldora de acciones rápidas para elemento seleccionado
                    androidx.compose.animation.AnimatedVisibility(
                        visible = selectedElement != null && !isMovingMode && activeTool == "SELECT",
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp, start = 68.dp, end = 10.dp)
                    ) {
                        selectedElement?.let { el ->
                            val label = if (el.type == "SYMBOL") {
                                val code = ElectricalSymbols.getShortCode(el.symbolType, settings.switchNotationMode)
                                "${ElectricalSymbols.getSpec(el.symbolType).name} ($code)"
                            } else {
                                el.name.ifBlank { el.type }
                            }
                            Surface(
                                shape = RoundedCornerShape(eStyle.fieldRadius),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    IconButton(
                                        onClick = onRotateSelected,
                                        modifier = Modifier.testTag("quick_rotate_btn")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = "Rotar 45°", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = onStartMoveSelected,
                                        modifier = Modifier.testTag("quick_move_btn")
                                    ) {
                                        Icon(Icons.Rounded.OpenWith, contentDescription = "Mover", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Button(
                                        onClick = onOpenProperties,
                                        shape = RoundedCornerShape(eStyle.fieldRadius),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("open_properties_btn")
                                    ) {
                                        Text("Propiedades", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

                    // D-Pad de modo mover
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isMovingMode,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(eStyle.cardRadius.coerceAtMost(16.dp)),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text("MODO MOVER", style = TechnicalTagStyle, color = MaterialTheme.colorScheme.primary)
                                IconButton(onClick = { onMoveStep(0f, -10f) }) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Arriba")
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(onClick = { onMoveStep(-10f, 0f) }) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Izquierda")
                                    }
                                    IconButton(
                                        onClick = onSaveMove,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Confirmar", tint = MaterialTheme.colorScheme.onPrimary)
                                    }
                                    IconButton(onClick = { onMoveStep(10f, 0f) }) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Derecha")
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(onClick = { onMoveStep(0f, 10f) }) {
                                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Abajo")
                                    }
                                    TextButton(onClick = onCancelMove) {
                                        Text("Cancelar", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Hoja inferior "SÍMBOLOS" con chips de categoría y cuadrícula de 5 símbolos
            CadBottomSymbolsDock(
                selectedSymbolType = selectedSymbolType,
                isSymbolToolActive = activeTool == "SYMBOL",
                settings = settings,
                onSelectSymbol = onSelectSymbolQuick,
                onOpenAllSymbols = onOpenFullSymbolPalette
            )
        }
    }
}

private data class QuickSymbolCategory(
    val label: String,
    val symbols: List<String>
)

@Composable
private fun CadBottomSymbolsDock(
    selectedSymbolType: String,
    isSymbolToolActive: Boolean,
    settings: AppSettings,
    onSelectSymbol: (String) -> Unit,
    onOpenAllSymbols: () -> Unit
) {
    val eColors = ElectroTheme.colors
    val eStyle = ElectroTheme.style

    val categories = remember {
        listOf(
            QuickSymbolCategory("Focos", listOf("LAMP", "LED_LAMP", "WALL_LAMP", "FLUORESCENT", "REFLECTOR")),
            QuickSymbolCategory("Interruptores", listOf("SWITCH_SIMPLE", "SWITCH_DOUBLE", "SWITCH_TRIPLE", "SWITCH_3WAY", "SWITCH_4WAY")),
            QuickSymbolCategory("Tomas", listOf("OUTLET_DOUBLE", "OUTLET_GFCI", "OUTLET_240V", "OUTLET_WP", "OUTLET_FLOOR")),
            QuickSymbolCategory("Tableros", listOf("MAIN_PANEL", "SUB_PANEL", "METER", "SERVICE_ENTRANCE", "GROUND_ROD"))
        )
    }

    var activeCategoryIndex by remember { mutableIntStateOf(0) }
    val activeCategory = categories[activeCategoryIndex]
    val symbolCache = remember { SymbolRenderCache() }

    Surface(
        shape = RoundedCornerShape(topStart = eStyle.cardRadius, topEnd = eStyle.cardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SÍMBOLOS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Ver todos (45)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenAllSymbols)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("cad_all_symbols_btn")
                )
            }

            // Chips de categoría
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEachIndexed { idx, cat ->
                    val selected = idx == activeCategoryIndex
                    Surface(
                        shape = RoundedCornerShape(eStyle.chipRadius),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .clip(RoundedCornerShape(eStyle.chipRadius))
                            .clickable { activeCategoryIndex = idx }
                            .testTag("cad_sym_cat_$idx")
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Cuadrícula de 5 símbolos con vista previa y borde de 2 dp en el color principal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                activeCategory.symbols.forEach { symType ->
                    val isSelected = isSymbolToolActive && selectedSymbolType == symType
                    val code = ElectricalSymbols.getShortCode(symType, settings.switchNotationMode)
                    val symColor = ElectricalSymbols.getCategoryColor(symType, eColors.isDark)

                    Surface(
                        shape = RoundedCornerShape(eStyle.fieldRadius),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(eStyle.fieldRadius))
                            .clickable { onSelectSymbol(symType) }
                            .testTag("cad_quick_sym_$symType")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Canvas(modifier = Modifier.size(28.dp)) {
                                ElectricalSymbols.drawToCompose(
                                    drawScope = this,
                                    symbolType = symType,
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.minDimension * 0.36f,
                                    color = symColor,
                                    settings = settings,
                                    cache = symbolCache
                                )
                            }
                            Text(
                                text = code,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lienzo CAD reutilizable en [CadEditorScreen] y pruebas Roborazzi.
 */
@Composable
fun CadPlanCanvas(
    elements: List<CadElement>,
    layerSettings: Map<String, LayerState>,
    selectedElementId: Long?,
    zoom: Float,
    panOffset: Offset,
    showGrid: Boolean,
    settings: AppSettings,
    project: Project?,
    draftLine: Pair<Offset, Offset>? = null,
    modifier: Modifier = Modifier
) {
    val eColors = ElectroTheme.colors
    val renderCache = remember { CadCanvasRenderCache() }

    Canvas(
        modifier = modifier
            .background(eColors.plan.canvasBackground)
            .testTag("cad_plan_canvas")
    ) {
        if (showGrid) {
            CadCanvasDrawer.drawMillimeterGrid(
                drawScope = this,
                zoom = zoom,
                panOffset = panOffset,
                gridSize = settings.gridSize,
                isDark = eColors.isDark
            )
        }

        CadCanvasDrawer.drawAllElements(
            drawScope = this,
            elements = elements,
            layerSettings = layerSettings,
            selectedElementId = selectedElementId,
            zoom = zoom,
            panOffset = panOffset,
            isDark = eColors.isDark,
            settings = settings,
            project = project,
            cache = renderCache
        )

        if (draftLine != null) {
            val s = Offset(draftLine.first.x * zoom + panOffset.x, draftLine.first.y * zoom + panOffset.y)
            val e = Offset(draftLine.second.x * zoom + panOffset.x, draftLine.second.y * zoom + panOffset.y)
            drawLine(
                color = eColors.plan.selection,
                start = s,
                end = e,
                strokeWidth = 2.5f,
                cap = StrokeCap.Round
            )
            drawCircle(eColors.plan.selection, radius = 5f, center = s)
            drawCircle(eColors.plan.selection, radius = 5f, center = e)
        }
    }
}

internal fun samplePreviewPlanElements(): List<CadElement> {
    val cablesLights = "THHN|14 AWG|Negro|Fase|Cobre;THHN|14 AWG|Blanco|Neutro|Cobre;THHN|14 AWG|Amarillo|Retorno|Cobre"
    val cablesOutlets = "THHN|12 AWG|Negro|Fase|Cobre;THHN|12 AWG|Blanco|Neutro|Cobre;THHN|12 AWG|Verde|Tierra|Cobre"
    return listOf(
        CadElement(id = 1, projectId = 1, layer = "Architecture", type = "WALL", x1 = 90f, y1 = 80f, x2 = 520f, y2 = 80f, thickness = 3.5f),
        CadElement(id = 2, projectId = 1, layer = "Architecture", type = "WALL", x1 = 520f, y1 = 80f, x2 = 520f, y2 = 420f, thickness = 3.5f),
        CadElement(id = 3, projectId = 1, layer = "Architecture", type = "WALL", x1 = 520f, y1 = 420f, x2 = 90f, y2 = 420f, thickness = 3.5f),
        CadElement(id = 4, projectId = 1, layer = "Architecture", type = "WALL", x1 = 90f, y1 = 420f, x2 = 90f, y2 = 80f, thickness = 3.5f),
        CadElement(id = 5, projectId = 1, layer = "Architecture", type = "WALL", x1 = 330f, y1 = 80f, x2 = 330f, y2 = 280f, thickness = 2.5f),
        CadElement(id = 6, projectId = 1, layer = "Text", type = "ROOM_LABEL", x1 = 210f, y1 = 250f, name = "SALA"),
        CadElement(id = 7, projectId = 1, layer = "Text", type = "ROOM_LABEL", x1 = 425f, y1 = 250f, name = "COCINA"),
        CadElement(id = 8, projectId = 1, layer = "Switches", type = "SYMBOL", x1 = 125f, y1 = 385f, symbolType = "MAIN_PANEL", name = "TP"),
        CadElement(id = 9, projectId = 1, layer = "Lighting", type = "SYMBOL", x1 = 180f, y1 = 170f, symbolType = "LAMP", controlLetters = "a", powerWatts = 60f, circuitNumber = "C-1"),
        CadElement(id = 10, projectId = 1, layer = "Lighting", type = "SYMBOL", x1 = 270f, y1 = 170f, symbolType = "LAMP", controlLetters = "a", powerWatts = 60f, circuitNumber = "C-1"),
        CadElement(id = 11, projectId = 1, layer = "Lighting", type = "SYMBOL", x1 = 425f, y1 = 170f, symbolType = "LED_LAMP", controlLetters = "b", powerWatts = 18f, circuitNumber = "C-1"),
        CadElement(id = 12, projectId = 1, layer = "Switches", type = "SYMBOL", x1 = 250f, y1 = 390f, symbolType = "SWITCH_DOUBLE", controlLetters = "a,b"),
        CadElement(id = 13, projectId = 1, layer = "Switches", type = "SYMBOL", x1 = 355f, y1 = 260f, symbolType = "SWITCH_3WAY", controlLetters = "b"),
        CadElement(id = 14, projectId = 1, layer = "Outlets", type = "SYMBOL", x1 = 114f, y1 = 210f, symbolType = "OUTLET_DOUBLE", powerWatts = 180f, circuitNumber = "C-2"),
        CadElement(id = 15, projectId = 1, layer = "Outlets", type = "SYMBOL", x1 = 496f, y1 = 210f, symbolType = "OUTLET_GFCI", powerWatts = 180f, circuitNumber = "C-2"),
        CadElement(id = 16, projectId = 1, layer = "Conduit", type = "CONDUIT", x1 = 180f, y1 = 170f, x2 = 270f, y2 = 170f, conduitMount = "CEILING", conduitCables = cablesLights),
        CadElement(id = 17, projectId = 1, layer = "Conduit", type = "CONDUIT", x1 = 270f, y1 = 170f, x2 = 425f, y2 = 170f, conduitMount = "CEILING", conduitCables = cablesLights),
        CadElement(id = 18, projectId = 1, layer = "Conduit", type = "CONDUIT", x1 = 114f, y1 = 210f, x2 = 125f, y2 = 365f, conduitMount = "FLOOR", isHomeRun = true, circuitNumber = "C-2", conduitCables = cablesOutlets)
    )
}

@Preview(name = "Editor CAD - Claro Profesional", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun PreviewCadEditorLight() {
    ElectroCADTheme(themeMode = ThemeMode.LIGHT) {
        CadEditorContent(
            project = Project(1L, "Residencia Los Robles", "Familia Gómez", "", "", "", "", "2026-12-14", "1:50"),
            elements = samplePreviewPlanElements(),
            layerSettings = emptyMap(),
            selectedElement = null,
            activeTool = "SYMBOL",
            selectedSymbolType = "LAMP",
            selectedConduitMount = "CEILING",
            selectedConduitHomeRun = false,
            zoom = 1.0f,
            panOffset = Offset(10f, 30f),
            showGrid = true,
            snapToGrid = true,
            isMovingMode = false,
            canUndo = true,
            canRedo = false,
            settings = AppSettings(switchNotationMode = SwitchNotationMode.COUNT_BASED)
        )
    }
}

@Preview(name = "Editor CAD - Industrial Voltaje", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun PreviewCadEditorDark() {
    ElectroCADTheme(themeMode = ThemeMode.DARK) {
        CadEditorContent(
            project = Project(1L, "Residencia Los Robles", "Familia Gómez", "", "", "", "", "2026-12-14", "1:50"),
            elements = samplePreviewPlanElements(),
            layerSettings = emptyMap(),
            selectedElement = null,
            activeTool = "SYMBOL",
            selectedSymbolType = "LAMP",
            selectedConduitMount = "CEILING",
            selectedConduitHomeRun = false,
            zoom = 1.0f,
            panOffset = Offset(10f, 30f),
            showGrid = true,
            snapToGrid = true,
            isMovingMode = false,
            canUndo = true,
            canRedo = false,
            settings = AppSettings(switchNotationMode = SwitchNotationMode.COUNT_BASED)
        )
    }
}
