package com.example.ui.budget

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.ui.cad.CadCanvasDrawer
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class BudgetAndMaterialsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = CadRepository(AppDatabase.getDatabase(application))

    private val _currentProjectId = MutableStateFlow<Long?>(null)
    val currentProjectId: StateFlow<Long?> = _currentProjectId

    val project = _currentProjectId.flatMapLatest { id ->
        if (id != null) repository.getProjectById(id) else flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val budgetConfig = _currentProjectId.flatMapLatest { id ->
        if (id != null) {
            repository.getBudgetConfig(id).map { config ->
                config ?: ProjectBudgetConfig(projectId = id)
            }
        } else flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val projectMaterials = _currentProjectId.flatMapLatest { id ->
        if (id != null) repository.getMaterialsForProject(id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projectLabor = _currentProjectId.flatMapLatest { id ->
        if (id != null) repository.getLaborForProject(id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val globalCatalog = repository.getMaterialCatalog()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val globalLaborRates = repository.getLaborRates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.checkAndSeedCatalog()
        }
    }

    fun loadProject(projectId: Long) {
        _currentProjectId.value = projectId
        viewModelScope.launch {
            repository.checkAndSeedCatalog()
            // Check if we already have materials. If not, auto-generate them!
            repository.getMaterialsForProject(projectId).firstOrNull()?.let {
                if (it.isEmpty()) {
                    analyzeAndGenerateBudget()
                }
            }
        }
    }

    // Budget Calculations
    val materialsSubtotal = projectMaterials.map { materials ->
        materials.sumOf { it.quantity * it.priceUnit }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val laborSubtotal = projectLabor.map { labor ->
        labor.sumOf { it.quantity * it.rateUnit }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    fun updateBudgetConfig(config: ProjectBudgetConfig) {
        viewModelScope.launch {
            repository.insertBudgetConfig(config)
        }
    }

    // Project Materials CRUD
    fun addProjectMaterial(material: ProjectMaterial) {
        viewModelScope.launch {
            repository.insertProjectMaterial(material)
        }
    }

    fun updateProjectMaterial(material: ProjectMaterial) {
        viewModelScope.launch {
            if (material.id == 0L) {
                repository.insertProjectMaterial(material)
            } else {
                repository.updateProjectMaterial(material)
            }
        }
    }

    fun deleteProjectMaterial(material: ProjectMaterial) {
        viewModelScope.launch {
            if (material.id != 0L) {
                repository.deleteProjectMaterial(material)
            }
        }
    }

    // Project Labor CRUD
    fun addProjectLabor(labor: ProjectLabor) {
        viewModelScope.launch {
            repository.insertProjectLabor(labor)
        }
    }

    fun updateProjectLabor(labor: ProjectLabor) {
        viewModelScope.launch {
            if (labor.id == 0L) {
                repository.insertProjectLabor(labor)
            } else {
                repository.updateProjectLabor(labor)
            }
        }
    }

    fun deleteProjectLabor(labor: ProjectLabor) {
        viewModelScope.launch {
            if (labor.id != 0L) {
                repository.deleteProjectLabor(labor)
            }
        }
    }

    // Global Catalog CRUD
    fun addCatalogItem(item: MaterialCatalogItem) {
        viewModelScope.launch {
            val existing = globalCatalog.value.firstOrNull { it.code.trim().equals(item.code.trim(), ignoreCase = true) }
            if (existing != null) {
                repository.updateCatalogItem(item.copy(id = existing.id))
            } else {
                repository.insertCatalogItem(item)
            }
        }
    }

    fun updateCatalogItem(item: MaterialCatalogItem) {
        viewModelScope.launch {
            repository.updateCatalogItem(item)
        }
    }

    fun deleteCatalogItem(item: MaterialCatalogItem) {
        viewModelScope.launch {
            repository.deleteCatalogItem(item)
        }
    }

    // Global Labor CRUD
    fun addLaborRate(item: LaborRateItem) {
        viewModelScope.launch {
            val existing = globalLaborRates.value.firstOrNull { it.code.trim().equals(item.code.trim(), ignoreCase = true) }
            if (existing != null) {
                repository.updateLaborRate(item.copy(id = existing.id))
            } else {
                repository.insertLaborRate(item)
            }
        }
    }

    fun updateLaborRate(item: LaborRateItem) {
        viewModelScope.launch {
            repository.updateLaborRate(item)
        }
    }

    fun deleteLaborRate(item: LaborRateItem) {
        viewModelScope.launch {
            repository.deleteLaborRate(item)
        }
    }

    fun runCatalogAudit(onComplete: (Int) -> Unit) {
        viewModelScope.launch {
            val count = repository.auditAndDeduplicateCatalog()
            onComplete(count)
        }
    }

    // Core takeoff calculation engine
    fun analyzeAndGenerateBudget() {
        val projectId = _currentProjectId.value ?: return
        viewModelScope.launch {
            val proj = repository.getProjectById(projectId).firstOrNull() ?: return@launch
            val elements = repository.getElementsForProject(projectId).firstOrNull() ?: emptyList()
            val circuits = repository.getCircuitsForProject(projectId).firstOrNull() ?: emptyList()
            val config = repository.getBudgetConfig(projectId).firstOrNull() ?: ProjectBudgetConfig(projectId = projectId)
            val catalog = repository.getMaterialCatalog().firstOrNull() ?: emptyList()
            val rates = repository.getLaborRates().firstOrNull() ?: emptyList()

            // Map of standard prices / rates from global catalogs
            val standardPrices = catalog.associate { it.code to it.price }
            val standardRates = rates.associate { it.code to it.rate }

            // Step 1: Save current custom prices of auto-generated items to avoid wiping them
            val currentMaterials = repository.getMaterialsForProject(projectId).firstOrNull() ?: emptyList()
            val currentLabor = repository.getLaborForProject(projectId).firstOrNull() ?: emptyList()

            val customPricesMap = currentMaterials.filter { it.isAutoGenerated }.associate { it.code to it.priceUnit }
            val customRatesMap = currentLabor.filter { it.isAutoGenerated }.associate { it.code to it.rateUnit }

            // Clear current auto-generated lists
            repository.deleteMaterialsByProjectId(projectId)
            repository.deleteLaborByProjectId(projectId)

            // Re-insert manual (user added) items so they remain intact
            val manualMaterials = currentMaterials.filter { !it.isAutoGenerated }
            val manualLabor = currentLabor.filter { !it.isAutoGenerated }
            repository.insertProjectMaterials(manualMaterials)
            repository.insertProjectLabors(manualLabor)

            // Dynamic takeoff states
            val generatedMaterials = mutableListOf<ProjectMaterial>()
            val generatedLabor = mutableListOf<ProjectLabor>()

            // Scale calculations
            val scaleRatio = CadCanvasDrawer.parseScaleRatio(proj.scale)
            val wasteMultiplier = 1.0 + (config.wastePercent / 100.0)

            // --- 1. CONDUITS (Canalización) ---
            val conduits = elements.filter { it.type == "CONDUIT" }
            var totalPvcMeters = 0.0
            var totalEmtMeters = 0.0
            var totalFlexMeters = 0.0

            // Group conduits by type (tag) and size (description)
            val conduitGroups = conduits.groupBy {
                val t = if (it.tag.isNotEmpty()) it.tag.uppercase() else "PVC"
                val s = if (it.description.isNotEmpty()) it.description else "1/2\""
                Pair(t, s)
            }

            conduitGroups.forEach { (typeAndSize, list) ->
                val (rawType, rawSize) = typeAndSize
                var lengthPx = 0.0
                list.forEach { elem ->
                    val dx = elem.x2 - elem.x1
                    val dy = elem.y2 - elem.y1
                    lengthPx += sqrt((dx * dx + dy * dy).toDouble()) * 1.05
                }

                val physicalLength = (lengthPx / (100.0 * scaleRatio)) * wasteMultiplier
                
                // Classify meters
                if (rawType.contains("EMT")) {
                    totalEmtMeters += physicalLength
                } else if (rawType.contains("PVC")) {
                    totalPvcMeters += physicalLength
                } else {
                    totalFlexMeters += physicalLength
                }

                // Map to catalog material
                val code = when {
                    rawType.contains("EMT") && rawSize.contains("1/2") -> "T-EMT-12"
                    rawType.contains("EMT") && rawSize.contains("3/4") -> "T-EMT-34"
                    rawType.contains("EMT") && rawSize.contains("1") -> "T-EMT-10"
                    rawType.contains("TEC") -> "T-TEC-12"
                    rawType.contains("POL") -> "T-POL-12"
                    rawSize.contains("1/2") -> "T-PVC-12"
                    rawSize.contains("3/4") -> "T-PVC-34"
                    rawSize.contains("1") -> "T-PVC-10"
                    else -> "T-PVC-12"
                }

                val catalogItem = catalog.firstOrNull { it.code == code }
                if (catalogItem != null) {
                    val finalQty = if (catalogItem.unit == "u") {
                        // Sold in 3m sections
                        Math.ceil(physicalLength / 3.0)
                    } else {
                        physicalLength
                    }

                    val finalPrice = customPricesMap[code] ?: standardPrices[code] ?: catalogItem.price
                    generatedMaterials.add(
                        ProjectMaterial(
                            projectId = projectId,
                            code = code,
                            description = catalogItem.name,
                            category = "Canalización",
                            unit = catalogItem.unit,
                            quantity = finalQty,
                            priceUnit = finalPrice,
                            isAutoGenerated = true
                        )
                    )
                }
            }

            // Estimate accessories (Standard electrician takeoff rules)
            val totalConduitMeters = totalPvcMeters + totalEmtMeters + totalFlexMeters
            if (totalConduitMeters > 0) {
                // Connectors (roughly 2 per conduit pipe segment / run)
                val pvcConnectorsQty = Math.ceil(totalPvcMeters / 1.5)
                val emtConnectorsQty = Math.ceil(totalEmtMeters / 1.5)
                
                if (pvcConnectorsQty > 0) {
                    val code = "CON-PVC-12"
                    catalog.firstOrNull { it.code == code }?.let { item ->
                        val finalPrice = customPricesMap[code] ?: standardPrices[code] ?: item.price
                        generatedMaterials.add(ProjectMaterial(projectId, code, item.name, "Canalización", item.unit, pvcConnectorsQty, finalPrice, true))
                    }
                }
                if (emtConnectorsQty > 0) {
                    val code = "CON-EMT-12"
                    catalog.firstOrNull { it.code == code }?.let { item ->
                        val finalPrice = customPricesMap[code] ?: standardPrices[code] ?: item.price
                        generatedMaterials.add(ProjectMaterial(projectId, code, item.name, "Canalización", item.unit, emtConnectorsQty, finalPrice, true))
                    }
                }

                // Straps/Abrazaderas (roughly 1.5 per meter)
                val strapsQty = Math.ceil(totalConduitMeters * 1.5)
                val strapCode = "ABR-MET-12"
                catalog.firstOrNull { it.code == strapCode }?.let { item ->
                    val finalPrice = customPricesMap[strapCode] ?: standardPrices[strapCode] ?: item.price
                    generatedMaterials.add(ProjectMaterial(projectId, strapCode, item.name, "Canalización", item.unit, strapsQty, finalPrice, true))
                }
            }


            // --- 2. CONDUCTORS (Conductores) ---
            // Sum wire lengths inside conduits
            val wireLengths = mutableMapOf<Pair<String, String>, Double>() // Pair(Gauge, Color) -> Length in meters
            conduits.forEach { elem ->
                val dx = elem.x2 - elem.x1
                val dy = elem.y2 - elem.y1
                val lenPx = sqrt((dx * dx + dy * dy).toDouble()) * 1.05
                val lengthM = (lenPx / (100.0 * scaleRatio)) * wasteMultiplier

                val cablesRaw = elem.conduitCables.split(";").filter { it.isNotBlank() }
                cablesRaw.forEach { cableStr ->
                    val parts = cableStr.split("|")
                    val gauge = if (parts.size >= 2) parts[1] else "12"
                    val color = if (parts.size >= 3) parts[2] else "Negro"
                    val key = Pair(gauge, color)
                    wireLengths[key] = (wireLengths[key] ?: 0.0) + lengthM
                }
            }

            var totalSmallWireMeters = 0.0
            var totalLargeWireMeters = 0.0

            wireLengths.forEach { (gaugeColor, physicalLength) ->
                val (gauge, color) = gaugeColor
                val isLarge = try {
                    val gInt = gauge.toInt()
                    gInt <= 8
                } catch (e: Exception) {
                    gauge.contains("/") // e.g. 1/0, 2/0 are large
                }

                if (isLarge) {
                    totalLargeWireMeters += physicalLength
                } else {
                    totalSmallWireMeters += physicalLength
                }

                // Map to conductor catalog code
                val cleanColor = when {
                    color.lowercase().contains("blanco") -> "WHT"
                    color.lowercase().contains("verde") -> "GRN"
                    color.lowercase().contains("rojo") -> "RED"
                    else -> "BLK"
                }
                
                val code = when {
                    gauge.contains("14") -> "W-14-$cleanColor"
                    gauge.contains("10") -> "W-10-$cleanColor"
                    gauge.contains("8") -> "W-8-BLK"
                    gauge.contains("6") -> "W-6-BLK"
                    else -> "W-12-$cleanColor" // Default #12 AWG
                }

                val catalogItem = catalog.firstOrNull { it.code == code }
                if (catalogItem != null) {
                    val finalPrice = customPricesMap[code] ?: standardPrices[code] ?: catalogItem.price
                    generatedMaterials.add(
                        ProjectMaterial(
                            projectId = projectId,
                            code = code,
                            description = catalogItem.name,
                            category = "Conductores",
                            unit = catalogItem.unit,
                            quantity = physicalLength,
                            priceUnit = finalPrice,
                            isAutoGenerated = true
                        )
                    )
                }
            }


            // --- 3. DEVICES (Dispositivos) ---
            val symbols = elements.filter { it.type == "SYMBOL" }
            val symbolCounts = symbols.groupingBy { it.symbolType }.eachCount()

            var rectBoxesQty = 0
            var octBoxesQty = 0

            symbolCounts.forEach { (symType, count) ->
                val code = when (symType) {
                    "LAMP" -> { octBoxesQty += count; "DEV-LAMP-SOC" }
                    "LED_LAMP" -> { octBoxesQty += count; "DEV-LAMP-LED" }
                    "REFLECTOR" -> { octBoxesQty += count; "DEV-LAMP-REF" }
                    "EMERGENCY_LAMP" -> { octBoxesQty += count; "DEV-LAMP-EMG" }
                    "CEILING_FAN" -> { octBoxesQty += count; "DEV-FAN-CEIL" }
                    "WALL_FAN" -> { octBoxesQty += count; "DEV-FAN-CEIL" }
                    "SWITCH_SIMPLE" -> { rectBoxesQty += count; "DEV-SW-S" }
                    "SWITCH_DOUBLE" -> { rectBoxesQty += count; "DEV-SW-D" }
                    "SWITCH_TRIPLE" -> { rectBoxesQty += count; "DEV-SW-T" }
                    "SWITCH_3WAY" -> { rectBoxesQty += count; "DEV-SW-3W" }
                    "OUTLET_SIMPLE" -> { rectBoxesQty += count; "DEV-OUT-D" }
                    "OUTLET_DOUBLE" -> { rectBoxesQty += count; "DEV-OUT-D" }
                    "OUTLET_GFCI" -> { rectBoxesQty += count; "DEV-OUT-GFCI" }
                    "OUTLET_240V" -> { rectBoxesQty += count; "DEV-OUT-240" }
                    "OUTLET_FLOOR" -> "DEV-OUT-FLR"
                    "OUTLET_EXTERIOR" -> { rectBoxesQty += count; "DEV-OUT-WP" }
                    "BELL" -> "DEV-BELL"
                    "MOTION_SENSOR" -> "DEV-SEN-PIR"
                    "PHOTOCELL" -> "DEV-PHO-CELL"
                    "SMOKE_DETECTOR" -> "DEV-DET-SMK"
                    else -> ""
                }

                if (code.isNotEmpty()) {
                    catalog.firstOrNull { it.code == code }?.let { item ->
                        val finalPrice = customPricesMap[code] ?: standardPrices[code] ?: item.price
                        generatedMaterials.add(
                            ProjectMaterial(
                                projectId = projectId,
                                code = code,
                                description = item.name,
                                category = "Dispositivos",
                                unit = item.unit,
                                quantity = count.toDouble(),
                                priceUnit = finalPrice,
                                isAutoGenerated = true
                            )
                        )
                    }

                    // Add wall plates for switches/outlets
                    if (code.contains("DEV-SW-") || code.contains("DEV-OUT-")) {
                        val plateCode = "DEV-PLATE-1"
                        catalog.firstOrNull { it.code == plateCode }?.let { plateItem ->
                            val finalPrice = customPricesMap[plateCode] ?: standardPrices[plateCode] ?: plateItem.price
                            // Group plates
                            val existingIndex = generatedMaterials.indexOfFirst { it.code == plateCode }
                            if (existingIndex != -1) {
                                val old = generatedMaterials[existingIndex]
                                generatedMaterials[existingIndex] = old.copy(quantity = old.quantity + count)
                            } else {
                                generatedMaterials.add(
                                    ProjectMaterial(
                                        projectId = projectId,
                                        code = plateCode,
                                        description = plateItem.name,
                                        category = "Dispositivos",
                                        unit = plateItem.unit,
                                        quantity = count.toDouble(),
                                        priceUnit = finalPrice,
                                        isAutoGenerated = true
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Insert auto-detected rectangular / octagonal outlet boxes
            if (rectBoxesQty > 0) {
                val code = "C-REC-PVC"
                catalog.firstOrNull { it.code == code }?.let { item ->
                    val finalPrice = customPricesMap[code] ?: standardPrices[code] ?: item.price
                    generatedMaterials.add(ProjectMaterial(projectId, code, item.name, "Canalización", item.unit, rectBoxesQty.toDouble(), finalPrice, true))
                }
            }
            if (octBoxesQty > 0) {
                val code = "C-OCT-PVC"
                catalog.firstOrNull { it.code == code }?.let { item ->
                    val finalPrice = customPricesMap[code] ?: standardPrices[code] ?: item.price
                    generatedMaterials.add(ProjectMaterial(projectId, code, item.name, "Canalización", item.unit, octBoxesQty.toDouble(), finalPrice, true))
                }
            }


            // --- 4. DISTRIBUTION & BREAKERS (from Load Schedule) ---
            var hasMainPanel = symbols.any { it.symbolType == "MAIN_PANEL" }
            var hasMeter = symbols.any { it.symbolType == "METER" }

            if (circuits.isNotEmpty() || hasMainPanel) {
                // Determine panel size (12 or 24 spaces)
                val totalSpaces = circuits.sumOf { it.spacesOccupied }
                val panelCode = if (totalSpaces > 12) "P-TAB-24" else "P-TAB-12"
                
                catalog.firstOrNull { it.code == panelCode }?.let { item ->
                    val finalPrice = customPricesMap[panelCode] ?: standardPrices[panelCode] ?: item.price
                    generatedMaterials.add(ProjectMaterial(projectId, panelCode, item.name, "Distribución", item.unit, 1.0, finalPrice, true))
                }

                // Count breakers
                val breakerCounts = mutableMapOf<String, Int>()
                circuits.forEach { circuit ->
                    val size = circuit.breakerSize.lowercase()
                    val bCode = when {
                        size.contains("1x15") -> "P-BRK-115"
                        size.contains("1x20") -> "P-BRK-120"
                        size.contains("2x30") -> "P-BRK-230"
                        size.contains("2x40") -> "P-BRK-240"
                        else -> "P-BRK-120" // default 1P 20A
                    }
                    breakerCounts[bCode] = (breakerCounts[bCode] ?: 0) + 1
                }

                breakerCounts.forEach { (bCode, count) ->
                    catalog.firstOrNull { it.code == bCode }?.let { item ->
                        val finalPrice = customPricesMap[bCode] ?: standardPrices[bCode] ?: item.price
                        generatedMaterials.add(ProjectMaterial(projectId, bCode, item.name, "Distribución", item.unit, count.toDouble(), finalPrice, true))
                    }
                }

                // Add standard Ground rod system
                val rodCode = "P-EARTH-ROD"
                catalog.firstOrNull { it.code == rodCode }?.let { item ->
                    val finalPrice = customPricesMap[rodCode] ?: standardPrices[rodCode] ?: item.price
                    generatedMaterials.add(ProjectMaterial(projectId, rodCode, item.name, "Distribución", item.unit, 1.0, finalPrice, true))
                }
                val conCode = "P-EARTH-CON"
                catalog.firstOrNull { it.code == conCode }?.let { item ->
                    val finalPrice = customPricesMap[conCode] ?: standardPrices[conCode] ?: item.price
                    generatedMaterials.add(ProjectMaterial(projectId, conCode, item.name, "Distribución", item.unit, 1.0, finalPrice, true))
                }
            }

            if (hasMeter) {
                val code = "P-MET-1P"
                catalog.firstOrNull { it.code == code }?.let { item ->
                    val finalPrice = customPricesMap[code] ?: standardPrices[code] ?: item.price
                    generatedMaterials.add(ProjectMaterial(projectId, code, item.name, "Distribución", item.unit, 1.0, finalPrice, true))
                }
            }


            // --- 5. AUTOMATIC ELECTRICAL LABOR ESTIMATE (Mano de Obra) ---
            // Helper function to find rate and insert ProjectLabor
            fun addLabor(code: String, qty: Double, category: String) {
                if (qty <= 0) return
                rates.firstOrNull { it.code == code }?.let { item ->
                    val finalRate = customRatesMap[code] ?: standardRates[code] ?: item.rate
                    generatedLabor.add(
                        ProjectLabor(
                            projectId = projectId,
                            code = code,
                            description = item.description,
                            category = category,
                            unit = item.unit,
                            quantity = qty,
                            rateUnit = finalRate,
                            isAutoGenerated = true
                        )
                    )
                }
            }

            // A. Canalización (Tuberías y Cajas)
            addLabor("L-CAN-PVC", totalPvcMeters, "Canalización")
            addLabor("L-CAN-EMTA", totalEmtMeters, "Canalización")
            addLabor("L-CAN-TEC", totalFlexMeters, "Canalización")
            addLabor("L-CAN-BXREC", rectBoxesQty.toDouble(), "Canalización")
            addLabor("L-CAN-BXOCT", octBoxesQty.toDouble(), "Canalización")

            // B. Prolongación de Líneas (Tendido de Conductores)
            if (totalSmallWireMeters > 0) {
                val qty120 = Math.max(1.0, totalSmallWireMeters / 3.0)
                addLabor("L-LINE-120", qty120, "Prolongación de Líneas")
            }
            if (totalLargeWireMeters > 0) {
                val qty240 = Math.max(1.0, totalLargeWireMeters / 3.0)
                addLabor("L-LINE-240", qty240, "Prolongación de Líneas")
            }

            // C. Circuitos (Puntos / Dispositivos)
            // Tomacorrientes e interruptores estándar
            val stdDevices = symbolCounts.filterKeys { 
                it.contains("SWITCH") || it == "OUTLET_SIMPLE" || it == "OUTLET_DOUBLE" || it == "OUTLET_EXTERIOR"
            }.values.sum()
            addLabor("L-CIRC-OUT", stdDevices.toDouble(), "Circuitos")

            // Tomacorrientes especiales (240V / GFCI)
            val outlet240 = symbolCounts.getOrDefault("OUTLET_240V", 0)
            addLabor("L-CIRC-240", outlet240.toDouble(), "Circuitos")

            // Puntos de carga específicos
            val acPoints = symbolCounts.filterKeys { it.contains("AC") || it.contains("AIR") }.values.sum()
            addLabor("L-CIRC-AC", acPoints.toDouble(), "Circuitos")

            val kitchenPoints = symbolCounts.filterKeys { it.contains("KITCHEN") || it.contains("STOVE") }.values.sum()
            addLabor("L-CIRC-COC", kitchenPoints.toDouble(), "Circuitos")

            val pumpPoints = symbolCounts.filterKeys { it.contains("PUMP") || it.contains("BOMBA") }.values.sum()
            addLabor("L-CIRC-BOM", pumpPoints.toDouble(), "Circuitos")

            val gatePoints = symbolCounts.filterKeys { it.contains("GATE") || it.contains("PORTON") }.values.sum()
            addLabor("L-CIRC-POR", gatePoints.toDouble(), "Circuitos")

            // D. Iluminación
            val stdLamps = symbolCounts.filterKeys { it == "LAMP" || it == "LED_LAMP" }.values.sum()
            addLabor("L-CIRC-LUM", stdLamps.toDouble(), "Iluminación")

            val ceilFans = symbolCounts.filterKeys { it == "CEILING_FAN" || it == "WALL_FAN" }.values.sum()
            addLabor("L-ILU-FAN", ceilFans.toDouble(), "Iluminación")

            val motionSensors = symbolCounts.getOrDefault("MOTION_SENSOR", 0)
            addLabor("L-ILU-SEN", motionSensors.toDouble(), "Iluminación")

            val photocells = symbolCounts.getOrDefault("PHOTOCELL", 0)
            addLabor("L-ILU-FOT", photocells.toDouble(), "Iluminación")

            val reflectors = symbolCounts.filterKeys { it == "REFLECTOR" || it == "EMERGENCY_LAMP" }.values.sum()
            addLabor("L-ILU-REF", reflectors.toDouble(), "Iluminación")

            // E. Sistemas Especiales
            val bells = symbolCounts.getOrDefault("BELL", 0)
            addLabor("L-ESP-TIMB", bells.toDouble(), "Sistemas Especiales")

            // F. Tableros y Breakers
            if (hasMainPanel || circuits.isNotEmpty()) {
                val totalSpaces = circuits.sumOf { it.spacesOccupied }
                val panelCode = when {
                    totalSpaces <= 4 -> "L-TAB-4"
                    totalSpaces <= 6 -> "L-TAB-6"
                    totalSpaces <= 8 -> "L-TAB-8"
                    else -> "L-TAB-12"
                }
                addLabor(panelCode, 1.0, "Tableros y Subtableros")

                // Breakers
                var simpleBreakers = 0
                var bipolarBreakers = 0
                circuits.forEach { circuit ->
                    if (circuit.breakerSize.lowercase().contains("2x")) {
                        bipolarBreakers++
                    } else {
                        simpleBreakers++
                    }
                }
                addLabor("L-BRK-S", simpleBreakers.toDouble(), "Tableros y Subtableros")
                addLabor("L-BRK-B", bipolarBreakers.toDouble(), "Tableros y Subtableros")
            }

            // G. Sistema de Puesta a Tierra
            addLabor("L-SPAT-1", 1.0, "Puesta a Tierra")

            // H. Acometida Eléctrica
            if (hasMeter) {
                addLabor("L-ACOM-120", 1.0, "Acometidas")
                addLabor("L-ACOM-BASE", 1.0, "Acometidas")
            }

            // I. Complementos (Servicios Profesionales de Diseño y Presupuesto)
            addLabor("L-COMP-PRES", 1.0, "Complementos")
            addLabor("L-COMP-LEVA", 1.0, "Complementos")
            addLabor("L-COMP-DIS", 1.0, "Complementos")
            addLabor("L-COMP-SUP", 1.0, "Complementos")

            // Batch save to database
            repository.insertProjectMaterials(generatedMaterials)
            repository.insertProjectLabors(generatedLabor)
        }
    }
}
