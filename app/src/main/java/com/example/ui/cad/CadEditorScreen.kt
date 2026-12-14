package com.example.ui.cad

import kotlinx.coroutines.delay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import android.widget.Toast
import java.util.Locale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import android.graphics.Paint
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CadElement
import com.example.data.Project
import kotlin.math.roundToInt

data class ConduitCable(
    val type: String,
    val size: String,
    val color: String,
    val use: String,
    val material: String = "Cobre"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadEditorScreen(
    viewModel: CadEditorViewModel,
    onBack: () -> Unit
) {
    val project by viewModel.currentProject.collectAsState()
    val elements by viewModel.elements.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    val layerSettings by viewModel.layerSettings.collectAsState()
    val isDarkModeVal by viewModel.isDarkMode.collectAsState()
    val isMovingVal by viewModel.isMovingMode.collectAsState()
    val cursorXVal by viewModel.cursorX.collectAsState()
    val cursorYVal by viewModel.cursorY.collectAsState()
    val zoomVal by viewModel.zoom.collectAsState()
    val panXVal by viewModel.panX.collectAsState()
    val panYVal by viewModel.panY.collectAsState()
    val activeToolVal by viewModel.activeTool.collectAsState()
    val activeLayerVal by viewModel.activeLayer.collectAsState()
    val selectedSymbolVal by viewModel.selectedSymbolType.collectAsState()
    val snapToGridVal by viewModel.snapToGrid.collectAsState()
    val showGridVal by viewModel.showGrid.collectAsState()

    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    var isLeftPanelVisible by remember(isLandscape) { mutableStateOf(false) } // always hide left panel as we are removing it
    var isRightPanelVisible by remember(isLandscape) { mutableStateOf(isLandscape) }

    var showExportDialog by remember { mutableStateOf(false) }
    var showLayerManager by remember { mutableStateOf(false) }
    var showCadConfig by remember { mutableStateOf(false) }
    var selectedElementForProperties by remember { mutableStateOf<CadElement?>(null) }
    var lastTapTime by remember { mutableStateOf(0L) }
    var lastTapPos by remember { mutableStateOf(Offset.Zero) }

    // Synchronize properties sidebar element (Select does NOT open properties automatically)
    LaunchedEffect(selectedIds, elements) {
        selectedElementForProperties = if (selectedIds.isNotEmpty()) {
            elements.find { it.id == selectedIds.first() }
        } else {
            null
        }
    }

    // Active drag-to-draw coordinates (in CAD space)
    var dragStartPoint by remember { mutableStateOf<Offset?>(null) }
    var dragCurrentPoint by remember { mutableStateOf<Offset?>(null) }
    var isDraggingSelectedElement by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            if (!isLandscape && !isMovingVal) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                project?.name ?: "Editor CAD",
                                fontSize = 13.sp, // Reduced font size for compact header
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Cliente: ${project?.client ?: "N/A"} • Diseñador: ${project?.designer ?: "N/A"} • Escala: ${project?.scale ?: "1:50"}",
                                fontSize = 9.sp, // Reduced font size for compact header
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { isRightPanelVisible = !isRightPanelVisible },
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = if (isRightPanelVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                            )
                        ) {
                            Icon(
                                imageVector = if (isRightPanelVisible) Icons.Default.Tune else Icons.Default.Settings,
                                contentDescription = "Propiedades"
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // Selection Operations
                        if (selectedIds.isNotEmpty()) {
                            IconButton(
                                onClick = { isRightPanelVisible = true },
                                modifier = Modifier.testTag("edit_element_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Editar")
                            }
                            IconButton(onClick = { viewModel.rotateSelected(90f) }) {
                                Icon(Icons.Default.RotateRight, contentDescription = "Rotar")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        }
    ) { innerPadding ->
        val actualPadding = if (isLandscape || isMovingVal) PaddingValues(0.dp) else innerPadding
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(actualPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Top control status bar & SINGLE UNIFIED CAD BLUEPRINT RIBBON TOOLBAR
                val isHorizontalScrollState = rememberScrollState()
                val context = androidx.compose.ui.platform.LocalContext.current

                if (!isMovingVal) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Active drawing guide
                        if (activeToolVal != "SELECT") {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    "Modo: Dibujar $activeToolVal (Arrastre en lienzo)",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        } else {
                            // Spacer to push zoom to the right when no active tool drawing
                            Spacer(modifier = Modifier.width(1.dp))
                        }

                        // Zoom levels info
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.zoom.value = (zoomVal * 0.8f).coerceAtLeast(0.2f) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Menos", modifier = Modifier.size(18.dp))
                            }
                            Text("${(zoomVal * 100).roundToInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { viewModel.zoom.value = (zoomVal * 1.2f).coerceAtMost(5f) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom Más", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = {
                                viewModel.zoom.value = 1f
                                viewModel.panX.value = 0f
                                viewModel.panY.value = 0f
                            }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Fullscreen, contentDescription = "Centrar", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(isHorizontalScrollState)
                            .padding(vertical = 4.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 0. EXIT CONTROL (Especially useful for full screen landscape)
                        ToolbarButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            label = "Regresar",
                            isSelected = false,
                            onClick = onBack
                        )

                        Box(modifier = Modifier.height(28.dp).width(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)))

                        // 1. Group: DIBUJO (Drawing tools)
                        Text(
                            "DIBUJO",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                        )
                        ToolbarButton(
                            icon = Icons.Default.TouchApp,
                            label = "Selección",
                            isSelected = activeToolVal == "SELECT",
                            onClick = { viewModel.activeTool.value = "SELECT" }
                        )
                        ToolbarButton(
                            icon = Icons.Default.HorizontalRule,
                            label = "Muro",
                            isSelected = activeToolVal == "WALL",
                            onClick = { 
                                viewModel.activeTool.value = "WALL" 
                                viewModel.activeLayer.value = "Architecture"
                            }
                        )
                        ToolbarButton(
                            icon = Icons.Default.MeetingRoom,
                            label = "Puerta",
                            isSelected = activeToolVal == "DOOR",
                            onClick = { 
                                viewModel.activeTool.value = "DOOR" 
                                viewModel.activeLayer.value = "Architecture"
                            }
                        )
                        ToolbarButton(
                            icon = Icons.Default.CropSquare,
                            label = "Ventana",
                            isSelected = activeToolVal == "WINDOW",
                            onClick = { 
                                viewModel.activeTool.value = "WINDOW" 
                                viewModel.activeLayer.value = "Architecture"
                            }
                        )
                        ToolbarButton(
                            icon = Icons.Default.ViewColumn,
                            label = "Columna",
                            isSelected = activeToolVal == "COLUMN",
                            onClick = { 
                                viewModel.activeTool.value = "COLUMN" 
                                viewModel.activeLayer.value = "Architecture"
                            }
                        )
                        ToolbarButton(
                            icon = Icons.Default.Sort,
                            label = "Escalera",
                            isSelected = activeToolVal == "STAIRS",
                            onClick = { 
                                viewModel.activeTool.value = "STAIRS" 
                                viewModel.activeLayer.value = "Architecture"
                            }
                        )
                        ToolbarButton(
                            icon = Icons.Default.Timeline,
                            label = "Canalización",
                            isSelected = activeToolVal == "CONDUIT",
                            onClick = { 
                                viewModel.activeTool.value = "CONDUIT" 
                                viewModel.activeLayer.value = "Conduit"
                            }
                        )
                        ToolbarButton(
                            icon = Icons.Default.Category,
                            label = "Símbolos",
                            isSelected = activeToolVal == "SYMBOL",
                            onClick = { 
                                viewModel.activeTool.value = "SYMBOL" 
                            }
                        )
                        ToolbarButton(
                            icon = Icons.Default.Straighten,
                            label = "Cotas/Regla",
                            isSelected = activeToolVal == "DIMENSION",
                            onClick = { 
                                viewModel.activeTool.value = "DIMENSION" 
                                viewModel.activeLayer.value = "Dimensions"
                            }
                        )
                        
                        Box(modifier = Modifier.height(28.dp).width(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)))

                        // 2. Group: EDICIÓN (Edit / Clipboard operations)
                        Text(
                            "EDICIÓN",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                        )
                        ToolbarButton(
                            icon = Icons.Default.ContentCopy,
                            label = "Copiar",
                            isSelected = false,
                            onClick = { viewModel.copySelected() }
                        )
                        ToolbarButton(
                            icon = Icons.Default.ContentPaste,
                            label = "Pegar",
                            isSelected = false,
                            onClick = { viewModel.pasteSelected() }
                        )
                        ToolbarButton(
                            icon = Icons.Default.CopyAll,
                            label = "Duplicar",
                            isSelected = false,
                            onClick = { viewModel.duplicateSelected() }
                        )
                        ToolbarButton(
                            icon = Icons.Default.Delete,
                            label = "Eliminar",
                            isSelected = false,
                            onClick = { viewModel.deleteSelected() }
                        )
                        
                        Box(modifier = Modifier.height(28.dp).width(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)))

                        // 3. Group: VISTA (Grid and brightness settings)
                        Text(
                            "VISTA",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                        )
                        ToolbarButton(
                            icon = if (showGridVal) Icons.Default.GridOn else Icons.Default.GridOff,
                            label = "Rejilla",
                            isSelected = showGridVal,
                            onClick = { viewModel.showGrid.value = !showGridVal }
                        )
                        ToolbarButton(
                            icon = if (snapToGridVal) Icons.Default.GridGoldenratio else Icons.Default.GridOff,
                            label = "Ajuste Snap",
                            isSelected = snapToGridVal,
                            onClick = { viewModel.snapToGrid.value = !snapToGridVal }
                        )
                        ToolbarButton(
                            icon = if (isDarkModeVal) Icons.Default.Brightness4 else Icons.Default.Brightness7,
                            label = if (isDarkModeVal) "Modo Oscuro" else "Modo Claro",
                            isSelected = isDarkModeVal,
                            onClick = { viewModel.isDarkMode.value = !isDarkModeVal }
                        )

                        Box(modifier = Modifier.height(28.dp).width(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)))

                        // 4. Group: HISTORIAL (Undo / Redo)
                        Text(
                            "HISTORIAL",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                        )
                        ToolbarButton(
                            icon = Icons.Default.Undo,
                            label = "Deshacer",
                            isSelected = false,
                            onClick = { viewModel.undo() }
                        )
                        ToolbarButton(
                            icon = Icons.Default.Redo,
                            label = "Rehacer",
                            isSelected = false,
                            onClick = { viewModel.redo() }
                        )

                        Box(modifier = Modifier.height(28.dp).width(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)))

                        // 5. Group: SISTEMA (Layers and Global Configuration)
                        Text(
                            "SISTEMA",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                        )
                        ToolbarButton(
                            icon = Icons.Default.Layers,
                            label = "Capas",
                            isSelected = showLayerManager,
                            onClick = { showLayerManager = true }
                        )
                        ToolbarButton(
                            icon = Icons.Default.Settings,
                            label = "Configuración CAD",
                            isSelected = showCadConfig,
                            onClick = { showCadConfig = true }
                        )

                        Box(modifier = Modifier.height(28.dp).width(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)))

                        // 6. Group: ARCHIVO (Project Actions)
                        Text(
                            "PROYECTO",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                        )
                        ToolbarButton(
                            icon = Icons.Default.Share,
                            label = "Exportar",
                            isSelected = false,
                            onClick = { showExportDialog = true }
                        )
                        ToolbarButton(
                            icon = Icons.Default.Save,
                            label = "Guardar",
                            isSelected = false,
                            onClick = { 
                                Toast.makeText(context, "Plano guardado automáticamente en la base de datos", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
                }

                // Interactive Blueprint Canvas
                val primaryColor = MaterialTheme.colorScheme.primary
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .border(1.dp, MaterialTheme.colorScheme.surfaceVariant)
                        .background(if (isDarkModeVal) Color(0xFF121316) else Color(0xFFECEFF1)) // High Density slate-dark or blueprint-light background
                ) {
                    // Inner Box dedicated entirely to interactive canvas gesture processing
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(activeToolVal, zoomVal, panXVal, panYVal, selectedElementForProperties, selectedIds) {
                                awaitEachGesture {
                                var isPinching = false
                                var dragStartCad: Offset? = null
                                var isDraggingElem = false

                                do {
                                    val event = awaitPointerEvent()
                                    val pointers = event.changes
                                    val pointerCount = pointers.size

                                    if (pointerCount >= 2) {
                                        isPinching = true
                                        val centroid = pointers.fold(Offset.Zero) { acc, c -> acc + c.position } / pointerCount.toFloat()
                                        
                                        val prevPointers = pointers.map { it.previousPosition }
                                        val currentDist = (pointers[0].position - pointers[1].position).getDistance()
                                        val prevDist = (prevPointers[0] - prevPointers[1]).getDistance()

                                        if (prevDist > 0f) {
                                            val scaleFactor = currentDist / prevDist
                                            val newZoom = (zoomVal * scaleFactor).coerceIn(0.2f, 5f)

                                            val focusX = centroid.x
                                            val focusY = centroid.y
                                            val newPanX = focusX - (focusX - panXVal) * (newZoom / zoomVal)
                                            val newPanY = focusY - (focusY - panYVal) * (newZoom / zoomVal)

                                            viewModel.zoom.value = newZoom
                                            viewModel.panX.value = newPanX
                                            viewModel.panY.value = newPanY
                                        }

                                        val centroidPrev = prevPointers.fold(Offset.Zero) { acc, c -> acc + c } / pointerCount.toFloat()
                                        val panDelta = centroid - centroidPrev
                                        viewModel.panX.value += panDelta.x
                                        viewModel.panY.value += panDelta.y

                                        pointers.forEach { it.consume() }
                                    } else if (pointerCount == 1 && !isPinching) {
                                        val pointer = pointers[0]
                                        val pos = pointer.position
                                        val cadPos = Offset((pos.x - panXVal) / zoomVal, (pos.y - panYVal) / zoomVal)

                                        if (pointer.pressed) {
                                            viewModel.cursorX.value = cadPos.x
                                            viewModel.cursorY.value = cadPos.y

                                            if (pointer.changedToDown()) {
                                                if (activeToolVal == "SELECT") {
                                                    val elem = selectedElementForProperties
                                                    if (elem != null) {
                                                        val dx = cadPos.x - elem.x1
                                                        val dy = cadPos.y - elem.y1
                                                        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                                                        val dist2 = if (elem.x2 != 0f || elem.y2 != 0f) {
                                                            val dx2 = cadPos.x - elem.x2
                                                            val dy2 = cadPos.y - elem.y2
                                                            kotlin.math.sqrt(dx2 * dx2 + dy2 * dy2)
                                                        } else {
                                                            Float.MAX_VALUE
                                                        }
                                                        if (dist < 40f || dist2 < 40f) {
                                                            isDraggingElem = true
                                                            viewModel.startDragging()
                                                        } else {
                                                            isDraggingElem = false
                                                        }
                                                    } else {
                                                        isDraggingElem = false
                                                    }
                                                } else {
                                                    dragStartPoint = cadPos
                                                    dragCurrentPoint = cadPos
                                                }
                                                dragStartCad = cadPos
                                            } else {
                                                if (activeToolVal == "SELECT") {
                                                    if (isDraggingElem) {
                                                        val prevPos = pointer.previousPosition
                                                        val prevCadPos = Offset((prevPos.x - panXVal) / zoomVal, (prevPos.y - panYVal) / zoomVal)
                                                        val dragDelta = cadPos - prevCadPos
                                                        viewModel.moveSelectedElements(dragDelta.x, dragDelta.y)
                                                    } else {
                                                        val prevPos = pointer.previousPosition
                                                        val panDelta = pos - prevPos
                                                        viewModel.panX.value += panDelta.x
                                                        viewModel.panY.value += panDelta.y
                                                    }
                                                } else {
                                                    dragCurrentPoint = cadPos
                                                }
                                            }
                                            pointer.consume()
                                        } else if (pointer.changedToUp()) {
                                            val dragDist = dragStartCad?.let { (cadPos - it).getDistance() } ?: 0f
                                            if (dragDist < 10f) {
                                                val currentTime = System.currentTimeMillis()
                                                val isDoubleTap = (currentTime - lastTapTime < 300L) &&
                                                        (cadPos - lastTapPos).getDistance() < 20f

                                                lastTapTime = currentTime
                                                lastTapPos = cadPos

                                                viewModel.handleCanvasTap(cadPos)
                                                if (isDoubleTap && activeToolVal == "SELECT") {
                                                    isRightPanelVisible = true
                                                }
                                            } else {
                                                if (activeToolVal == "SELECT" && isDraggingElem) {
                                                    viewModel.snapSelectedElements()
                                                } else if (activeToolVal != "SELECT") {
                                                    val start = dragStartPoint
                                                    val end = dragCurrentPoint
                                                    if (start != null && end != null) {
                                                        viewModel.addLineSegment(start, end, activeToolVal)
                                                    }
                                                }
                                            }
                                            dragStartPoint = null
                                            dragCurrentPoint = null
                                            isDraggingElem = false
                                            dragStartCad = null
                                            pointer.consume()
                                        }
                                    }
                                } while (pointers.any { it.pressed })
                            }
                        }
                        .testTag("blueprint_canvas")
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                        val canvasWidth = size.width
                        val canvasHeight = size.height

                        // Draw Grid Dots (High Density radial style)
                        if (showGridVal) {
                            val spacing = viewModel.gridSize.value
                            val gridStep = spacing * zoomVal
                            if (gridStep >= 8f) { // safeguard against extremely small grids
                                val startX = (panXVal % gridStep) - gridStep
                                val startY = (panYVal % gridStep) - gridStep

                                var x = startX
                                while (x < canvasWidth + gridStep) {
                                    var y = startY
                                    while (y < canvasHeight + gridStep) {
                                        drawCircle(
                                            color = if (isDarkModeVal) Color(0x22D0BCFF) else Color(0x3337474F), // Adaptive purple or slate dots
                                            radius = 1.2f,
                                            center = Offset(x, y)
                                        )
                                        y += gridStep
                                    }
                                    x += gridStep
                                }
                            }
                        }

                        // Draw architectural elements, lines, conduit, symbols
                        // We use the Compose scaling translation automatically
                        val drawColor = primaryColor
                        
                        // We apply pan & zoom transformations
                        withTransform({
                            translate(panXVal, panYVal)
                            scale(zoomVal, zoomVal, pivot = Offset.Zero)
                        }) {
                            // Call CAD elements drawings
                            CadCanvasDrawer.drawCadElements(
                                drawScope = this,
                                elements = elements,
                                project = project ?: Project(name = "", client = "", address = "", city = "", department = "", country = "", date = ""),
                                layerSettings = layerSettings,
                                selectedIds = selectedIds,
                                activeLayer = activeLayerVal,
                                isDarkMode = isDarkModeVal
                            )

                            // Render current dragging segment preview
                            val dStart = dragStartPoint
                            val dEnd = dragCurrentPoint
                            if (dStart != null && dEnd != null) {
                                val sPoint = if (snapToGridVal) viewModel.snapPoint(dStart) else dStart
                                val ePoint = if (snapToGridVal) viewModel.snapPoint(dEnd) else dEnd

                                when (activeToolVal) {
                                    "WALL" -> {
                                        drawLine(
                                            color = Color(0x76FF007F),
                                            start = sPoint,
                                            end = ePoint,
                                            strokeWidth = 10f
                                        )
                                    }
                                    "STAIRS" -> {
                                        val left = sPoint.x.coerceAtMost(ePoint.x)
                                        val top = sPoint.y.coerceAtMost(ePoint.y)
                                        val w = kotlin.math.abs(sPoint.x - ePoint.x)
                                        val h = kotlin.math.abs(sPoint.y - ePoint.y)
                                        if (w > 0.1f && h > 0.1f) {
                                            drawRect(
                                                color = if (isDarkModeVal) Color(0xFFFFD54F).copy(alpha = 0.5f) else Color(0xFFE65100).copy(alpha = 0.5f),
                                                topLeft = Offset(left, top),
                                                size = Size(w, h),
                                                style = Stroke(width = 4f)
                                            )
                                            val numSteps = 8
                                            if (w > h) {
                                                val stepW = w / numSteps
                                                for (i in 1 until numSteps) {
                                                    val x = left + i * stepW
                                                    drawLine(
                                                        color = if (isDarkModeVal) Color(0xFFFFD54F).copy(alpha = 0.5f) else Color(0xFFE65100).copy(alpha = 0.5f),
                                                        start = Offset(x, top),
                                                        end = Offset(x, top + h),
                                                        strokeWidth = 2f
                                                    )
                                                }
                                            } else {
                                                val stepH = h / numSteps
                                                for (i in 1 until numSteps) {
                                                    val y = top + i * stepH
                                                    drawLine(
                                                        color = if (isDarkModeVal) Color(0xFFFFD54F).copy(alpha = 0.5f) else Color(0xFFE65100).copy(alpha = 0.5f),
                                                        start = Offset(left, y),
                                                        end = Offset(left + w, y),
                                                        strokeWidth = 2f
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    "CONDUIT" -> {
                                        drawLine(
                                            color = Color(0x7600E5FF),
                                            start = sPoint,
                                            end = ePoint,
                                            strokeWidth = 4f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 10f))
                                        )
                                    }
                                    else -> {
                                        drawLine(
                                            color = Color(0x76E0E0E0),
                                            start = sPoint,
                                            end = ePoint,
                                            strokeWidth = 2f
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Hot swap menu for Symbols placement when SYMBOL tool is selected
                if (activeToolVal == "SYMBOL") {
                    SymbolSelectorOverlay(
                        selectedSymbol = selectedSymbolVal,
                        onSelect = { viewModel.selectedSymbolType.value = it }
                    )
                }

                // Floating active movement controller HUD for frictionless placement
                if (isMovingVal) {
                    var stepSize by remember { mutableStateOf(10f) }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                            .width(320.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "PANEL DE MOVIMIENTO",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 1.sp
                            )
                            
                            // Step Size Selector
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "Distancia de paso: ${stepSize.roundToInt()} px",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    listOf(1f, 5f, 10f, 25f, 50f).forEach { sizeOption ->
                                        val isSelected = stepSize == sizeOption
                                        Button(
                                            onClick = { stepSize = sizeOption },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)
                                        ) {
                                            Text("${sizeOption.roundToInt()}px", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(4.dp))
                            
                            // D-Pad
                            DPadController(
                                onMove = { dx, dy -> viewModel.moveSelectedElements(dx, dy) },
                                stepSize = stepSize
                            )
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            // Confirm/Cancel
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.saveMovingSession() },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Guardar", fontSize = 12.sp, color = Color.White)
                                }
                                Button(
                                    onClick = { viewModel.cancelMovingSession() },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Cancelar", fontSize = 12.sp, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

                // BOTTOM STATUS BAR: Cursor position, active layer, count of elements (Horizontally Scrollable to prevent squishing)
                if (!isLandscape && !isMovingVal) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Cursor: X: ${(cursorXVal / 10f).roundTo(1)}m, Y: ${(cursorYVal / 10f).roundTo(1)}m",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )

                        Text(
                            "Capa Activa: $activeLayerVal",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )

                        Text(
                            "Total Objetos: ${elements.size}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            maxLines = 1
                        )
                    }
                }
            }

            // RIGHT PANEL: Properties inspector (220.dp)
            AnimatedVisibility(
                visible = isRightPanelVisible && !isLandscape && !isMovingVal,
                enter = androidx.compose.animation.expandHorizontally() + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkHorizontally() + androidx.compose.animation.fadeOut()
            ) {
                PropertiesSidebar(
                    selectedElement = selectedElementForProperties,
                    onPropertyChange = { updated ->
                        viewModel.updateSelectedElementProperty(updated)
                    },
                    isMoving = isMovingVal,
                    onStartMoving = { elem ->
                        viewModel.startMovingSession(elem)
                    },
                    onSaveMoving = {
                        viewModel.saveMovingSession()
                    },
                    onCancelMoving = {
                        viewModel.cancelMovingSession()
                    },
                    onDelete = {
                        viewModel.deleteSelected()
                    },
                    modifier = Modifier
                        .width(220.dp)
                        .fillMaxHeight()
                        .border(1.dp, MaterialTheme.colorScheme.surfaceVariant)
                        .background(MaterialTheme.colorScheme.background)
                        .padding(8.dp)
                )
            }
        }
    }

    if (showExportDialog) {
        ExportPlanDialog(
            project = project,
            elements = elements,
            layerSettings = layerSettings,
            isDarkMode = isDarkModeVal,
            onDismiss = { showExportDialog = false }
        )
    }

    if (showLayerManager) {
        var newLayerName by remember { mutableStateOf("") }
        var showRenameDialogFor by remember { mutableStateOf<String?>(null) }
        var renameNewName by remember { mutableStateOf("") }
        var showColorPickerFor by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showLayerManager = false },
            title = { Text("Administrador de Capas", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Create Layer Input
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newLayerName,
                            onValueChange = { newLayerName = it },
                            placeholder = { Text("Nombre de capa", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f),
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                            singleLine = true
                        )
                        Button(
                            onClick = {
                                if (newLayerName.isNotBlank()) {
                                    viewModel.createLayer(newLayerName.trim())
                                    newLayerName = ""
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("Añadir", fontSize = 12.sp)
                        }
                    }

                    HorizontalDivider()

                    // Layers List
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(layerSettings.keys.toList()) { layerName ->
                            val layerState = layerSettings[layerName] ?: LayerState(layerName)
                            val isActive = activeLayerVal == layerName

                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // Layer Color Block
                                    val col = try {
                                        Color(android.graphics.Color.parseColor(layerState.color))
                                    } catch (e: Exception) {
                                        CadCanvasDrawer.getLayerDefaultColor(layerName)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(col)
                                            .clickable { showColorPickerFor = layerName }
                                            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                    )

                                    Spacer(modifier = Modifier.width(8.dp))

                                    // Name & Active Radio Indicator
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { viewModel.activeLayer.value = layerName },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = isActive,
                                            onClick = { viewModel.activeLayer.value = layerName },
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Text(
                                            layerName,
                                            fontSize = 12.sp,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Action Buttons: Edit, Visibility, Lock, Delete
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        // Visibility Toggle
                                        IconButton(
                                            onClick = { viewModel.toggleLayerVisibility(layerName) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (layerState.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                contentDescription = "Ver/Ocultar",
                                                modifier = Modifier.size(16.dp),
                                                tint = if (layerState.isVisible) MaterialTheme.colorScheme.primary else Color.Gray
                                            )
                                        }

                                        // Lock Toggle
                                        IconButton(
                                            onClick = { viewModel.toggleLayerLock(layerName) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (layerState.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                                contentDescription = "Bloquear",
                                                modifier = Modifier.size(16.dp),
                                                tint = if (layerState.isLocked) Color(0xFFF44336) else Color.Gray
                                            )
                                        }

                                        // Rename
                                        IconButton(
                                            onClick = {
                                                showRenameDialogFor = layerName
                                                renameNewName = layerName
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Renombrar",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }

                                        // Delete Layer (Exclude built-ins from deletion to protect CAD integrity)
                                        val isBuiltIn = listOf("Architecture", "Arquitectura", "Conduit", "Canalización", "Switches", "Outlets", "Switches", "Text", "Dimensions").any { it.equals(layerName, true) }
                                        if (!isBuiltIn) {
                                            IconButton(
                                                onClick = { viewModel.deleteLayer(layerName) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Eliminar",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = Color(0xFFF44336)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLayerManager = false }) {
                    Text("Cerrar")
                }
            }
        )

        // Sub Rename Dialog
        if (showRenameDialogFor != null) {
            val old = showRenameDialogFor!!
            AlertDialog(
                onDismissRequest = { showRenameDialogFor = null },
                title = { Text("Renombrar Capa", fontSize = 14.sp, fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = renameNewName,
                        onValueChange = { renameNewName = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        if (renameNewName.isNotBlank()) {
                            viewModel.renameLayer(old, renameNewName.trim())
                        }
                        showRenameDialogFor = null
                    }) {
                        Text("Aceptar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRenameDialogFor = null }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        // Sub Color Picker Dialog
        if (showColorPickerFor != null) {
            val target = showColorPickerFor!!
            val palette = listOf(
                "#90A4AE", "#4CAF50", "#FFEB3B", "#03A9F4", "#FF9800",
                "#E65100", "#9C27B0", "#E91E63", "#FFFFFF", "#212121",
                "#FF1744", "#00E676", "#2979FF", "#D500F9"
            )
            AlertDialog(
                onDismissRequest = { showColorPickerFor = null },
                title = { Text("Color de Capa", fontSize = 14.sp, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Selecciona un color para la capa '$target':", fontSize = 11.sp)
                        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(5),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.height(110.dp)
                        ) {
                            items(palette.size) { index ->
                                val hex = palette[index]
                                val col = Color(android.graphics.Color.parseColor(hex))
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(col)
                                        .border(2.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                        .clickable {
                                            viewModel.updateLayerColor(target, hex)
                                            showColorPickerFor = null
                                        }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showColorPickerFor = null }) {
                        Text("Cerrar")
                    }
                }
            )
        }
    }

    if (showCadConfig) {
        var tempIconSize by remember { mutableStateOf(CadConfig.iconSize) }
        var tempSymbolScale by remember { mutableStateOf(CadConfig.symbolScale) }
        var tempConduitThickness by remember { mutableStateOf(CadConfig.conduitThickness) }
        var tempLineThickness by remember { mutableStateOf(CadConfig.lineThickness) }

        AlertDialog(
            onDismissRequest = { showCadConfig = false },
            title = { Text("Configuración de Dibujo CAD", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Icon Size Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Tamaño de Iconos de Herramientas", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("${tempIconSize.roundToInt()} dp", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = tempIconSize,
                            onValueChange = { tempIconSize = it; CadConfig.iconSize = it },
                            valueRange = 12f..24f,
                            steps = 11
                        )
                    }

                    // 2. Symbol Scale Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Tamaño de Símbolos Eléctricos", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("${(tempSymbolScale * 100).roundToInt()}%", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = tempSymbolScale,
                            onValueChange = { tempSymbolScale = it; CadConfig.symbolScale = it },
                            valueRange = 0.5f..2.5f,
                            steps = 7
                        )
                    }

                    // 3. Conduit Thickness Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Tamaño de Canalizaciones", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("${(tempConduitThickness * 100).roundToInt()}%", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = tempConduitThickness,
                            onValueChange = { tempConduitThickness = it; CadConfig.conduitThickness = it },
                            valueRange = 0.5f..4.0f,
                            steps = 7
                        )
                    }

                    // 4. Line Thickness Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Grosor de Líneas de Dibujo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("${(tempLineThickness * 100).roundToInt()}%", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = tempLineThickness,
                            onValueChange = { tempLineThickness = it; CadConfig.lineThickness = it },
                            valueRange = 0.5f..4.0f,
                            steps = 7
                        )
                    }

                    // 5. Grid Spacing Slider
                    var gridSpacing by remember { mutableStateOf(viewModel.gridSize.value) }
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Espaciado de Rejilla", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("${gridSpacing.roundToInt()} px", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = gridSpacing,
                            onValueChange = { gridSpacing = it; viewModel.gridSize.value = it },
                            valueRange = 20f..80f,
                            steps = 5
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showCadConfig = false }) {
                    Text("Aceptar")
                }
            }
        )
    }
}

@Composable
fun DPadController(
    onMove: (dx: Float, dy: Float) -> Unit,
    stepSize: Float,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
    ) {
        // Up Row
        IconButton(
            onClick = { onMove(0f, -stepSize) },
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
        ) {
            Icon(Icons.Default.ArrowUpward, contentDescription = "Arriba", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
        }
        
        // Left, Right Row
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onMove(-stepSize, 0f) },
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Izquierda", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
            }
            
            // Center indicator
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
            )
            
            IconButton(
                onClick = { onMove(stepSize, 0f) },
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            ) {
                Icon(Icons.Default.ArrowForward, contentDescription = "Derecha", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
            }
        }
        
        // Down Row
        IconButton(
            onClick = { onMove(0f, stepSize) },
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
        ) {
            Icon(Icons.Default.ArrowDownward, contentDescription = "Abajo", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun PropertiesSidebar(
    selectedElement: CadElement?,
    onPropertyChange: (CadElement) -> Unit,
    isMoving: Boolean,
    onStartMoving: (CadElement) -> Unit,
    onSaveMoving: () -> Unit,
    onCancelMoving: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Keep local states for name, description and notes to avoid text cursor jump bug
    var localName by remember(selectedElement?.id) { mutableStateOf(selectedElement?.name ?: "") }
    var localDescription by remember(selectedElement?.id) { mutableStateOf(selectedElement?.description ?: "") }
    var localNotes by remember(selectedElement?.id) { mutableStateOf(selectedElement?.notes ?: "") }

    // Sync back to parent debounced
    LaunchedEffect(localName) {
        if (selectedElement != null && localName != selectedElement.name) {
            delay(300)
            onPropertyChange(selectedElement.copy(name = localName))
        }
    }

    LaunchedEffect(localDescription) {
        if (selectedElement != null && localDescription != selectedElement.description) {
            delay(300)
            onPropertyChange(selectedElement.copy(description = localDescription))
        }
    }

    LaunchedEffect(localNotes) {
        if (selectedElement != null && localNotes != selectedElement.notes) {
            delay(300)
            onPropertyChange(selectedElement.copy(notes = localNotes))
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "PROPIEDADES CAD",
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        if (selectedElement == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Selecciona un objeto en el plano para editar sus parámetros.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        "Tipo: ${selectedElement.type}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .background(
                                color = if (isMoving) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
                                       else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isMoving) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                       else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isMoving) "MOVIMIENTO ACTIVO\nArrastra la pieza para posicionarla." 
                                   else "POSICIÓN DE LA PIEZA",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isMoving) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!isMoving) {
                                Button(
                                    onClick = { onStartMoving(selectedElement) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    contentPadding = PaddingValues(vertical = 2.dp, horizontal = 4.dp)
                                ) {
                                    Icon(Icons.Default.OpenWith, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Mover Pieza", fontSize = 10.sp)
                                }
                            } else {
                                Button(
                                    onClick = onSaveMoving,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)), // Vibrant Green
                                    contentPadding = PaddingValues(vertical = 2.dp, horizontal = 4.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Guardar", fontSize = 10.sp, color = Color.White)
                                }
                                Button(
                                    onClick = onCancelMoving,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    contentPadding = PaddingValues(vertical = 2.dp, horizontal = 4.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Cancelar", fontSize = 10.sp, color = Color.White)
                                }
                            }
                        }
                    }
                }

                if (selectedElement.type == "TEXT") {
                    item {
                        OutlinedTextField(
                            value = localName,
                            onValueChange = { localName = it },
                            label = { Text("Contenido del Texto", fontSize = 11.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    item {
                        Divider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("Estilo de Fuente", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("SANS" to "Sans", "SERIF" to "Serif", "MONOSPACE" to "Mono").forEach { (fontKey, fontLabel) ->
                                val isSelected = localDescription.uppercase() == fontKey
                                Button(
                                    onClick = { localDescription = fontKey },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    contentPadding = PaddingValues(vertical = 4.dp)
                                ) {
                                    Text(fontLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item {
                        Divider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("Tamaño del Texto (px)", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(4.dp))
                        val currentSize = if (selectedElement.thickness > 0f) selectedElement.thickness else 14f
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Slider(
                                value = currentSize,
                                onValueChange = { onPropertyChange(selectedElement.copy(thickness = it)) },
                                valueRange = 8f..48f,
                                steps = 40,
                                modifier = Modifier.weight(1f)
                            )
                            Text("${currentSize.roundToInt()}px", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
                        }
                    }

                    item {
                        Divider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("Color del Texto", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(4.dp))
                        val colorOptions = listOf(
                            "#FFFFFFFF" to "Blanco",
                            "#FF1E1E1E" to "Negro",
                            "#FFFFEB3B" to "Amarillo",
                            "#FF00E5FF" to "Cian",
                            "#FF4CAF50" to "Verde",
                            "#FFFF9800" to "Naranja",
                            "#FFF44336" to "Rojo",
                            "#FFE040FB" to "Fucsia"
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            colorOptions.forEach { (colorHex, colorName) ->
                                val resolvedHex = if (selectedElement.color.isNotEmpty()) selectedElement.color else "#FFFFFFFF"
                                val isSelected = resolvedHex.uppercase() == colorHex.uppercase()
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color(android.graphics.Color.parseColor(colorHex)))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            onPropertyChange(selectedElement.copy(color = colorHex))
                                        }
                                )
                            }
                        }
                    }

                    item {
                        Divider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("Rotación Rápida", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf(0f, 90f, 180f, 270f).forEach { angle ->
                                val isSelected = selectedElement.rotation == angle
                                Button(
                                    onClick = { onPropertyChange(selectedElement.copy(rotation = angle)) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    contentPadding = PaddingValues(vertical = 4.dp)
                                ) {
                                    Text("${angle.roundToInt()}°", fontSize = 10.sp)
                                }
                            }
                        }
                    }
                } else {
                    item {
                        OutlinedTextField(
                            value = localName,
                            onValueChange = { localName = it },
                            label = { Text("Nombre / Etiqueta", fontSize = 11.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = localDescription,
                            onValueChange = { localDescription = it },
                            label = { Text("Descripción", fontSize = 11.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2
                        )
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = selectedElement.x1.toString(),
                            onValueChange = {
                                val v = it.toFloatOrNull() ?: selectedElement.x1
                                onPropertyChange(selectedElement.copy(x1 = v))
                            },
                            label = { Text("X1", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = selectedElement.y1.toString(),
                            onValueChange = {
                                val v = it.toFloatOrNull() ?: selectedElement.y1
                                onPropertyChange(selectedElement.copy(y1 = v))
                            },
                            label = { Text("Y1", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }

                if (selectedElement.x2 != 0f || selectedElement.y2 != 0f) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedTextField(
                                value = selectedElement.x2.toString(),
                                onValueChange = {
                                    val v = it.toFloatOrNull() ?: selectedElement.x2
                                    onPropertyChange(selectedElement.copy(x2 = v))
                                },
                                label = { Text("X2", fontSize = 10.sp) },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = selectedElement.y2.toString(),
                                onValueChange = {
                                    val v = it.toFloatOrNull() ?: selectedElement.y2
                                    onPropertyChange(selectedElement.copy(y2 = v))
                                },
                                label = { Text("Y2", fontSize = 10.sp) },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = selectedElement.rotation.toString(),
                        onValueChange = {
                            val v = it.toFloatOrNull() ?: selectedElement.rotation
                            onPropertyChange(selectedElement.copy(rotation = v))
                        },
                        label = { Text("Rotación (°)", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                item {
                    OutlinedTextField(
                        value = selectedElement.scale.toString(),
                        onValueChange = {
                            val v = it.toFloatOrNull() ?: selectedElement.scale
                            onPropertyChange(selectedElement.copy(scale = v))
                        },
                        label = { Text("Escala / Tamaño", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                // DYNAMIC SWITCH CONFIGURATIONS (Only for Switches)
                if (selectedElement.type == "SYMBOL" && selectedElement.symbolType.startsWith("SWITCH")) {
                    item {
                        Divider(modifier = Modifier.padding(vertical = 8.dp))
                        Text(
                            "Configuración de Caja",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    val options = listOf("EMPTY" to "Vacía", "SIMPLE" to "Simple", "3_WAY" to "Conmutable (3 vías)", "4_WAY" to "Cruzamiento (4 vías)")
                    val positions = selectedElement.switchPositions.split(",").toMutableList()

                    for (pos in 0..2) {
                        item {
                            val currentType = positions.getOrElse(pos) { "EMPTY" }
                            var expandedPos by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { expandedPos = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        "Posición ${pos + 1}: ${options.find { it.first == currentType }?.second ?: "Vacía"}",
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                                DropdownMenu(
                                    expanded = expandedPos,
                                    onDismissRequest = { expandedPos = false }
                                ) {
                                    options.forEach { (typeKey, typeLabel) ->
                                        DropdownMenuItem(
                                            text = { Text(typeLabel, fontSize = 12.sp) },
                                            onClick = {
                                                while (positions.size <= pos) {
                                                    positions.add("EMPTY")
                                                }
                                                positions[pos] = typeKey
                                                onPropertyChange(selectedElement.copy(switchPositions = positions.joinToString(",")))
                                                expandedPos = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ADVANCED CONDUIT WIRE LIST AND SPECIFICATIONS
                if (selectedElement.type == "CONDUIT") {
                    val conduitType = if (selectedElement.tag.isNotEmpty()) selectedElement.tag else "PVC"
                    val conduitSize = if (selectedElement.description.isNotEmpty()) selectedElement.description else "1/2\""

                    item {
                        var expandedType by remember { mutableStateOf(false) }
                        var expandedSize by remember { mutableStateOf(false) }
                        
                        Divider(modifier = Modifier.padding(vertical = 8.dp))
                        Text(
                            "Canalización (Ducto)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Type Dropdown
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { expandedType = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Tipo: $conduitType", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                                DropdownMenu(expanded = expandedType, onDismissRequest = { expandedType = false }) {
                                    listOf("PVC", "EMT", "FMC", "IMC", "RMC", "ENT").forEach { typeOption ->
                                        DropdownMenuItem(
                                            text = { Text(typeOption, fontSize = 12.sp) },
                                            onClick = {
                                                onPropertyChange(selectedElement.copy(tag = typeOption))
                                                expandedType = false
                                            }
                                        )
                                    }
                                }
                            }
                            
                            // Size Dropdown
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { expandedSize = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Ø: $conduitSize", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                                DropdownMenu(expanded = expandedSize, onDismissRequest = { expandedSize = false }) {
                                    listOf("1/2\"", "3/4\"", "1\"", "1 1/4\"", "1 1/2\"", "2\"").forEach { sizeOption ->
                                        DropdownMenuItem(
                                            text = { Text(sizeOption, fontSize = 12.sp) },
                                            onClick = {
                                                onPropertyChange(selectedElement.copy(description = sizeOption))
                                                expandedSize = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val cablesList = selectedElement.conduitCables
                        .split(";")
                        .filter { it.isNotBlank() }
                        .mapNotNull {
                            val parts = it.split("|")
                            if (parts.size >= 5) {
                                ConduitCable(parts[0], parts[1], parts[2], parts[3], parts[4])
                            } else if (parts.size == 4) {
                                ConduitCable(parts[0], parts[1], parts[2], parts[3], "Cobre")
                            } else if (parts.size == 3) {
                                val rawType = parts[0]
                                val splitIndex = rawType.indexOf("#")
                                val (t, g) = if (splitIndex != -1) {
                                    rawType.substring(0, splitIndex).trim() to rawType.substring(splitIndex + 1).trim()
                                } else {
                                    rawType to "12"
                                }
                                ConduitCable(t, g, parts[1], parts[2], "Cobre")
                            } else null
                        }

                    // NEC Conduit Fill Validation Card
                    val parsedCableSizes = cablesList.map { it.size }
                    val cableAreaMap = mapOf(
                        "18" to 5.7f,
                        "16" to 5.7f,
                        "14" to 5.7f,
                        "12" to 8.6f,
                        "10" to 13.2f,
                        "8" to 23.8f,
                        "6" to 33.2f,
                        "4" to 52.8f,
                        "2" to 75.4f,
                        "1/0" to 122.7f,
                        "2/0" to 149.6f,
                        "3/0" to 181.5f,
                        "4/0" to 221.7f
                    )
                    val totalCableArea = parsedCableSizes.sumOf { size ->
                        (cableAreaMap[size] ?: 8.6f).toDouble()
                    }.toFloat()

                    val conduitAreaMap = mapOf(
                        "1/2\"" to 196f,
                        "3/4\"" to 343f,
                        "1\"" to 556f,
                        "1 1/4\"" to 968f,
                        "1 1/2\"" to 1314f,
                        "2\"" to 2165f
                    )
                    val totalConduitArea = conduitAreaMap[conduitSize] ?: 196f
                    val fillRate = if (totalConduitArea > 0f) (totalCableArea / totalConduitArea) * 100f else 0f
                    val maxAllowedFillRate = if (parsedCableSizes.size == 1) 53f else if (parsedCableSizes.size == 2) 31f else 40f

                    item {
                        val isOverFilled = fillRate > maxAllowedFillRate
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = if (isOverFilled) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
                                   else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.1f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isOverFilled) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                       else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isOverFilled) Icons.Default.Warning else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (isOverFilled) MaterialTheme.colorScheme.error else Color(0xFF4CAF50),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isOverFilled) "¡ADVERTENCIA: EXCESO DE LLENADO!" else "LLENADO DE DUCTO (NEC)",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isOverFilled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Ocupación actual: ${String.format(Locale.US, "%.1f", fillRate)}% de ${maxAllowedFillRate.roundToInt()}% max permitido (NEC).",
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "Área ocupada: ${String.format(Locale.US, "%.1f", totalCableArea)} mm² / ${totalConduitArea.roundToInt()} mm².",
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }

                    item {
                        Divider(modifier = Modifier.padding(vertical = 8.dp))
                        Text(
                            "Conductores (Cables)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (cablesList.isEmpty()) {
                        item {
                            Text(
                                "No hay conductores en este ducto.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    } else {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                cablesList.forEachIndexed { index, cable ->
                                    val displayColor = when (cable.color.lowercase()) {
                                        "azul", "blue" -> Color(0xFF0D47A1)
                                        "rojo", "red" -> Color(0xFFD32F2F)
                                        "negro", "black" -> Color(0xFF212121)
                                        "amarillo", "yellow" -> Color(0xFFFFEB3B)
                                        "verde", "green" -> Color(0xFF2E7D32)
                                        "blanco", "white" -> Color(0xFFE0E0E0)
                                        "gris" -> Color(0xFF9E9E9E)
                                        "marrón", "brown" -> Color(0xFF795548)
                                        "naranja", "orange" -> Color(0xFFFF9800)
                                        "violeta", "purple" -> Color(0xFF9C27B0)
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                    
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(displayColor)
                                                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), CircleShape)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(text = "${cable.type} #${cable.size}", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                Text(text = "${cable.color} - ${cable.use} (${cable.material})", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                                            }
                                            IconButton(
                                                onClick = {
                                                    val newList = cablesList.toMutableList()
                                                    newList.removeAt(index)
                                                    val newCablesStr = newList.joinToString(";") { "${it.type}|${it.size}|${it.color}|${it.use}|${it.material}" }
                                                    onPropertyChange(selectedElement.copy(conduitCables = newCablesStr))
                                                },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Eliminar cable",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        var cableType by remember { mutableStateOf("THHN") }
                        var cableSize by remember { mutableStateOf("12") }
                        var cableColor by remember { mutableStateOf("Azul") }
                        var cableUse by remember { mutableStateOf("Fase") }
                        var cableMaterial by remember { mutableStateOf("Cobre (Cu)") }
                        
                        val cableTypes = listOf("THHN", "TSJ 2 hilos", "TSJ 3 hilos", "TSJ 4 hilos", "Dúplex", "THNW", "TTR", "UF", "Concéntrico", "XHHW")
                        val cableSizes = listOf("18", "16", "14", "12", "10", "8", "6", "4", "2", "1/0", "2/0", "3/0", "4/0", "250 kcmil", "350 kcmil", "500 kcmil")
                        val cableColors = listOf("Azul", "Rojo", "Negro", "Amarillo", "Verde", "Blanco", "Gris", "Marrón", "Naranja", "Violeta")
                        val cableUses = listOf("Fase", "Neutro", "Tierra", "Retorno", "Control", "Acometida", "Fase A", "Fase B", "Fase C")
                        val cableMaterials = listOf("Cobre (Cu)", "Aluminio (Al)")

                        var expType by remember { mutableStateOf(false) }
                        var expSize by remember { mutableStateOf(false) }
                        var expColor by remember { mutableStateOf(false) }
                        var expUse by remember { mutableStateOf(false) }
                        var expMaterial by remember { mutableStateOf(false) }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Añadir Conductor", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { expType = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Tipo: $cableType", fontSize = 10.sp)
                                    Spacer(modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(12.dp))
                                }
                                DropdownMenu(expanded = expType, onDismissRequest = { expType = false }) {
                                    cableTypes.forEach { t ->
                                        DropdownMenuItem(
                                            text = { Text(t, fontSize = 11.sp) },
                                            onClick = {
                                                cableType = t
                                                expType = false
                                            }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { expSize = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Calibre/Número: #$cableSize", fontSize = 10.sp)
                                    Spacer(modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(12.dp))
                                }
                                DropdownMenu(expanded = expSize, onDismissRequest = { expSize = false }) {
                                    cableSizes.forEach { s ->
                                        DropdownMenuItem(
                                            text = { Text("#$s", fontSize = 11.sp) },
                                            onClick = {
                                                cableSize = s
                                                expSize = false
                                            }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { expColor = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Color: $cableColor", fontSize = 10.sp)
                                    Spacer(modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(12.dp))
                                }
                                DropdownMenu(expanded = expColor, onDismissRequest = { expColor = false }) {
                                    cableColors.forEach { c ->
                                        DropdownMenuItem(
                                            text = { Text(c, fontSize = 11.sp) },
                                            onClick = {
                                                cableColor = c
                                                expColor = false
                                            }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { expUse = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Función: $cableUse", fontSize = 10.sp)
                                    Spacer(modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(12.dp))
                                }
                                DropdownMenu(expanded = expUse, onDismissRequest = { expUse = false }) {
                                    cableUses.forEach { u ->
                                        DropdownMenuItem(
                                            text = { Text(u, fontSize = 11.sp) },
                                            onClick = {
                                                cableUse = u
                                                expUse = false
                                            }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { expMaterial = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Material: $cableMaterial", fontSize = 10.sp)
                                    Spacer(modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(12.dp))
                                }
                                DropdownMenu(expanded = expMaterial, onDismissRequest = { expMaterial = false }) {
                                    cableMaterials.forEach { m ->
                                        DropdownMenuItem(
                                            text = { Text(m, fontSize = 11.sp) },
                                            onClick = {
                                                cableMaterial = m
                                                expMaterial = false
                                            }
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val newCableStr = "$cableType|$cableSize|$cableColor|$cableUse|$cableMaterial"
                                    val currentCables = selectedElement.conduitCables
                                    val updatedCables = if (currentCables.isEmpty()) {
                                        newCableStr
                                    } else {
                                        "$currentCables;$newCableStr"
                                    }
                                    onPropertyChange(selectedElement.copy(conduitCables = updatedCables))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                Text("+ Agregar Conductor", fontSize = 10.sp)
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = localNotes,
                        onValueChange = { localNotes = it },
                        label = { Text("Notas de Instalador", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { onDelete() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Eliminar Objeto", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun SymbolSelectorOverlay(
    selectedSymbol: String,
    onSelect: (String) -> Unit
) {
    val categories = listOf(
        Triple("Iluminación", Color(0xFFFFB300), listOf(
            "LAMP" to "Lámpara",
            "LED_LAMP" to "Lámpara LED",
            "REFLECTOR" to "Reflector",
            "EMERGENCY_LAMP" to "Lámpara Emergencia",
            "CEILING_FAN" to "Ventilador Techo",
            "WALL_FAN" to "Ventilador Pared",
            "EXTRACTOR" to "Extractor"
        )),
        Triple("Interruptores", Color(0xFF4CAF50), listOf(
            "SWITCH_BOX" to "Interruptor Múltiple"
        )),
        Triple("Tomas Corriente", Color(0xFF2196F3), listOf(
            "OUTLET_SIMPLE" to "Toma Simple",
            "OUTLET_DOUBLE" to "Toma Doble",
            "OUTLET_GFCI" to "Toma GFCI",
            "OUTLET_240V" to "Toma 240V",
            "OUTLET_EXTERIOR" to "Toma Exterior WP",
            "OUTLET_FLOOR" to "Toma de Piso"
        )),
        Triple("Seguridad & Sensores", Color(0xFFE65100), listOf(
            "BELL" to "Timbre",
            "MOTION_SENSOR" to "Sensor Movimiento",
            "PHOTOCELL" to "Fotocelda",
            "TIMER" to "Temporizador (Timer)",
            "SMOKE_DETECTOR" to "Detector Humo",
            "GAS_DETECTOR" to "Detector Gas"
        )),
        Triple("Cajas & Tubos", Color(0xFF78909C), listOf(
            "BOX_RECT" to "Caja Rectangular 2x4",
            "BOX_SQ" to "Caja Cuadrada 4x4",
            "BOX_OCT" to "Caja Octagonal",
            "BOX_REG" to "Caja Paso/Registro",
            "CONDUIT_UP" to "Tubo Sube",
            "CONDUIT_DOWN" to "Tubo Baja",
            "CONDUIT_CROSS" to "Cruce de Tubería"
        )),
        Triple("Distribución", Color(0xFFF44336), listOf(
            "METER" to "Medidor / Contador",
            "SERVICE_ENTRANCE" to "Acometida",
            "MAIN_PANEL" to "Tablero QO",
            "SUB_PANEL" to "Subtablero"
        ))
    )

    Card(
        modifier = Modifier
            .padding(12.dp)
            .width(220.dp)
            .heightIn(max = 420.dp)
            .clickable(enabled = false) {} // Consume clicks to prevent propagation
            .pointerInput(Unit) {}, // Consume pointer gestures to prevent canvas panning
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                "SÍMBOLOS ELÉCTRICOS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                categories.forEach { (catName, catColor, itemsInCat) ->
                    item {
                        Text(
                            text = catName.uppercase(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = catColor,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 4.dp)
                        )
                    }
                    items(itemsInCat) { (key, label) ->
                        val isAct = selectedSymbol == key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isAct) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable { onSelect(key) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(catColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                label,
                                fontSize = 11.sp,
                                fontWeight = if (isAct) FontWeight.Bold else FontWeight.Normal,
                                color = if (isAct) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExportPlanDialog(
    project: Project?,
    elements: List<CadElement>,
    layerSettings: Map<String, LayerState>,
    isDarkMode: Boolean,
    onDismiss: () -> Unit
) {
    var selectedFormat by remember { mutableStateOf("PDF") }
    val context = androidx.compose.ui.platform.LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Exportar Plano Eléctrico",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "El plano se compilará con una carátula profesional incluyendo datos de escala, cliente, ciudad y observaciones conforme a las normas.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                )

                Text(
                    "Seleccionar formato de archivo:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )

                val formats = listOf("PDF", "PNG", "SVG")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    formats.forEach { fmt ->
                        val isSel = selectedFormat == fmt
                        Button(
                            onClick = { selectedFormat = fmt },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            Text(fmt, fontSize = 12.sp)
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.Green, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Carátula unificada incluida", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.Green, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exportación a escala vectorial (60 FPS rendering)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (project != null) {
                        CadExporter.exportPlan(
                            context = context,
                            project = project,
                            elements = elements,
                            layerSettings = layerSettings,
                            isDarkMode = isDarkMode,
                            format = selectedFormat
                        )
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("dialog_confirm_export")
            ) {
                Text("Exportar y Compartir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun ToolbarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuredSize = CadConfig.iconSize.dp
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            modifier = Modifier.size(configuredSize)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            maxLines = 1
        )
    }
}

// Helpers
fun Float.roundTo(decimals: Int): Float {
    var multiplier = 1.0f
    repeat(decimals) { multiplier *= 10f }
    return (this * multiplier).roundToInt() / multiplier
}

// Custom Modifier to scale Checkboxes down for layout tightness
fun Modifier.scaleCheckbox(scale: Float) = this.pointerInput(Unit) {} // fallback placeholder modifier for scaling
