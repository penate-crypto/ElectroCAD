package com.example.ui.cad

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.CadElement
import com.example.data.CadRepository
import com.example.data.Project
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Stack
import kotlin.math.abs
import kotlin.math.sqrt

class CadEditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: CadRepository

    // Flow collection jobs to prevent project crossover leaks
    private var projectJob: kotlinx.coroutines.Job? = null
    private var elementsJob: kotlinx.coroutines.Job? = null

    // Project State
    private val _currentProject = MutableStateFlow<Project?>(null)
    val currentProject: StateFlow<Project?> = _currentProject.asStateFlow()

    // Cad Elements
    private val _elements = MutableStateFlow<List<CadElement>>(emptyList())
    val elements: StateFlow<List<CadElement>> = _elements.asStateFlow()

    // Editor UI States
    val zoom = MutableStateFlow(1f)
    val panX = MutableStateFlow(0f)
    val panY = MutableStateFlow(0f)
    val showGrid = MutableStateFlow(true)
    val snapToGrid = MutableStateFlow(true)
    val gridSize = MutableStateFlow(40f) // grid cell size in pixels
    val showRulers = MutableStateFlow(true)
    
    // Coordinates
    val cursorX = MutableStateFlow(0f)
    val cursorY = MutableStateFlow(0f)

    // Layer Settings Map (Layer Name -> State)
    private val _layerSettings = MutableStateFlow<Map<String, LayerState>>(emptyMap())
    val layerSettings: StateFlow<Map<String, LayerState>> = _layerSettings.asStateFlow()

    // Selections
    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    // Drawing Tool State
    // "SELECT", "WALL", "DOOR", "WINDOW", "COLUMN", "ROOM_LABEL", "STAIRS", "TEXT", "DIMENSION", "SYMBOL", "CONDUIT"
    val activeTool = MutableStateFlow("SELECT")
    val selectedSymbolType = MutableStateFlow("LAMP") // Active symbol type for placing
    val selectedConduitType = MutableStateFlow("PVC") // Active conduit type

    // Active Layer
    val activeLayer = MutableStateFlow("Architecture")

    // Dark Mode Toggle
    val isDarkMode = MutableStateFlow(true)

    // Moving session state
    val isMovingMode = MutableStateFlow(false)
    private var originalElement: CadElement? = null

    // Undo/Redo Stacks
    private val undoStack = Stack<List<CadElement>>()
    private val redoStack = Stack<List<CadElement>>()

    // Clipboard
    private val clipboard = mutableListOf<CadElement>()

    init {
        val database = AppDatabase.getDatabase(application)
        repository = CadRepository(database)

        // Initialize default layers
        _layerSettings.value = mapOf(
            "Architecture" to LayerState("Architecture", color = "#90A4AE", thickness = 2f),
            "Conduit" to LayerState("Conduit", color = "#4CAF50", thickness = 2f),
            "Lighting" to LayerState("Lighting", color = "#FFEB3B", thickness = 2f),
            "Outlets" to LayerState("Outlets", color = "#03A9F4", thickness = 2f),
            "Switches" to LayerState("Switches", color = "#FFFF9800", thickness = 2f),
            "Text" to LayerState("Text", color = "#EEEEEE", thickness = 1.5f),
            "Dimensions" to LayerState("Dimensions", color = "#E0E0E0", thickness = 1f),
            "References" to LayerState("References", color = "#9C27B0", thickness = 1f)
        )
    }

    fun loadProject(projectId: Long) {
        // Cancel previous collection jobs to prevent project crossover leaks
        projectJob?.cancel()
        elementsJob?.cancel()

        // SYNCHRONOUSLY CLEAR STATE FIRST (prevents remnants of previous project)
        _currentProject.value = null
        _elements.value = emptyList()
        zoom.value = 1f
        panX.value = 0f
        panY.value = 0f
        _selectedIds.value = emptySet()
        activeTool.value = "SELECT"
        selectedSymbolType.value = "LAMP"
        selectedConduitType.value = "PVC"
        activeLayer.value = "Architecture"
        isMovingMode.value = false
        originalElement = null
        undoStack.clear()
        redoStack.clear()
        clipboard.clear()

        // Re-initialize default layers to make sure custom layers from previous project don't carry over
        _layerSettings.value = mapOf(
            "Architecture" to LayerState("Architecture", color = "#90A4AE", thickness = 2f),
            "Conduit" to LayerState("Conduit", color = "#4CAF50", thickness = 2f),
            "Lighting" to LayerState("Lighting", color = "#FFEB3B", thickness = 2f),
            "Outlets" to LayerState("Outlets", color = "#03A9F4", thickness = 2f),
            "Switches" to LayerState("Switches", color = "#FFFF9800", thickness = 2f),
            "Text" to LayerState("Text", color = "#EEEEEE", thickness = 1.5f),
            "Dimensions" to LayerState("Dimensions", color = "#E0E0E0", thickness = 1f),
            "References" to LayerState("References", color = "#9C27B0", thickness = 1f)
        )

        projectJob = viewModelScope.launch {
            repository.getProjectById(projectId).collectLatest { project ->
                _currentProject.value = project
            }
        }
        elementsJob = viewModelScope.launch {
            repository.getElementsForProject(projectId).collectLatest { elementList ->
                _elements.value = elementList
            }
        }
    }

    private fun saveHistoryState() {
        undoStack.push(_elements.value.map { it.copy() })
        redoStack.clear()
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            val previousState = undoStack.pop()
            redoStack.push(_elements.value.map { it.copy() })
            updateElementsInDb(previousState)
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            val nextState = redoStack.pop()
            undoStack.push(_elements.value.map { it.copy() })
            updateElementsInDb(nextState)
        }
    }

    private fun updateElementsInDb(targetList: List<CadElement>) {
        val projId = _currentProject.value?.id ?: return
        viewModelScope.launch {
            repository.deleteElementsByProjectId(projId)
            repository.insertElements(targetList.map { it.copy(id = 0) }) // insert as new items to refresh database
        }
    }

    // Canvas Tap & Element Selection
    fun handleCanvasTap(tapOffset: Offset) {
        if (isMovingMode.value) {
            saveMovingSession()
        }
        if (activeTool.value != "SELECT") {
            // If another tool is active, perform its action instead
            handleToolDrawingAction(tapOffset)
            return
        }

        // Search for element under tap
        val clickedElement = findElementAt(tapOffset)
        if (clickedElement != null) {
            _selectedIds.value = setOf(clickedElement.id)
        } else {
            _selectedIds.value = emptySet()
        }
    }

    private fun findElementAt(tap: Offset): CadElement? {
        val clickTolerance = (24f / zoom.value).coerceAtLeast(16f)
        var bestMatch: CadElement? = null
        var bestDist = Float.MAX_VALUE

        _elements.value.forEach { elem ->
            // Skip elements on invisible or locked layers
            val layerState = _layerSettings.value[elem.layer]
            if (layerState?.isVisible == false || layerState?.isLocked == true) return@forEach

            val dist = when (elem.type) {
                "SYMBOL", "ROOM_LABEL", "TEXT" -> {
                    val center = Offset(elem.x1, elem.y1)
                    (tap - center).getDistance()
                }
                "CONDUIT" -> {
                    val p1 = Offset(elem.x1, elem.y1)
                    val p2 = Offset(elem.x2, elem.y2)
                    val distSeg = distanceToSegment(tap, p1, p2)

                    // Calculate midpoint curve deflection (same as drawer) for curved conduit tap detection
                    val dx = p2.x - p1.x
                    val dy = p2.y - p1.y
                    val distLen = kotlin.math.sqrt(dx * dx + dy * dy)
                    val mid = if (distLen > 1f) {
                        val midX = (p1.x + p2.x) / 2f
                        val midY = (p1.y + p2.y) / 2f
                        val perpX = -dy / distLen
                        val perpY = dx / distLen
                        val deflection = distLen * 0.2f
                        val ctrlX = midX + perpX * deflection
                        val ctrlY = midY + perpY * deflection
                        Offset(0.25f * p1.x + 0.5f * ctrlX + 0.25f * p2.x, 0.25f * p1.y + 0.5f * ctrlY + 0.25f * p2.y)
                    } else {
                        Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
                    }
                    val distMid = (tap - mid).getDistance()
                    minOf(distSeg, distMid)
                }
                "WALL", "DOOR", "WINDOW", "DIMENSION", "STAIRS", "COLUMN" -> {
                    val p1 = Offset(elem.x1, elem.y1)
                    val p2 = Offset(elem.x2, elem.y2)
                    distanceToSegment(tap, p1, p2)
                }
                else -> Float.MAX_VALUE
            }

            if (dist < clickTolerance && dist < bestDist) {
                bestDist = dist
                bestMatch = elem
            }
        }
        return bestMatch
    }

    private fun distanceToSegment(p: Offset, a: Offset, b: Offset): Float {
        val l2 = (b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y)
        if (l2 == 0f) return (p - a).getDistance()
        var t = ((p.x - a.x) * (b.x - a.x) + (p.y - a.y) * (b.y - a.y)) / l2
        t = t.coerceIn(0f, 1f)
        val projection = a + (b - a) * t
        return (p - projection).getDistance()
    }

    // DRAWING ACTIONS
    private fun handleToolDrawingAction(tapOffset: Offset) {
        val projId = _currentProject.value?.id ?: return
        var snappedPoint = tapOffset
        if (snapToGrid.value) {
            snappedPoint = snapPoint(tapOffset)
        }

        saveHistoryState()

        viewModelScope.launch {
            when (activeTool.value) {
                "SYMBOL" -> {
                    val newSymbol = CadElement(
                        projectId = projId,
                        layer = activeLayer.value,
                        type = "SYMBOL",
                        x1 = snappedPoint.x,
                        y1 = snappedPoint.y,
                        symbolType = selectedSymbolType.value,
                        scale = 1f
                    )
                    val newId = repository.insertElement(newSymbol)
                    _selectedIds.value = setOf(newId)
                    activeTool.value = "SELECT" // back to select
                }
                "ROOM_LABEL" -> {
                    val newLabel = CadElement(
                        projectId = projId,
                        layer = activeLayer.value,
                        type = "ROOM_LABEL",
                        x1 = snappedPoint.x,
                        y1 = snappedPoint.y,
                        name = "Habitación"
                    )
                    val newId = repository.insertElement(newLabel)
                    _selectedIds.value = setOf(newId)
                    activeTool.value = "SELECT"
                }
            }
        }
    }

    fun snapPoint(p: Offset): Offset {
        val size = gridSize.value
        val snappedX = Math.round(p.x / size) * size
        val snappedY = Math.round(p.y / size) * size
        return Offset(snappedX, snappedY)
    }

    // Draw Line Segments (WALL, DOOR, WINDOW, COLUMN, STAIRS, CONDUIT, DIMENSION)
    fun addLineSegment(p1: Offset, p2: Offset, type: String) {
        val projId = _currentProject.value?.id ?: return
        var sp1 = p1
        var sp2 = p2
        if (snapToGrid.value) {
            sp1 = snapPoint(p1)
            sp2 = snapPoint(p2)
        }

        saveHistoryState()

        viewModelScope.launch {
            val element = CadElement(
                projectId = projId,
                layer = activeLayer.value,
                type = type,
                x1 = sp1.x,
                y1 = sp1.y,
                x2 = sp2.x,
                y2 = sp2.y,
                symbolType = if (type == "CONDUIT") selectedConduitType.value else ""
            )
            repository.insertElement(element)
        }
    }

    // PROPERTIES SIDEBAR MODIFY
    fun updateSelectedElementProperty(element: CadElement) {
        saveHistoryState()
        viewModelScope.launch {
            repository.updateElement(element)
        }
    }

    fun startDragging() {
        saveHistoryState()
        val selected = _selectedIds.value
        if (selected.isNotEmpty() && !isMovingMode.value) {
            val elem = _elements.value.find { selected.contains(it.id) }
            if (elem != null) {
                originalElement = elem.copy()
                isMovingMode.value = true
            }
        }
    }

    fun startMovingSession(element: CadElement) {
        if (isMovingMode.value) return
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
            viewModelScope.launch {
                repository.updateElement(orig)
            }
        }
        isMovingMode.value = false
        originalElement = null
    }

    fun moveSelectedElements(dx: Float, dy: Float) {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        viewModelScope.launch {
            _elements.value.filter { selected.contains(it.id) }.forEach {
                val updated = it.copy(
                    x1 = it.x1 + dx,
                    y1 = it.y1 + dy,
                    x2 = if (it.x2 != 0f || it.y2 != 0f) it.x2 + dx else 0f,
                    y2 = if (it.x2 != 0f || it.y2 != 0f) it.y2 + dy else 0f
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
            _elements.value.filter { selected.contains(it.id) }.forEach {
                val snappedP1 = snapPoint(Offset(it.x1, it.y1))
                val snappedP2 = if (it.x2 != 0f || it.y2 != 0f) snapPoint(Offset(it.x2, it.y2)) else Offset.Zero
                val updated = it.copy(
                    x1 = snappedP1.x,
                    y1 = snappedP1.y,
                    x2 = if (snappedP2 != Offset.Zero) snappedP2.x else 0f,
                    y2 = if (snappedP2 != Offset.Zero) snappedP2.y else 0f
                )
                repository.updateElement(updated)
            }
        }
    }

    fun deleteSelected() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            val listToDelete = _elements.value.filter { selected.contains(it.id) }
            repository.deleteElements(listToDelete)
            _selectedIds.value = emptySet()
        }
    }

    fun duplicateSelected() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            val duplicates = _elements.value.filter { selected.contains(it.id) }.map {
                it.copy(
                    id = 0,
                    x1 = it.x1 + 40f,
                    y1 = it.y1 + 40f,
                    x2 = if (it.x2 != 0f) it.x2 + 40f else 0f,
                    y2 = if (it.y2 != 0f) it.y2 + 40f else 0f
                )
            }
            duplicates.forEach {
                repository.insertElement(it)
            }
        }
    }

    fun rotateSelected(degrees: Float) {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            _elements.value.filter { selected.contains(it.id) }.forEach {
                val updated = it.copy(rotation = (it.rotation + degrees) % 360f)
                repository.updateElement(updated)
            }
        }
    }

    fun scaleSelected(factor: Float) {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            _elements.value.filter { selected.contains(it.id) }.forEach {
                val updated = it.copy(scale = (it.scale * factor).coerceIn(0.1f, 5f))
                repository.updateElement(updated)
            }
        }
    }

    fun flipHorizontalSelected() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            _elements.value.filter { selected.contains(it.id) }.forEach {
                // If it's a line/wall, swap start & end x or invert them about their midpoint
                val updated = if (it.x2 != 0f) {
                    it.copy(x1 = it.x2, x2 = it.x1)
                } else {
                    it.copy(rotation = (180f - it.rotation) % 360f)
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
            _elements.value.filter { selected.contains(it.id) }.forEach {
                val updated = if (it.y2 != 0f) {
                    it.copy(y1 = it.y2, y2 = it.y1)
                } else {
                    it.copy(rotation = (-it.rotation) % 360f)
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
                val updated = it.copy(isLocked = !it.isLocked)
                repository.updateElement(updated)
            }
        }
    }

    // Send to Front / Send to Back (We reorder their positions/IDs or represent stack order)
    fun bringSelectionToFront() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            // Delete and re-insert elements so they are stacked last (on top in DB)
            val items = _elements.value.filter { selected.contains(it.id) }
            repository.deleteElements(items)
            repository.insertElements(items.map { it.copy(id = 0) })
        }
    }

    fun sendSelectionToBack() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            val items = _elements.value.filter { selected.contains(it.id) }
            val remaining = _elements.value.filter { !selected.contains(it.id) }
            repository.deleteElementsByProjectId(_currentProject.value!!.id)
            repository.insertElements(items.map { it.copy(id = 0) })
            repository.insertElements(remaining.map { it.copy(id = 0) })
        }
    }

    // COPY PASTE
    fun copySelected() {
        val selected = _selectedIds.value
        if (selected.isEmpty()) return
        clipboard.clear()
        clipboard.addAll(_elements.value.filter { selected.contains(it.id) }.map { it.copy() })
    }

    fun pasteSelected() {
        if (clipboard.isEmpty()) return
        saveHistoryState()
        viewModelScope.launch {
            clipboard.forEach {
                val pasted = it.copy(
                    id = 0,
                    x1 = it.x1 + 60f,
                    y1 = it.y1 + 60f,
                    x2 = if (it.x2 != 0f) it.x2 + 60f else 0f,
                    y2 = if (it.y2 != 0f) it.y2 + 60f else 0f
                )
                repository.insertElement(pasted)
            }
        }
    }

    // LAYERS MANAGEMENT
    fun createLayer(name: String) {
        if (name.isBlank() || _layerSettings.value.containsKey(name)) return
        val map = _layerSettings.value.toMutableMap()
        map[name] = LayerState(name)
        _layerSettings.value = map
    }

    fun deleteLayer(layerName: String) {
        if (!_layerSettings.value.containsKey(layerName)) return
        val map = _layerSettings.value.toMutableMap()
        map.remove(layerName)
        _layerSettings.value = map

        if (activeLayer.value == layerName) {
            activeLayer.value = map.keys.firstOrNull() ?: "Architecture"
        }

        val fallback = map.keys.firstOrNull() ?: "Architecture"
        viewModelScope.launch {
            _elements.value.filter { it.layer == layerName }.forEach {
                repository.updateElement(it.copy(layer = fallback))
            }
        }
    }

    fun renameLayer(oldName: String, newName: String) {
        if (newName.isBlank() || oldName == newName) return
        val map = _layerSettings.value.toMutableMap()
        val current = map[oldName] ?: return
        map.remove(oldName)
        map[newName] = current.copy(name = newName)
        _layerSettings.value = map

        if (activeLayer.value == oldName) {
            activeLayer.value = newName
        }

        viewModelScope.launch {
            _elements.value.filter { it.layer == oldName }.forEach {
                repository.updateElement(it.copy(layer = newName))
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

    fun updateLayerColor(layer: String, colorHex: String) {
        val map = _layerSettings.value.toMutableMap()
        val current = map[layer] ?: LayerState(layer)
        map[layer] = current.copy(color = colorHex)
        _layerSettings.value = map
    }

    fun updateLayerThickness(layer: String, thickness: Float) {
        val map = _layerSettings.value.toMutableMap()
        val current = map[layer] ?: LayerState(layer)
        map[layer] = current.copy(thickness = thickness)
        _layerSettings.value = map
    }
}
