package com.example.data

import com.example.ui.cad.CadCanvasDrawer
import com.example.ui.cad.ElectricalSymbols
import kotlinx.coroutines.flow.firstOrNull
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Reusable pipeline engine that imports data sequentially across the ElectroCAD v2 workflow:
 * 1. Plano eléctrico (CAD) -> Cuadro de Carga ([importPlanToLoadSchedule])
 * 2. Plano eléctrico + Cuadro de Carga -> Presupuesto ([importPlanAndScheduleToBudget])
 *
 * Keeps manual user entries intact and preserves customized prices on auto-generated items.
 */
object ProjectPipelineImporter {

    private fun normalizeCircuitKey(raw: String): String =
        raw.trim().uppercase().removePrefix("C-").removePrefix("C").trim()

    /**
     * Groups CAD symbols with a circuit assignment (or creates sensible default circuits when
     * symbols have no explicit circuit number yet) and inserts/updates [LoadCircuit] rows in
     * [scheduleId]. Returns the number of circuits created or updated.
     */
    suspend fun importPlanToLoadSchedule(
        repository: CadRepository,
        planId: Long,
        scheduleId: Long,
        electricalProjectId: Long? = null
    ): Int {
        val elements = repository.getElementsForProject(planId).firstOrNull().orEmpty()
        val symbols = elements.filter { it.type == "SYMBOL" }
        if (symbols.isEmpty()) return 0

        val assigned = symbols.filter { it.circuitNumber.isNotBlank() }
        val grouped: Map<String, List<CadElement>> = if (assigned.isNotEmpty()) {
            assigned.groupBy { normalizeCircuitKey(it.circuitNumber) }
        } else {
            // Auto-group unassigned symbols into Lighting (C-1), Outlets (C-2), and 240V/Special (C-3)
            val buckets = linkedMapOf<String, MutableList<CadElement>>()
            symbols.forEach { el ->
                val norm = ElectricalSymbols.normalizeSymbolType(el.symbolType, el.switchPositions)
                val key = when (norm) {
                    "MAIN_PANEL", "SUB_PANEL", "METER", "SERVICE_ENTRANCE", "GROUND_ROD" -> return@forEach
                    "OUTLET_240V", "OUTLET_AC", "OUTLET_OVEN" -> "3"
                    "LAMP", "LED_LAMP", "WALL_LAMP", "FLUORESCENT", "REFLECTOR", "EMERGENCY_LAMP",
                    "CEILING_FAN", "WALL_FAN", "EXTRACTOR",
                    "SWITCH_SIMPLE", "SWITCH_DOUBLE", "SWITCH_TRIPLE", "SWITCH_3WAY", "SWITCH_4WAY",
                    "SWITCH_DIMMER", "SWITCH_PILOT", "SWITCH_WP" -> "1"
                    else -> "2"
                }
                buckets.getOrPut(key) { mutableListOf() }.add(el)
            }
            buckets
        }

        if (grouped.isEmpty()) return 0

        val existingCircuits = repository.getCircuitsForSchedule(scheduleId).firstOrNull().orEmpty()
        var nextOrder = (existingCircuits.maxOfOrNull { it.orderIndex } ?: 0) + 1
        var syncedCount = 0

        grouped.forEach { (normKey, syms) ->
            val totalWatts = syms.sumOf { el ->
                val normalizedType = ElectricalSymbols.normalizeSymbolType(el.symbolType, el.switchPositions)
                val watts = if (el.powerWatts > 0f) el.powerWatts else ElectricalSymbols.getSpec(normalizedType).defaultWatts
                watts.toDouble()
            }.toFloat().coerceAtLeast(100f)

            val existing = existingCircuits.firstOrNull {
                normalizeCircuitKey(it.circuitNumber) == normKey
            }

            if (existing != null) {
                repository.updateCircuit(existing.copy(installedLoad = totalWatts))
                syncedCount++
            } else {
                val has240V = syms.any {
                    val normType = ElectricalSymbols.normalizeSymbolType(it.symbolType, it.switchPositions)
                    normType in setOf("OUTLET_240V", "OUTLET_AC", "OUTLET_OVEN")
                }
                val displayCircuitNumber = syms.first().circuitNumber.trim().ifBlank { normKey }
                val summary = syms
                    .groupingBy {
                        ElectricalSymbols.getSpec(
                            ElectricalSymbols.normalizeSymbolType(it.symbolType, it.switchPositions)
                        ).name
                    }
                    .eachCount()
                    .entries
                    .joinToString(", ") { (name, qty) -> "${qty}x $name" }
                    .take(80)

                val amps120 = Math.round((totalWatts / 120f) * 100f) / 100f
                val amps240 = Math.round((totalWatts / 240f) * 100f) / 100f

                repository.insertCircuit(
                    LoadCircuit(
                        scheduleId = scheduleId,
                        projectId = electricalProjectId,
                        circuitNumber = displayCircuitNumber,
                        spacesOccupied = if (has240V) 2 else 1,
                        poles = if (has240V) 2 else 1,
                        voltage = if (has240V) 240 else 120,
                        numWires = if (has240V) 3 else 2,
                        installedLoad = totalWatts,
                        ampsPhaseA = if (has240V) amps240 else amps120,
                        ampsPhaseB = if (has240V) amps240 else 0f,
                        breakerSize = if (has240V) "2x30A" else if (totalWatts > 1800f) "1x20A" else "1x15A",
                        conductorSize = if (has240V) "10 AWG" else if (totalWatts > 1800f) "12 AWG" else "14 AWG",
                        conductorColor = if (has240V) "Negro/Rojo" else "Negro",
                        description = summary.ifBlank { "Importado desde plano eléctrico" },
                        breakerBrand = "Square D",
                        orderIndex = nextOrder++
                    )
                )
                syncedCount++
            }
        }

        // Touch schedule timestamp
        repository.getScheduleById(scheduleId).firstOrNull()?.let { sched ->
            repository.updateSchedule(sched.copy(updatedAt = System.currentTimeMillis()))
        }

        return syncedCount
    }

    /**
     * Generates materials and labor items in [budgetId] from the CAD plan ([planId]) and
     * load schedule ([scheduleId]). Preserves manual items and customized unit prices.
     * Returns `Pair(materialsGeneratedCount, laborGeneratedCount)`.
     */
    suspend fun importPlanAndScheduleToBudget(
        repository: CadRepository,
        planId: Long?,
        scheduleId: Long?,
        budgetId: Long,
        electricalProjectId: Long? = null
    ): Pair<Int, Int> {
        repository.checkAndSeedCatalog()

        val plan = if (planId != null) repository.getProjectById(planId).firstOrNull() else null
        val elements = if (planId != null) repository.getElementsForProject(planId).firstOrNull().orEmpty() else emptyList()
        val circuits = if (scheduleId != null) repository.getCircuitsForSchedule(scheduleId).firstOrNull().orEmpty() else emptyList()
        val budget = repository.getBudgetById(budgetId).firstOrNull() ?: return Pair(0, 0)
        val catalog = repository.getMaterialCatalog().firstOrNull().orEmpty()
        val rates = repository.getLaborRates().firstOrNull().orEmpty()

        val standardPrices = catalog.associate { it.code to it.price }
        val standardRates = rates.associate { it.code to it.rate }

        val currentMaterials = repository.getMaterialsForBudget(budgetId).firstOrNull().orEmpty()
        val currentLabor = repository.getLaborForBudget(budgetId).firstOrNull().orEmpty()

        val customPricesMap = currentMaterials.filter { it.isAutoGenerated }.associate { it.code to it.priceUnit }
        val customRatesMap = currentLabor.filter { it.isAutoGenerated }.associate { it.code to it.rateUnit }

        // Clear only auto-generated rows; keep manual items intact
        repository.deleteMaterialsByBudgetId(budgetId)
        repository.deleteLaborByBudgetId(budgetId)
        val manualMaterials = currentMaterials.filter { !it.isAutoGenerated }
        val manualLabor = currentLabor.filter { !it.isAutoGenerated }
        if (manualMaterials.isNotEmpty()) repository.insertProjectMaterials(manualMaterials)
        if (manualLabor.isNotEmpty()) repository.insertProjectLabors(manualLabor)

        val generatedMaterials = mutableListOf<ProjectMaterial>()
        val generatedLabor = mutableListOf<ProjectLabor>()

        val scaleRatio = CadCanvasDrawer.parseScaleRatio(plan?.scale ?: "1:50")
        val wasteMultiplier = 1.0 + (budget.wastePercent / 100.0)

        fun addMaterial(code: String, category: String, qty: Double) {
            if (qty <= 0.0) return
            catalog.firstOrNull { it.code == code }?.let { item ->
                val finalPrice = customPricesMap[code] ?: standardPrices[code] ?: item.price
                val existingIdx = generatedMaterials.indexOfFirst { it.code == code }
                if (existingIdx >= 0) {
                    val existing = generatedMaterials[existingIdx]
                    generatedMaterials[existingIdx] = existing.copy(quantity = existing.quantity + qty)
                } else {
                    generatedMaterials.add(
                        ProjectMaterial(
                            budgetId = budgetId,
                            projectId = electricalProjectId,
                            code = code,
                            description = item.name,
                            category = category,
                            unit = item.unit,
                            quantity = qty,
                            priceUnit = finalPrice,
                            isAutoGenerated = true
                        )
                    )
                }
            }
        }

        fun addLabor(code: String, qty: Double, category: String) {
            if (qty <= 0.0) return
            rates.firstOrNull { it.code == code }?.let { item ->
                val finalRate = customRatesMap[code] ?: standardRates[code] ?: item.rate
                val existingIdx = generatedLabor.indexOfFirst { it.code == code }
                if (existingIdx >= 0) {
                    val existing = generatedLabor[existingIdx]
                    generatedLabor[existingIdx] = existing.copy(quantity = existing.quantity + qty)
                } else {
                    generatedLabor.add(
                        ProjectLabor(
                            budgetId = budgetId,
                            projectId = electricalProjectId,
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
        }

        // --- 1. CONDUITS ---
        val conduits = elements.filter { it.type == "CONDUIT" }
        var totalPvcMeters = 0.0
        var totalEmtMeters = 0.0
        var totalFlexMeters = 0.0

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
            when {
                rawType.contains("EMT") -> totalEmtMeters += physicalLength
                rawType.contains("PVC") -> totalPvcMeters += physicalLength
                else -> totalFlexMeters += physicalLength
            }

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
            val unit = catalog.firstOrNull { it.code == code }?.unit ?: "u"
            val finalQty = if (unit == "u") ceil(physicalLength / 3.0) else physicalLength
            addMaterial(code, "Canalización", finalQty)
        }

        val totalConduitMeters = totalPvcMeters + totalEmtMeters + totalFlexMeters
        if (totalConduitMeters > 0.0) {
            if (totalPvcMeters > 0.0) addMaterial("CON-PVC-12", "Canalización", ceil(totalPvcMeters / 1.5))
            if (totalEmtMeters > 0.0) addMaterial("CON-EMT-12", "Canalización", ceil(totalEmtMeters / 1.5))
            addMaterial("ABR-MET-12", "Canalización", ceil(totalConduitMeters * 1.5))
        }

        // --- 2. CONDUCTORS ---
        val wireLengths = mutableMapOf<Pair<String, String>, Double>()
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
            val isLarge = gauge.toIntOrNull()?.let { it <= 8 } ?: gauge.contains("/")
            if (isLarge) totalLargeWireMeters += physicalLength else totalSmallWireMeters += physicalLength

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
                else -> "W-12-$cleanColor"
            }
            addMaterial(code, "Conductores", physicalLength)
        }

        // --- 3. DEVICES & BOXES ---
        val symbols = elements.filter { it.type == "SYMBOL" }
        val symbolCounts = symbols
            .groupingBy { ElectricalSymbols.normalizeSymbolType(it.symbolType, it.switchPositions) }
            .eachCount()

        var rectBoxesQty = 0
        var octBoxesQty = 0
        var totalWallPlates = 0

        symbolCounts.forEach { (symType, count) ->
            val code = when (symType) {
                "LAMP" -> { octBoxesQty += count; "DEV-LAMP-SOC" }
                "LED_LAMP", "WALL_LAMP", "FLUORESCENT" -> { octBoxesQty += count; "DEV-LAMP-LED" }
                "REFLECTOR" -> { octBoxesQty += count; "DEV-LAMP-REF" }
                "EMERGENCY_LAMP" -> { octBoxesQty += count; "DEV-LAMP-EMG" }
                "CEILING_FAN", "WALL_FAN", "EXTRACTOR" -> { octBoxesQty += count; "DEV-FAN-CEIL" }
                "SWITCH_SIMPLE", "SWITCH_DIMMER", "SWITCH_PILOT", "SWITCH_WP" -> { rectBoxesQty += count; "DEV-SW-S" }
                "SWITCH_DOUBLE" -> { rectBoxesQty += count; "DEV-SW-D" }
                "SWITCH_TRIPLE" -> { rectBoxesQty += count; "DEV-SW-T" }
                "SWITCH_3WAY", "SWITCH_4WAY" -> { rectBoxesQty += count; "DEV-SW-3W" }
                "OUTLET_SIMPLE", "OUTLET_DOUBLE", "OUTLET_KITCHEN", "OUTLET_LAUNDRY", "OUTLET_REFRIGERATOR" -> {
                    rectBoxesQty += count; "DEV-OUT-D"
                }
                "OUTLET_GFCI" -> { rectBoxesQty += count; "DEV-OUT-GFCI" }
                "OUTLET_240V", "OUTLET_AC", "OUTLET_OVEN" -> { rectBoxesQty += count; "DEV-OUT-240" }
                "OUTLET_FLOOR" -> "DEV-OUT-FLR"
                "OUTLET_EXTERIOR" -> { rectBoxesQty += count; "DEV-OUT-WP" }
                "BELL" -> "DEV-BELL"
                "MOTION_SENSOR", "TIMER" -> "DEV-SEN-PIR"
                "PHOTOCELL" -> "DEV-PHO-CELL"
                "SMOKE_DETECTOR", "GAS_DETECTOR" -> "DEV-DET-SMK"
                else -> ""
            }
            if (code.isNotEmpty()) {
                addMaterial(code, "Dispositivos", count.toDouble())
                if (code.contains("DEV-SW-") || code.contains("DEV-OUT-")) {
                    totalWallPlates += count
                }
            }
        }

        if (totalWallPlates > 0) addMaterial("DEV-PLATE-1", "Dispositivos", totalWallPlates.toDouble())
        if (rectBoxesQty > 0) addMaterial("C-REC-PVC", "Canalización", rectBoxesQty.toDouble())
        if (octBoxesQty > 0) addMaterial("C-OCT-PVC", "Canalización", octBoxesQty.toDouble())

        // --- 4. DISTRIBUTION & BREAKERS ---
        val hasMainPanel = (symbolCounts["MAIN_PANEL"] ?: 0) > 0 || (symbolCounts["SUB_PANEL"] ?: 0) > 0
        val panelCount = ((symbolCounts["MAIN_PANEL"] ?: 0) + (symbolCounts["SUB_PANEL"] ?: 0)).coerceAtLeast(1)
        val hasMeter = (symbolCounts["METER"] ?: 0) > 0 || (symbolCounts["SERVICE_ENTRANCE"] ?: 0) > 0

        if (circuits.isNotEmpty() || hasMainPanel) {
            val totalSpaces = circuits.sumOf { it.spacesOccupied }
            val panelCode = if (totalSpaces > 12) "P-TAB-24" else "P-TAB-12"
            addMaterial(panelCode, "Distribución", panelCount.toDouble())

            circuits.forEach { circuit ->
                val size = circuit.breakerSize.lowercase()
                val bCode = when {
                    size.contains("1x15") -> "P-BRK-115"
                    size.contains("1x20") -> "P-BRK-120"
                    size.contains("2x30") -> "P-BRK-230"
                    size.contains("2x40") -> "P-BRK-240"
                    else -> "P-BRK-120"
                }
                addMaterial(bCode, "Distribución", 1.0)
            }
            addMaterial("P-EARTH-ROD", "Distribución", 1.0)
            addMaterial("P-EARTH-CON", "Distribución", 1.0)
        }
        if (hasMeter) addMaterial("P-MET-1P", "Distribución", 1.0)

        // --- 5. LABOR ---
        addLabor("L-CAN-PVC", totalPvcMeters, "Canalización")
        addLabor("L-CAN-EMTA", totalEmtMeters, "Canalización")
        addLabor("L-CAN-TEC", totalFlexMeters, "Canalización")
        addLabor("L-CAN-BXREC", rectBoxesQty.toDouble(), "Canalización")
        addLabor("L-CAN-BXOCT", octBoxesQty.toDouble(), "Canalización")

        if (totalSmallWireMeters > 0) addLabor("L-LINE-120", max(1.0, totalSmallWireMeters / 3.0), "Prolongación de Líneas")
        if (totalLargeWireMeters > 0) addLabor("L-LINE-240", max(1.0, totalLargeWireMeters / 3.0), "Prolongación de Líneas")

        val stdDevices = symbolCounts.filterKeys {
            it in setOf(
                "SWITCH_SIMPLE", "SWITCH_DOUBLE", "SWITCH_TRIPLE",
                "SWITCH_DIMMER", "SWITCH_PILOT", "SWITCH_WP",
                "OUTLET_SIMPLE", "OUTLET_DOUBLE", "OUTLET_GFCI",
                "OUTLET_FLOOR", "OUTLET_EXTERIOR", "OUTLET_REFRIGERATOR", "OUTLET_LAUNDRY"
            )
        }.values.sum()
        addLabor("L-CIRC-OUT", stdDevices.toDouble(), "Circuitos")

        val threeWaySwitches = (symbolCounts["SWITCH_3WAY"] ?: 0) + (symbolCounts["SWITCH_4WAY"] ?: 0)
        addLabor("L-CIRC-ESC2", threeWaySwitches.toDouble(), "Circuitos")
        addLabor("L-CIRC-240", (symbolCounts["OUTLET_240V"] ?: 0).toDouble(), "Circuitos")
        addLabor("L-CIRC-AC", (symbolCounts["OUTLET_AC"] ?: 0).toDouble(), "Circuitos")
        addLabor("L-CIRC-COC", ((symbolCounts["OUTLET_KITCHEN"] ?: 0) + (symbolCounts["OUTLET_OVEN"] ?: 0)).toDouble(), "Circuitos")
        addLabor("L-CIRC-EXT", (symbolCounts["EXTRACTOR"] ?: 0).toDouble(), "Circuitos")

        val stdLamps = symbolCounts.filterKeys {
            it in setOf("LAMP", "LED_LAMP", "WALL_LAMP", "FLUORESCENT")
        }.values.sum()
        addLabor("L-CIRC-LUM", stdLamps.toDouble(), "Iluminación")
        addLabor("L-ILU-FAN", ((symbolCounts["CEILING_FAN"] ?: 0) + (symbolCounts["WALL_FAN"] ?: 0)).toDouble(), "Iluminación")
        addLabor("L-ILU-SEN", ((symbolCounts["MOTION_SENSOR"] ?: 0) + (symbolCounts["TIMER"] ?: 0)).toDouble(), "Iluminación")
        addLabor("L-ILU-FOT", (symbolCounts["PHOTOCELL"] ?: 0).toDouble(), "Iluminación")
        addLabor("L-ILU-REF", ((symbolCounts["REFLECTOR"] ?: 0) + (symbolCounts["EMERGENCY_LAMP"] ?: 0)).toDouble(), "Iluminación")
        addLabor("L-ESP-TIMB", (symbolCounts["BELL"] ?: 0).toDouble(), "Sistemas Especiales")

        if (hasMainPanel || circuits.isNotEmpty()) {
            val totalSpaces = circuits.sumOf { it.spacesOccupied }
            val panelCode = when {
                totalSpaces <= 4 -> "L-TAB-4"
                totalSpaces <= 6 -> "L-TAB-6"
                totalSpaces <= 8 -> "L-TAB-8"
                else -> "L-TAB-12"
            }
            addLabor(panelCode, 1.0, "Tableros y Subtableros")
            var simpleBreakers = 0
            var bipolarBreakers = 0
            circuits.forEach { circuit ->
                if (circuit.breakerSize.lowercase().contains("2x")) bipolarBreakers++ else simpleBreakers++
            }
            addLabor("L-BRK-S", simpleBreakers.toDouble(), "Tableros y Subtableros")
            addLabor("L-BRK-B", bipolarBreakers.toDouble(), "Tableros y Subtableros")
        }

        if (symbols.isNotEmpty() || circuits.isNotEmpty()) {
            addLabor("L-SPAT-1", 1.0, "Puesta a Tierra")
        }
        if (hasMeter) {
            addLabor("L-ACOM-120", 1.0, "Acometidas")
            addLabor("L-ACOM-BASE", 1.0, "Acometidas")
        }
        if (symbols.isNotEmpty() || circuits.isNotEmpty()) {
            addLabor("L-COMP-PRES", 1.0, "Complementos")
        }

        if (generatedMaterials.isNotEmpty()) repository.insertProjectMaterials(generatedMaterials)
        if (generatedLabor.isNotEmpty()) repository.insertProjectLabors(generatedLabor)

        repository.updateBudget(budget.copy(updatedAt = System.currentTimeMillis()))
        return Pair(generatedMaterials.size, generatedLabor.size)
    }
}
