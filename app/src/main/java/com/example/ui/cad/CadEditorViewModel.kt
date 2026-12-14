package com.example.ui.cad

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.AppSettingsRepository
import com.example.data.CadElement
import com.example.data.CadRepository
import com.example.data.LoadCircuit
import com.example.data.Project
import com.example.data.SwitchNotationMode
import com.example.data.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.Stack
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class LayerState(
    val name: String,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val color: String = "#22D3EE",
    val thickness: Float = 2f
)

class CadEditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: CadRepository
    private val settingsRepository: AppSettingsRepository

    private var projectJob: Job? = null
    private var elementsJob: Job? = null
    private var circuitsJob: Job? = null

    private val _currentProject = MutableStateFlow<Project?>(null)
    val currentProject: StateFlow<Project?> = _currentProject.asStateFlow()

    private val _elements = MutableStateFlow<List<CadElement>>(emptyList())
    val elements: StateFlow<List<CadElement>> = _elements.asStateFlow()

    private val _circuits = MutableStateFlow<List<LoadCircuit>>(emptyList())
    val circuits: StateFlow<List<LoadCircuit>> = _circuits.asStateFlow()

    val settings: StateFlow<AppSettings>

    // Viewport & Editor states
    val zoom = MutableStateFlow(1f)
    val panX = MutableStateFlow(0f)
    val panY = MutableStateFlow(0f)
    val showGrid = MutableStateFlow(true)
    val snapToGrid = MutableStateFlow(true)
    val cursorX = MutableStateFlow(0f)
    val cursorY = MutableStateFlow(0f)

    // Layer Settings Map
    private val _layerSettings = MutableStateFlow<Map<String, LayerState>>(defaultLayers())
    val layerSettings: StateFlow<Map<String, LayerState>> = _layerSettings.asStateFlow()

    // Selections
    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    // Drawing Tool State
    val activeTool = MutableStateFlow("SELECT")
    val selectedSymbolType = MutableStateFlow("LAMP")
    val selectedConduitType = MutableStateFlow("PVC")
    val selectedConduitMount = MutableStateFlow("CEILING") // "CEILING" or "FLOOR"
    val selectedConduitHomeRun = MutableStateFlow(false)
    val selectedConduitCircuit = MutableStateFlow("")
    val activeLayer = MutableStateFlow("Architecture")

    // Moving session state
    val isMovingMode = MutableStateFlow(false)
    private var originalElement: CadElement? = null

    // Undo/Redo & Clipboard states
    private val undoStack = Stack<List<CadElement>>()
    private val redoStack = Stack<List<CadElement>>()
    private val clipboard = mutableListOf<CadElement>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _hasClipboard = MutableStateFlow(false)
    val hasClipboard: StateFlow<Boolean> = _hasClipboard.asStateFlow()

    init {
        val database = AppDatabase.getDatabase(application)
        repository = CadRepository(database)
        settingsRepository = AppSettingsRepository.getInstance(application)
        settings = settingsRepository.settingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )
    }

    private fun defaultLayers(): Map<String, LayerState> = mapOf(
        "Architecture" to LayerState("Architecture", color = "#CBD5E1", thickness = 2f),
        "Conduit" to LayerState("Conduit", color = "#22D3EE", thickness = 1.8f),
        "Lighting" to LayerState("Lighting", color = "#F59E0B", thickness = 2f),
        "Outlets" to LayerState("Outlets", color = "#34D399", thickness = 2f),
        "Switches" to LayerState("Switches", color = "#A78BFA", thickness = 2f),
        "Distribution" to LayerState("Distribution", color = "#F87171", thickness = 2f),
        "Text" to LayerState("Text", color = "#E6EDF7", thickness = 1.5f),
        "Dimensions" to LayerState("Dimensions", color = "#38BDF8", thickness = 1.2f)
    )

    // --- Settings Persistence ---
    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.updateThemeMode(mode) }
    }

    fun updateSwitchNotationMode(mode: SwitchNotationMode) {
        viewModelScope.launch { settingsRepository.updateSwitchNotationMode(mode) }
    }

    fun updateSwitchWithCircle(withCircle: Boolean) {
        viewModelScope.launch { settingsRepository.updateSwitchWithCircle(withCircle) }
    }

    fun updateIconSize(size: Float) {
        viewModelScope.launch { settingsRepository.updateIconSize(size) }
    }

    fun updateSymbolScale(scale: Float) {
        viewModelScope.launch { settingsRepository.updateSymbolScale(scale) }
    }

    fun updateConduitThickness(thickness: Float) {
        viewModelScope.launch { settingsRepository.updateConduitThickness(thickness) }
    }

    fun updateLineThickness(thickness: Float) {
        viewModelScope.launch { settingsRepository.updateLineThickness(thickness) }
    }

    fun updateGridSize(size: Float) {
        viewModelScope.launch { settingsRepository.updateGridSize(size) }
    }

    fun updateShowMinimap(show: Boolean) {
        viewModelScope.launch { settingsRepository.updateShowMinimap(show) }
    }

    fun resetSettings() {
        viewModelScope.launch { settingsRepository.resetDefaults() }
    }

    fun savePlanPdfStyle(style: com.example.ui.pdf.PdfStyle, saveAsDefault: Boolean) {
        val current = _currentProject.value ?: return
        val updated = current.copy(
            pdfStyleJson = style.toJson(),
            updatedAt = System.currentTimeMillis()
        )
        _currentProject.value = updated
        viewModelScope.launch {
            repository.updateProject(updated)
            if (saveAsDefault) {
                settingsRepository.updateDefaultPdfStyle(style)
            }
        }
    }

    // --- Project Loading ---
    fun loadProject(projectId: Long) {
        projectJob?.cancel()
        elementsJob?.cancel()
        circuitsJob?.cancel()

        _currentProject.value = null
        _elements.value = emptyList()
        _circuits.value = emptyList()
        zoom.value = 1f
        panX.value = 0f
        panY.value = 0f
        _selectedIds.value = emptySet()
        activeTool.value = "SELECT"
        selectedSymbolType.value = "LAMP"
        selectedConduitType.value = "PVC"
        selectedConduitMount.value = "CEILING"
        selectedConduitHomeRun.value = false
        selectedConduitCircuit.value = ""
        activeLayer.value = "Architecture"
        isMovingMode.value = false
        originalElement = null
        undoStack.clear()
        redoStack.clear()
        clipboard.clear()
        refreshHistoryFlags()
        _layerSettings.value = defaultLayers()

        projectJob = viewModelScope.launch {
            repository.getProjectById(projectId).collectLatest { loaded ->
                _currentProject.value = loaded
                circuitsJob?.cancel()
                val epId = loaded?.electricalProjectId
                if (epId != null) {
                    circuitsJob = viewModelScope.launch {
                        repository.getCircuitsForProject(epId).collectLatest { _circuits.value = it }
                    }
                } else {
                    _circuits.value = emptyList()
                }
            }
        }
        elementsJob = viewModelScope.launch {
            repository.getElementsForProject(projectId).collectLatest { _elements.value = it }
        }
    }

    private fun refreshHistoryFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        _hasClipboard.value = clipboard.isNotEmpty()
    }

    private fun saveHistoryState() {
        undoStack.push(_elements.value.map { it.copy() })
        redoStack.clear()
        refreshHistoryFlags()
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            val previousState = undoStack.pop()
            redoStack.push(_elements.value.map { it.copy() })
            refreshHistoryFlags()
            replaceElementsInDb(previousState)
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            val nextState = redoStack.pop()
            undoStack.push(_elements.value.map { it.copy() })
            refreshHistoryFlags()
            replaceElementsInDb(nextState)
        }
    }

    private fun replaceElementsInDb(targetList: List<CadElement>) {
        val projId = _currentProject.value?.id ?: return
        viewModelScope.launch {
            repository.deleteElementsByProjectId(projId)
            repository.insertElements(targetList.map { it.copy(id = 0) })
            _selectedIds.value = emptySet()
        }
    }

    fun suggestNextControlLetter(): String =
        ElectricalSymbols.suggestNextControlLetter(_elements.value)

    // --- Canvas Tap & >= 48dp Hit-Testing ---
    fun handleCanvasTap(worldOffset: Offset, minTouchRadiusPx: Float = 72f) {
        if (isMovingMode.value) {
            saveMovingSession()
        }
        if (activeTool.value != "SELECT") {
            handleToolDrawingAction(worldOffset)
            return
        }

        val clickedElement = findElementAt(worldOffset, minTouchRadiusPx)
        _selectedIds.value = if (clickedElement != null) setOf(clickedElement.id) else emptySet()
    }

    fun findElementAt(tapWorld: Offset, minTouchRadiusPx: Float = 72f): CadElement? {
        // Guarantee at least 48dp diameter (24dp radius in px) hit target regardless of zoom level
        val clickTolerance = maxOf(22f, minTouchRadiusPx / zoom.value.coerceAtLeast(0.15f))
        var bestMatch: CadElement? = null
        var bestDist = Float.MAX_VALUE

        _elements.value.forEach { elem ->
            val layerState = _layerSettings.value[elem.layer]
            if (layerState?.isVisible == false || layerState?.isLocked == true) return@forEach

            val dist = when (elem.type) {
                "SYMBOL", "ROOM_LABEL", "TEXT", "COLUMN" -> {
                    (tapWorld - Offset(elem.x1, elem.y1)).getDistance()
                }
                "CONDUIT" -> {
                    val pts = CadCanvasDrawer.parseConduitPoints(elem)
                    var minD = Float.MAX_VALUE
                    if (pts.size == 2) {
                        val a = pts[0]
                        val b = pts[1]
                        minD = distanceToSegment(tapWorld, a, b)
                        val dx = b.x - a.x
                        val dy = b.y - a.y
                        val len = sqrt(dx * dx + dy * dy)
                        if (len > 1f) {
                            val cf = if (elem.isHomeRun) 0.08f else 0.14f
                            val ctrlX = (a.x + b.x) / 2f - (dy / len) * (len * cf)
                            val ctrlY = (a.y + b.y) / 2f + (dx / len) * (len * cf)
                            val mid = Offset(
                                0.25f * a.x + 0.5f * ctrlX + 0.25f * b.x,
                                0.25f * a.y + 0.5f * ctrlY + 0.25f * b.y
                            )
                            minD = minOf(minD, (tapWorld - mid).getDistance())
                        }
                    } else {
                        for (i in 0 until pts.lastIndex) {
                            minD = minOf(minD, distanceToSegment(tapWorld, pts[i], pts[i + 1]))
                        }
                    }
                    minD
                }
                "WALL", "DOOR", "WINDOW", "DIMENSION", "STAIRS" -> {
                    distanceToSegment(tapWorld, Offset(elem.x1, elem.y1), Offset(elem.x2, elem.y2))
                }
                else -> Float.MAX_VALUE
            }

            // Slight priority bias for symbols so selecting a symbol sitting on a wall is effortless
            val effectiveDist = if (elem.type == "SYMBOL") dist * 0.85f else dist
            if (dist <= clickTolerance && effectiveDist < bestDist) {
                bestDist = effectiveDist
                bestMatch = elem
            }
        }
        return bestMatch
    }

    private fun distanceToSegment(p: Offset, a: Offset, b: Offset): Float {
        val l2 = (b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y)
        if (l2 == 0f) return (p - a).getDistance()
        val t = (((p.x - a.x) * (b.x - a.x) + (p.y - a.y) * (b.y - a.y)) / l2).coerceIn(0f, 1f)
        val projection = a + (b - a) * t
        return (p - projection).getDistance()
    }

    private fun handleToolDrawingAction(tapWorld: Offset) {
        val projId = _currentProject.value?.id ?: return
        val snapped = if (snapToGrid.value) snapPoint(tapWorld) else tapWorld

        saveHistoryState()

        viewModelScope.launch {
            when (activeTool.value) {
                "SYMBOL" -> {
                    val spec = ElectricalSymbols.getSpec(selectedSymbolType.value)
                    val suggestedControl = if (spec.supportsControlLetter && ElectricalSymbols.isSwitchType(spec.type)) {
                        suggestNextControlLetter()
                    } else {
                        ""
                    }
                    val newSymbol = CadElement(
                        projectId = projId,
                        layer = spec.category.defaultLayer,
                        type = "SYMBOL",
                        x1 = snapped.x,
                        y1 = snapped.y,
                        symbolType = spec.type,
                        scale = 1f,
                        name = if (spec.type == "MAIN_PANEL") "TP" else if (spec.type == "SUB_PANEL") "ST" else "",
                        controlLetters = suggestedControl,
                        powerWatts = spec.defaultWatts,
                        mountingHeight = spec.defaultMountingHeight
                    )
                    val newId = repository.insertElement(newSymbol)
                    _selectedIds.value = setOf(newId)
                }
                "ROOM_LABEL" -> {
                    val newLabel = CadElement(
                        projectId = projId,
                        layer = "Text",
                        type = "ROOM_LABEL",
                        x1 = snapped.x,
                        y1 = snapped.y,
                        name = "Habitación"
                    )
                    val newId = repository.insertElement(newLabel)
                    _selectedIds.value = setOf(newId)
                    activeTool.value = "SELECT"
                }
                "TEXT" -> {
                    val newText = CadElement(
                        projectId = projId,
                        layer = "Text",
                        type = "TEXT",
                        x1 = snapped.x,
                        y1 = snapped.y,
                        name = "Nota técnica"
                    )
                    val newId = repository.insertElement(newText)
                    _selectedIds.value = setOf(newId)
                    activeTool.value = "SELECT"
                }
                "COLUMN" -> {
                    val newCol = CadElement(
                        projectId = projId,
                        layer = "Architecture",
                        type = "COLUMN",
                        x1 = snapped.x,
                        y1 = snapped.y,
                        scale = 1f
                    )
                    val newId = repository.insertElement(newCol)
                    _selectedIds.value = setOf(newId)
                }
            }
        }
    }

    fun snapPoint(p: Offset): Offset {
        val size = settings.value.gridSize.coerceAtLeast(10f)
        val snappedX = (p.x / size).roundToInt() * size
        val snappedY = (p.y / size).roundToInt() * size
        return Offset(snappedX, snappedY)
    }

    fun addLineSegment(p1: Offset, p2: Offset, type: String) {
        val projId = _currentProject.value?.id ?: return
        val sp1 = if (snapToGrid.value) snapPoint(p1) else p1
        val sp2 = if (snapToGrid.value) snapPoint(p2) else p2

        saveHistoryState()

        val targetLayer = when (type) {
            "CONDUIT" -> "Conduit"
            "DIMENSION" -> "Dimensions"
            else -> "Architecture"
        }

        val defaultCables = if (type == "CONDUIT") {
            "THHN|12|Negro|Fase|Cobre;THHN|12|Blanco|Neutro|Cobre;THHN|12|Verde|Tierra|Cobre"
        } else ""

        viewModelScope.launch {
            val element = CadElement(
                projectId = projId,
                layer = targetLayer,
                type = type,
                x1 = sp1.x,
                y1 = sp1.y,
                x2 = sp2.x,
                y2 = sp2.y,
                tag = if (type == "CONDUIT") selectedConduitType.value else "",
                description = if (type == "CONDUIT") "1/2\"" else "",
                conduitCables = defaultCables,
                conduitMount = if (type == "CONDUIT") selectedConduitMount.value else "CEILING",
                isHomeRun = if (type == "CONDUIT") selectedConduitHomeRun.value else false,
                circuitNumber = if (type == "CONDUIT") selectedConduitCircuit.value else ""
            )
            val newId = repository.insertElement(element)
            _selectedIds.value = setOf(newId)
        }
    }

    // --- Properties & Load Schedule Sync ---
    fun updateSelectedElementProperty(updated: CadElement) {
        val previous = _elements.value.find { it.id == updated.id }
        saveHistoryState()
        viewModelScope.launch {
            repository.updateElement(updated)
            val affectedCircuits = setOfNotNull(
                previous?.circuitNumber?.trim()?.takeIf { it.isNotEmpty() },
                updated.circuitNumber.trim().takeIf { it.isNotEmpty() }
            )
            if (updated.type == "SYMBOL" && affectedCircuits.isNotEmpty()) {
                val updatedList = _elements.value.map { if (it.id == updated.id) updated else it }
                affectedCircuits.forEach { cNum ->
                    syncCircuitLoadInternal(cNum, updatedList)
                }
            }
        }
    }

    private suspend fun syncCircuitLoadInternal(rawCircuitNum: String, currentElements: List<CadElement>) {
        val normTarget = normalizeCircuitNumber(rawCircuitNum)
        val matchingCircuit = _circuits.value.firstOrNull {
            normalizeCircuitNumber(it.circuitNumber) == normTarget
        } ?: return

        val totalWatts = currentElements
            .filter { it.type == "SYMBOL" && normalizeCircuitNumber(it.circuitNumber) == normTarget }
            .sumOf { el ->
                val watts = if (el.powerWatts > 0f) el.powerWatts else ElectricalSymbols.getSpec(el.symbolType).defaultWatts
                watts.toDouble()
            }.toFloat()

        if (totalWatts <= 0f) return

        val voltage = matchingCircuit.voltage.coerceAtLeast(120)
        val newAmpsA: Float
        val newAmpsB: Float
        if (matchingCircuit.poles >= 2 || voltage >= 220) {
            val perPhase = ((totalWatts / 240f) * 10f).roundToInt() / 10f
            newAmpsA = perPhase
            newAmpsB = perPhase
        } else {
            val amps = ((totalWatts / 120f) * 10f).roundToInt() / 10f
            if (matchingCircuit.ampsPhaseB > matchingCircuit.ampsPhaseA) {
                newAmpsA = 0f
                newAmpsB = amps
            } else {
                newAmpsA = amps
                newAmpsB = 0f
            }
        }

        repository.updateCircuit(
            matchingCircuit.copy(
                installedLoad = totalWatts,
                ampsPhaseA = if (matchingCircuit.isManualAmps) matchingCircuit.ampsPhaseA else newAmpsA,
                ampsPhaseB = if (matchingCircuit.isManualAmps) matchingCircuit.ampsPhaseB else newAmpsB
            )
        )
    }

    private fun normalizeCircuitNumber(raw: String): String =
        raw.trim().uppercase(Locale.ROOT).removePrefix("C-").removePrefix("C").trim()

    // --- Moving & Manipulation ---
    fun startDragging() {
        val selected = _selectedIds.value
        if (selected.isEmpty() || isMovingMode.value) return
        val elem = _elements.value.find { selected.contains(it.id) } ?: return
        if (elem.isLocked) return
        saveHistoryState()
        originalElement = elem.copy()
        isMovingMode.value = true
    }

    fun startMovingSession(element: CadElement) {
        if (element.isLocked || isMovingMode.value) return
        saveHistoryState()
        originalElement = element.copy()
        isMovingMode.value = true
    }

    fun saveMovingSession() {
        isMovingMode.value = false
        originalElement = null
    }

    fun cancelMovingSession() {
        val orig = originalElement
        if (orig != null) {
            viewModelScope.launch { repository.updateElement(orig) }
        }
        isMovingMode.value = false
        originalElement = null
    }

    fun moveSelectedElements(dx: Float, dy: Float) {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        viewModelScope.launch {
            _elements.value
                .filter { selected.contains(it.id) && !it.isLocked }
                .forEach {
                    val hasSecondPt = it.type in listOf("WALL", "DOOR", "WINDOW", "CONDUIT", "DIMENSION", "STAIRS")
                    val updated = it.copy(
                        x1 = it.x1 + dx,
                        y1 = it.y1 + dy,
                        x2 = if (hasSecondPt) it.x2 + dx else it.x2,
                        y2 = if (hasSecondPt) it.y2 + dy else it.y2
                    )
                    repository.updateElement(updated)
                }
        }
    }

    fun snapSelectedElements() {
        if (!snapToGrid.value) return
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        viewModelScope.launch {
            _elements.value
                .filter { selected.contains(it.id) && !it.isLocked }
                .forEach {
                    val hasSecondPt = it.type in listOf("WALL", "DOOR", "WINDOW", "CONDUIT", "DIMENSION", "STAIRS")
                    val sp1 = snapPoint(Offset(it.x1, it.y1))
                    val sp2 = if (hasSecondPt) snapPoint(Offset(it.x2, it.y2)) else Offset(it.x2, it.y2)
                    repository.updateElement(it.copy(x1 = sp1.x, y1 = sp1.y, x2 = sp2.x, y2 = sp2.y))
                }
        }
    }

    fun deleteSelected() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        val listToDelete = _elements.value.filter { selected.contains(it.id) && !it.isLocked }
        if (listToDelete.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            repository.deleteElements(listToDelete)
            _selectedIds.value = emptySet()
        }
    }

    fun duplicateSelected() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            val newIds = mutableSetOf<Long>()
            _elements.value.filter { selected.contains(it.id) }.forEach {
                val hasSecondPt = it.type in listOf("WALL", "DOOR", "WINDOW", "CONDUIT", "DIMENSION", "STAIRS")
                val dup = it.copy(
                    id = 0,
                    isLocked = false,
                    x1 = it.x1 + 40f,
                    y1 = it.y1 + 40f,
                    x2 = if (hasSecondPt) it.x2 + 40f else it.x2,
                    y2 = if (hasSecondPt) it.y2 + 40f else it.y2
                )
                newIds.add(repository.insertElement(dup))
            }
            if (newIds.isNotEmpty()) _selectedIds.value = newIds
        }
    }

    fun rotateSelected(degrees: Float) {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            _elements.value.filter { selected.contains(it.id) && !it.isLocked }.forEach {
                val nextRot = ((it.rotation + degrees) % 360f + 360f) % 360f
                repository.updateElement(it.copy(rotation = nextRot))
            }
        }
    }

    fun scaleSelected(factor: Float) {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            _elements.value.filter { selected.contains(it.id) && !it.isLocked }.forEach {
                repository.updateElement(it.copy(scale = (it.scale * factor).coerceIn(0.4f, 3.5f)))
            }
        }
    }

    fun flipHorizontalSelected() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            _elements.value.filter { selected.contains(it.id) && !it.isLocked }.forEach {
                val hasSecondPt = it.type in listOf("WALL", "DOOR", "WINDOW", "CONDUIT", "DIMENSION", "STAIRS")
                val updated = if (hasSecondPt) {
                    it.copy(x1 = it.x2, x2 = it.x1)
                } else {
                    it.copy(rotation = ((180f - it.rotation) % 360f + 360f) % 360f)
                }
                repository.updateElement(updated)
            }
        }
    }

    fun flipVerticalSelected() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            _elements.value.filter { selected.contains(it.id) && !it.isLocked }.forEach {
                val hasSecondPt = it.type in listOf("WALL", "DOOR", "WINDOW", "CONDUIT", "DIMENSION", "STAIRS")
                val updated = if (hasSecondPt) {
                    it.copy(y1 = it.y2, y2 = it.y1)
                } else {
                    it.copy(rotation = ((-it.rotation) % 360f + 360f) % 360f)
                }
                repository.updateElement(updated)
            }
        }
    }

    fun lockUnlockSelected() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            _elements.value.filter { selected.contains(it.id) }.forEach {
                repository.updateElement(it.copy(isLocked = !it.isLocked))
            }
        }
    }

    fun copySelected() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        clipboard.clear()
        clipboard.addAll(_elements.value.filter { selected.contains(it.id) }.map { it.copy() })
        refreshHistoryFlags()
    }

    fun pasteSelected() {
        if (clipboard.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            val newIds = mutableSetOf<Long>()
            clipboard.forEach {
                val hasSecondPt = it.type in listOf("WALL", "DOOR", "WINDOW", "CONDUIT", "DIMENSION", "STAIRS")
                val pasted = it.copy(
                    id = 0,
                    isLocked = false,
                    x1 = it.x1 + 60f,
                    y1 = it.y1 + 60f,
                    x2 = if (hasSecondPt) it.x2 + 60f else it.x2,
                    y2 = if (hasSecondPt) it.y2 + 60f else it.y2
                )
                newIds.add(repository.insertElement(pasted))
            }
            if (newIds.isNotEmpty()) _selectedIds.value = newIds
        }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    // --- Layer Management ---
    fun createLayer(name: String) {
        if (name.isBlank() || _layerSettings.value.containsKey(name)) return
        val map = _layerSettings.value.toMutableMap()
        map[name] = LayerState(name)
        _layerSettings.value = map
    }

    fun deleteLayer(layerName: String) {
        if (!_layerSettings.value.containsKey(layerName) || _layerSettings.value.size <= 1) return
        val map = _layerSettings.value.toMutableMap()
        map.remove(layerName)
        _layerSettings.value = map
        val fallback = map.keys.firstOrNull() ?: "Architecture"
        if (activeLayer.value == layerName) activeLayer.value = fallback
        viewModelScope.launch {
            _elements.value.filter { it.layer == layerName }.forEach {
                repository.updateElement(it.copy(layer = fallback))
            }
        }
    }

    fun toggleLayerVisibility(layer: String) {
        val map = _layerSettings.value.toMutableMap()
        val current = map[layer] ?: LayerState(layer)
        map[layer] = current.copy(isVisible = !current.isVisible)
        _layerSettings.value = map
    }

    fun toggleLayerLock(layer: String) {
        val map = _layerSettings.value.toMutableMap()
        val current = map[layer] ?: LayerState(layer)
        map[layer] = current.copy(isLocked = !current.isLocked)
        _layerSettings.value = map
    }

    fun resetViewport() {
        zoom.value = 1f
        panX.value = 0f
        panY.value = 0f
    }
}
