@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.ui.load

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.ui.pdf.PdfStyle
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.math.abs

class LoadScheduleViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = CadRepository(database)
    private val settingsRepository = AppSettingsRepository.getInstance(application)

    private val _scheduleId = MutableStateFlow<Long?>(null)
    val scheduleId: StateFlow<Long?> = _scheduleId.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val currentSchedule: StateFlow<LoadSchedule?> = _scheduleId
        .flatMapLatest { id ->
            if (id != null) repository.getScheduleById(id) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val linkedProject: StateFlow<ElectricalProject?> = currentSchedule
        .flatMapLatest { sched ->
            val epId = sched?.projectId
            if (epId != null) repository.getElectricalProjectById(epId) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private fun recalculatePhases(list: List<LoadCircuit>): List<LoadCircuit> {
        var currentSpace = 1
        return list.map { circuit ->
            val startSpace = currentSpace
            val spaces = circuit.spacesOccupied.coerceAtLeast(1)
            currentSpace += spaces

            if (circuit.isManualAmps) {
                circuit
            } else {
                val installedLoad = circuit.installedLoad
                val newAmpsA: Float
                val newAmpsB: Float

                if (circuit.voltage >= 220) {
                    val calculatedAmps = if (installedLoad > 0) installedLoad / circuit.voltage.toFloat() else 0f
                    newAmpsA = Math.round(calculatedAmps * 100f) / 100f
                    newAmpsB = Math.round(calculatedAmps * 100f) / 100f
                } else {
                    val currentPerSpace = if (spaces > 0) installedLoad / (120f * spaces) else 0f
                    var tempAmpsA = 0f
                    var tempAmpsB = 0f
                    for (i in 0 until spaces) {
                        val spaceNum = startSpace + i
                        val phase = if (((spaceNum - 1) % 4) == 0 || ((spaceNum - 1) % 4) == 1) "A" else "B"
                        if (phase == "A") tempAmpsA += currentPerSpace else tempAmpsB += currentPerSpace
                    }
                    newAmpsA = Math.round(tempAmpsA * 100f) / 100f
                    newAmpsB = Math.round(tempAmpsB * 100f) / 100f
                }

                circuit.copy(ampsPhaseA = newAmpsA, ampsPhaseB = newAmpsB)
            }
        }
    }

    val circuits: StateFlow<List<LoadCircuit>> = _scheduleId
        .flatMapLatest { id ->
            if (id != null) {
                repository.getCircuitsForSchedule(id).map { list ->
                    val recalculated = recalculatePhases(list)
                    val changed = list.zip(recalculated).filter { (orig, recalc) ->
                        abs(orig.ampsPhaseA - recalc.ampsPhaseA) > 0.01f ||
                            abs(orig.ampsPhaseB - recalc.ampsPhaseB) > 0.01f
                    }
                    if (changed.isNotEmpty()) {
                        viewModelScope.launch {
                            changed.forEach { (_, recalc) -> repository.updateCircuit(recalc) }
                        }
                    }
                    recalculated
                }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Calculations
    val totalInstalledLoad: StateFlow<Float> = circuits
        .map { list -> list.sumOf { it.installedLoad.toDouble() }.toFloat() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    val reserveVA: StateFlow<Float> = combine(totalInstalledLoad, currentSchedule) { total, schedule ->
        total * ((schedule?.reservePercent ?: 30f) / 100f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    val totalLoadWithReserve: StateFlow<Float> = combine(totalInstalledLoad, reserveVA) { total, reserve ->
        total + reserve
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    val demandFactor: StateFlow<Float> = currentSchedule
        .map { it?.demandFactor ?: 0.70f }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.70f)

    val totalDemandVA: StateFlow<Float> = combine(totalLoadWithReserve, demandFactor) { total, fd ->
        total * fd
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    val phaseAAmps: StateFlow<Float> = circuits
        .map { list -> list.sumOf { it.ampsPhaseA.toDouble() }.toFloat() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    val phaseBAmps: StateFlow<Float> = circuits
        .map { list -> list.sumOf { it.ampsPhaseB.toDouble() }.toFloat() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    val phaseAVA: StateFlow<Float> = phaseAAmps
        .map { it * 120f }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    val phaseBVA: StateFlow<Float> = phaseBAmps
        .map { it * 120f }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    val desbalancePercent: StateFlow<Float> = combine(phaseAVA, phaseBVA) { vaA, vaB ->
        val maxVal = maxOf(vaA, vaB)
        if (maxVal > 0f) (abs(vaA - vaB) / maxVal) * 100f else 0f
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    val totalDemandCurrent: StateFlow<Float> = combine(totalDemandVA, currentSchedule) { va, sched ->
        if (sched?.systemType == "TRIFASICO") va / (1.73205f * 208f) else va / 240f
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    val recommendations: StateFlow<PanelRecommendations> = combine(totalDemandCurrent, circuits) { current, circuitList ->
        computeRecommendations(current, circuitList.sumOf { it.spacesOccupied })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PanelRecommendations())

    fun loadSchedule(scheduleId: Long) {
        _scheduleId.value = scheduleId
    }

    private fun modifySchedule(transform: (LoadSchedule) -> LoadSchedule) {
        val current = currentSchedule.value ?: return
        viewModelScope.launch {
            repository.updateSchedule(transform(current).copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun updateMetadata(name: String, client: String, address: String, systemType: String, brand: String) {
        modifySchedule {
            it.copy(
                name = name.ifBlank { it.name },
                client = client,
                address = address,
                systemType = systemType,
                mainBreakerBrand = brand.ifBlank { it.mainBreakerBrand }
            )
        }
    }

    fun updateReservePercent(percent: Float) = modifySchedule { it.copy(reservePercent = percent) }
    fun updateDemandFactor(factor: Float) = modifySchedule { it.copy(demandFactor = factor) }
    fun updateIsEmbedded(isEmbedded: Boolean) = modifySchedule { it.copy(isEmbedded = isEmbedded) }
    fun updateCabinetSize(size: Int) = modifySchedule { it.copy(cabinetSize = size) }
    fun updateMainBreakerBrand(brand: String) = modifySchedule { it.copy(mainBreakerBrand = brand) }
    fun updateSystemType(systemType: String) = modifySchedule { it.copy(systemType = systemType) }

    fun savePdfStyle(style: PdfStyle, saveAsDefault: Boolean) {
        modifySchedule { it.copy(pdfStyleJson = style.toJson()) }
        if (saveAsDefault) {
            viewModelScope.launch { settingsRepository.updateDefaultPdfStyle(style) }
        }
    }

    fun addCircuit(
        circuitNumber: String,
        spacesOccupied: Int,
        poles: Int,
        voltage: Int,
        numWires: Int,
        installedLoad: Float,
        ampsPhaseA: Float,
        ampsPhaseB: Float,
        breakerSize: String,
        conductorSize: String,
        conductorColor: String,
        description: String,
        breakerBrand: String,
        isManualAmps: Boolean = false
    ) {
        val sched = currentSchedule.value ?: return
        viewModelScope.launch {
            val maxIndex = circuits.value.maxOfOrNull { it.orderIndex } ?: 0
            repository.insertCircuit(
                LoadCircuit(
                    scheduleId = sched.id,
                    projectId = sched.projectId,
                    circuitNumber = circuitNumber,
                    spacesOccupied = spacesOccupied,
                    poles = poles,
                    voltage = voltage,
                    numWires = numWires,
                    installedLoad = installedLoad,
                    ampsPhaseA = ampsPhaseA,
                    ampsPhaseB = ampsPhaseB,
                    breakerSize = breakerSize,
                    conductorSize = conductorSize,
                    conductorColor = conductorColor,
                    description = description,
                    breakerBrand = breakerBrand,
                    orderIndex = maxIndex + 1,
                    isManualAmps = isManualAmps
                )
            )
            repository.updateSchedule(sched.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun updateCircuit(circuit: LoadCircuit) {
        viewModelScope.launch { repository.updateCircuit(circuit) }
    }

    fun deleteCircuit(circuit: LoadCircuit) {
        viewModelScope.launch { repository.deleteCircuit(circuit) }
    }

    fun moveCircuitUp(circuit: LoadCircuit) {
        val list = circuits.value
        val index = list.indexOfFirst { it.id == circuit.id }
        if (index > 0) {
            val prev = list[index - 1]
            viewModelScope.launch {
                repository.updateCircuit(circuit.copy(orderIndex = prev.orderIndex))
                repository.updateCircuit(prev.copy(orderIndex = circuit.orderIndex))
            }
        }
    }

    fun moveCircuitDown(circuit: LoadCircuit) {
        val list = circuits.value
        val index = list.indexOfFirst { it.id == circuit.id }
        if (index >= 0 && index < list.size - 1) {
            val next = list[index + 1]
            viewModelScope.launch {
                repository.updateCircuit(circuit.copy(orderIndex = next.orderIndex))
                repository.updateCircuit(next.copy(orderIndex = circuit.orderIndex))
            }
        }
    }

    /**
     * Imports symbols from the linked CAD plan (when this load schedule belongs to an ElectricalProject).
     */
    fun syncLoadsFromLinkedPlan(onComplete: (Int) -> Unit = {}) {
        val sched = currentSchedule.value ?: return
        val planId = linkedProject.value?.planId ?: run {
            onComplete(0)
            return
        }
        viewModelScope.launch {
            val synced = ProjectPipelineImporter.importPlanToLoadSchedule(
                repository = repository,
                planId = planId,
                scheduleId = sched.id,
                electricalProjectId = sched.projectId
            )
            onComplete(synced)
        }
    }

    private fun computeRecommendations(demandCurrent: Float, occupiedSpaces: Int): PanelRecommendations {
        return when {
            demandCurrent <= 40f -> PanelRecommendations(
                serviceType = "Monofásico Bifilar (120V, 1 Fase + 1 Neutro)",
                cabinetSize = "8 Espacios",
                spacesNeeded = maxOf(8, occupiedSpaces),
                mainBreaker = "1x40A o 1x50A",
                busbars = "100A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fase: 8 AWG | Neutro: 8 AWG | Tierra: 10 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 3/4\" (21 mm)"
            )
            demandCurrent <= 60f -> PanelRecommendations(
                serviceType = "Monofásico Trihilar (120/240V, 2 Fases + 1 Neutro)",
                cabinetSize = "12 Espacios",
                spacesNeeded = maxOf(12, occupiedSpaces),
                mainBreaker = "2x60A",
                busbars = "100A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 6 AWG | Neutro: 6 AWG | Tierra: 10 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 1\" (27 mm)"
            )
            demandCurrent <= 100f -> PanelRecommendations(
                serviceType = "Monofásico Trihilar (120/240V, 2 Fases + 1 Neutro)",
                cabinetSize = "24 Espacios",
                spacesNeeded = maxOf(24, occupiedSpaces),
                mainBreaker = "2x100A",
                busbars = "100A o 125A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 2 AWG | Neutro: 2 AWG | Tierra: 8 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 1-1/4\" (35 mm)"
            )
            demandCurrent <= 125f -> PanelRecommendations(
                serviceType = "Monofásico Trihilar (120/240V, 2 Fases + 1 Neutro)",
                cabinetSize = "24 o 30 Espacios",
                spacesNeeded = maxOf(24, occupiedSpaces),
                mainBreaker = "2x125A",
                busbars = "125A o 150A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 1/0 AWG | Neutro: 1/0 AWG | Tierra: 6 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 1-1/2\" (41 mm)"
            )
            demandCurrent <= 150f -> PanelRecommendations(
                serviceType = "Monofásico Trihilar (120/240V, 2 Fases + 1 Neutro)",
                cabinetSize = "30 Espacios",
                spacesNeeded = maxOf(30, occupiedSpaces),
                mainBreaker = "2x150A",
                busbars = "200A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 2/0 AWG | Neutro: 2/0 AWG | Tierra: 6 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 2\" (53 mm)"
            )
            demandCurrent <= 200f -> PanelRecommendations(
                serviceType = "Monofásico Trihilar (120/240V, 2 Fases + 1 Neutro)",
                cabinetSize = "42 Espacios",
                spacesNeeded = maxOf(42, occupiedSpaces),
                mainBreaker = "2x200A",
                busbars = "200A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 3/0 AWG | Neutro: 3/0 AWG | Tierra: 4 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 2\" (53 mm)"
            )
            else -> PanelRecommendations(
                serviceType = "Monofásico Trihilar o Trifásico (120/240V)",
                cabinetSize = "42 Espacios o superior",
                spacesNeeded = maxOf(42, occupiedSpaces),
                mainBreaker = "2x250A o superior",
                busbars = "250A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 250 kcmil | Neutro: 250 kcmil | Tierra: 4 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 2-1/2\" (63 mm)"
            )
        }
    }
}

data class PanelRecommendations(
    val serviceType: String = "Monofásico Trihilar (120/240V)",
    val cabinetSize: String = "12 Espacios",
    val spacesNeeded: Int = 12,
    val mainBreaker: String = "2x60A",
    val busbars: String = "100A",
    val conduitType: String = "Tubería EMT Cobre/THHN",
    val feederConductorSize: String = "Fases: 6 AWG | Neutro: 6 AWG | Tierra: 10 AWG",
    val feederConductorType: String = "Cobre, Aislamiento THHN",
    val feederConduitDiameter: String = "EMT 1\" (27 mm)"
)
