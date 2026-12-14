@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.ui.budget

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.ui.pdf.PdfStyle
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class BudgetAndMaterialsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = CadRepository(database)
    private val settingsRepository = AppSettingsRepository.getInstance(application)

    private val _budgetId = MutableStateFlow<Long?>(null)
    val budgetId: StateFlow<Long?> = _budgetId.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val currentBudget: StateFlow<Budget?> = _budgetId
        .flatMapLatest { id -> if (id != null) repository.getBudgetById(id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val linkedProject: StateFlow<ElectricalProject?> = currentBudget
        .flatMapLatest { b ->
            val epId = b?.projectId
            if (epId != null) repository.getElectricalProjectById(epId) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val projectMaterials: StateFlow<List<ProjectMaterial>> = _budgetId
        .flatMapLatest { id -> if (id != null) repository.getMaterialsForBudget(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projectLabor: StateFlow<List<ProjectLabor>> = _budgetId
        .flatMapLatest { id -> if (id != null) repository.getLaborForBudget(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val globalCatalog: StateFlow<List<MaterialCatalogItem>> = repository.getMaterialCatalog()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val globalLaborRates: StateFlow<List<LaborRateItem>> = repository.getLaborRates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val materialsSubtotal: StateFlow<Double> = projectMaterials
        .map { list -> list.sumOf { it.quantity * it.priceUnit } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val laborSubtotal: StateFlow<Double> = projectLabor
        .map { list -> list.sumOf { it.quantity * it.rateUnit } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    init {
        viewModelScope.launch { repository.checkAndSeedCatalog() }
    }

    fun loadBudget(budgetId: Long) {
        _budgetId.value = budgetId
        viewModelScope.launch { repository.checkAndSeedCatalog() }
    }

    fun updateBudget(budget: Budget) {
        viewModelScope.launch {
            repository.updateBudget(budget.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun savePdfStyle(style: PdfStyle, saveAsDefault: Boolean) {
        val current = currentBudget.value ?: return
        viewModelScope.launch {
            repository.updateBudget(
                current.copy(
                    pdfStyleJson = style.toJson(),
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (saveAsDefault) settingsRepository.updateDefaultPdfStyle(style)
        }
    }

    // Materials CRUD
    fun addProjectMaterial(material: ProjectMaterial) {
        val b = currentBudget.value ?: return
        viewModelScope.launch {
            repository.insertProjectMaterial(material.copy(budgetId = b.id, projectId = b.projectId))
            repository.updateBudget(b.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun updateProjectMaterial(material: ProjectMaterial) {
        val b = currentBudget.value ?: return
        viewModelScope.launch {
            val bound = material.copy(budgetId = b.id, projectId = b.projectId)
            if (bound.id == 0L) repository.insertProjectMaterial(bound) else repository.updateProjectMaterial(bound)
            repository.updateBudget(b.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteProjectMaterial(material: ProjectMaterial) {
        viewModelScope.launch {
            if (material.id != 0L) repository.deleteProjectMaterial(material)
        }
    }

    // Labor CRUD
    fun addProjectLabor(labor: ProjectLabor) {
        val b = currentBudget.value ?: return
        viewModelScope.launch {
            repository.insertProjectLabor(labor.copy(budgetId = b.id, projectId = b.projectId))
            repository.updateBudget(b.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun updateProjectLabor(labor: ProjectLabor) {
        val b = currentBudget.value ?: return
        viewModelScope.launch {
            val bound = labor.copy(budgetId = b.id, projectId = b.projectId)
            if (bound.id == 0L) repository.insertProjectLabor(bound) else repository.updateProjectLabor(bound)
            repository.updateBudget(b.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteProjectLabor(labor: ProjectLabor) {
        viewModelScope.launch {
            if (labor.id != 0L) repository.deleteProjectLabor(labor)
        }
    }

    // Global Catalog CRUD
    fun addCatalogItem(item: MaterialCatalogItem) {
        viewModelScope.launch {
            val existing = globalCatalog.value.firstOrNull { it.code.trim().equals(item.code.trim(), ignoreCase = true) }
            if (existing != null) repository.updateCatalogItem(item.copy(id = existing.id))
            else repository.insertCatalogItem(item)
        }
    }

    fun updateCatalogItem(item: MaterialCatalogItem) {
        viewModelScope.launch { repository.updateCatalogItem(item) }
    }

    fun deleteCatalogItem(item: MaterialCatalogItem) {
        viewModelScope.launch { repository.deleteCatalogItem(item) }
    }

    // Global Labor CRUD
    fun addLaborRate(item: LaborRateItem) {
        viewModelScope.launch {
            val existing = globalLaborRates.value.firstOrNull { it.code.trim().equals(item.code.trim(), ignoreCase = true) }
            if (existing != null) repository.updateLaborRate(item.copy(id = existing.id))
            else repository.insertLaborRate(item)
        }
    }

    fun updateLaborRate(item: LaborRateItem) {
        viewModelScope.launch { repository.updateLaborRate(item) }
    }

    fun deleteLaborRate(item: LaborRateItem) {
        viewModelScope.launch { repository.deleteLaborRate(item) }
    }

    fun runCatalogAudit(onComplete: (Int) -> Unit) {
        viewModelScope.launch {
            val count = repository.auditAndDeduplicateCatalog()
            onComplete(count)
        }
    }

    /**
     * Imports materials and labor from the linked ElectricalProject's plan and load schedule.
     */
    fun importFromLinkedProject(onComplete: (Int, Int) -> Unit = { _, _ -> }) {
        val b = currentBudget.value ?: return
        val ep = linkedProject.value ?: run {
            onComplete(0, 0)
            return
        }
        viewModelScope.launch {
            val (mats, labs) = ProjectPipelineImporter.importPlanAndScheduleToBudget(
                repository = repository,
                planId = ep.planId,
                scheduleId = ep.loadScheduleId,
                budgetId = b.id,
                electricalProjectId = ep.id
            )
            onComplete(mats, labs)
        }
    }
}
