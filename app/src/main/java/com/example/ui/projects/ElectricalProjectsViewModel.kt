@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.ui.projects

import android.app.Application
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.ui.cad.CadExporter
import com.example.ui.pdf.PdfStyle
import com.example.ui.pdf.UnifiedPdfRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ProjectProgressSummary(
    val project: ElectricalProject,
    val planElementsCount: Int = 0,
    val planSymbolsCount: Int = 0,
    val circuitsCount: Int = 0,
    val totalInstalledVA: Float = 0f,
    val budgetItemsCount: Int = 0,
    val budgetGrandTotal: Double = 0.0
) {
    val step1Completed: Boolean get() = planElementsCount > 0
    val step2Enabled: Boolean get() = planElementsCount > 0
    val step2Completed: Boolean get() = circuitsCount > 0
    val step3Enabled: Boolean get() = circuitsCount > 0
    val step3Completed: Boolean get() = budgetItemsCount > 0
    val completedStepsCount: Int
        get() = listOf(step1Completed, step2Completed, step3Completed).count { it }
}

class ElectricalProjectsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = CadRepository(database)
    private val settingsRepository = AppSettingsRepository.getInstance(application)

    private val _selectedProjectId = MutableStateFlow<Long?>(null)

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val allProjectsWithProgress: StateFlow<List<ProjectProgressSummary>> = combine(
        repository.allElectricalProjects,
        repository.allCadElements,
        repository.allLoadCircuits,
        repository.allBudgets,
        repository.allProjectMaterials,
        repository.allProjectLabor
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val projects = arr[0] as List<ElectricalProject>
        @Suppress("UNCHECKED_CAST")
        val elements = arr[1] as List<CadElement>
        @Suppress("UNCHECKED_CAST")
        val circuits = arr[2] as List<LoadCircuit>
        @Suppress("UNCHECKED_CAST")
        val budgets = arr[3] as List<Budget>
        @Suppress("UNCHECKED_CAST")
        val materials = arr[4] as List<ProjectMaterial>
        @Suppress("UNCHECKED_CAST")
        val labors = arr[5] as List<ProjectLabor>

        val elemsByPlan = elements.groupBy { it.projectId }
        val circuitsBySched = circuits.groupBy { it.scheduleId }
        val budgetById = budgets.associateBy { it.id }
        val matsByBudget = materials.groupBy { it.budgetId }
        val labsByBudget = labors.groupBy { it.budgetId }

        projects.map { ep ->
            val pElems = ep.planId?.let { elemsByPlan[it] }.orEmpty()
            val sCircuits = ep.loadScheduleId?.let { circuitsBySched[it] }.orEmpty()
            val bObj = ep.budgetId?.let { budgetById[it] }
            val bMats = ep.budgetId?.let { matsByBudget[it] }.orEmpty()
            val bLabs = ep.budgetId?.let { labsByBudget[it] }.orEmpty()
            val matSub = bMats.sumOf { it.quantity * it.priceUnit }
            val labSub = bLabs.sumOf { it.quantity * it.rateUnit }
            val gross = matSub + labSub
            val afterDisc = gross - gross * ((bObj?.discountPercent ?: 0.0) / 100.0)
            val grand = afterDisc + afterDisc * ((bObj?.taxPercent ?: 0.0) / 100.0)

            ProjectProgressSummary(
                project = ep,
                planElementsCount = pElems.size,
                planSymbolsCount = pElems.count { it.type == "SYMBOL" },
                circuitsCount = sCircuits.size,
                totalInstalledVA = sCircuits.sumOf { it.installedLoad.toDouble() }.toFloat(),
                budgetItemsCount = bMats.size + bLabs.size,
                budgetGrandTotal = grand
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedSummary: StateFlow<ProjectProgressSummary?> = combine(
        _selectedProjectId,
        allProjectsWithProgress
    ) { id, list ->
        if (id == null) null else list.firstOrNull { it.project.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun loadProject(projectId: Long) {
        _selectedProjectId.value = projectId
    }

    fun createProject(
        name: String,
        client: String,
        address: String,
        city: String,
        country: String,
        scale: String,
        observations: String,
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val designer = settings.value.creatorProfile.displayName
            val cleanName = name.ifBlank { "Proyecto Eléctrico" }
            val cleanScale = scale.ifBlank { "1:50" }

            // Create ElectricalProject container + linked Plan, LoadSchedule and Budget
            val epId = repository.insertElectricalProject(
                ElectricalProject(
                    name = cleanName,
                    client = client,
                    address = address,
                    city = city,
                    department = "",
                    country = country,
                    date = today,
                    scale = cleanScale,
                    updatedAt = System.currentTimeMillis()
                )
            )

            val planId = repository.insertProject(
                Project(
                    electricalProjectId = epId,
                    name = "Plano · $cleanName",
                    client = client,
                    address = address,
                    city = city,
                    department = "",
                    country = country,
                    date = today,
                    scale = cleanScale,
                    designer = designer,
                    observations = observations,
                    updatedAt = System.currentTimeMillis()
                )
            )

            val scheduleId = repository.insertSchedule(
                LoadSchedule(
                    projectId = epId,
                    name = "Cuadro de Carga · $cleanName",
                    client = client,
                    address = address,
                    date = today,
                    updatedAt = System.currentTimeMillis()
                )
            )

            val budgetId = repository.insertBudget(
                Budget(
                    projectId = epId,
                    name = "Presupuesto · $cleanName",
                    client = client,
                    address = address,
                    date = today,
                    observations = observations,
                    updatedAt = System.currentTimeMillis()
                )
            )

            repository.updateElectricalProject(
                ElectricalProject(
                    id = epId,
                    name = cleanName,
                    client = client,
                    address = address,
                    city = city,
                    department = "",
                    country = country,
                    date = today,
                    scale = cleanScale,
                    planId = planId,
                    loadScheduleId = scheduleId,
                    budgetId = budgetId,
                    updatedAt = System.currentTimeMillis()
                )
            )

            onCreated(epId)
        }
    }

    fun deleteProject(project: ElectricalProject) {
        viewModelScope.launch {
            project.planId?.let { pid ->
                repository.deleteElementsByProjectId(pid)
                repository.getProjectById(pid).firstOrNull()?.let { repository.deleteProject(it) }
            }
            project.loadScheduleId?.let { sid ->
                repository.deleteCircuitsByScheduleId(sid)
                repository.getScheduleById(sid).firstOrNull()?.let { repository.deleteSchedule(it) }
            }
            project.budgetId?.let { bid ->
                repository.deleteMaterialsByBudgetId(bid)
                repository.deleteLaborByBudgetId(bid)
                repository.getBudgetById(bid).firstOrNull()?.let { repository.deleteBudget(it) }
            }
            repository.deleteElectricalProject(project)
        }
    }

    fun openOrEnsurePlan(project: ElectricalProject, onReady: (Long) -> Unit) {
        val existing = project.planId
        if (existing != null) {
            onReady(existing)
            return
        }
        viewModelScope.launch {
            val pid = repository.insertProject(
                Project(
                    electricalProjectId = project.id,
                    name = "Plano · ${project.name}",
                    client = project.client,
                    address = project.address,
                    city = project.city,
                    department = project.department,
                    country = project.country,
                    date = project.date,
                    scale = project.scale,
                    designer = settings.value.creatorProfile.displayName
                )
            )
            repository.updateElectricalProject(project.copy(planId = pid, updatedAt = System.currentTimeMillis()))
            onReady(pid)
        }
    }

    fun openOrEnsureSchedule(project: ElectricalProject, onReady: (Long) -> Unit) {
        val existing = project.loadScheduleId
        if (existing != null) {
            onReady(existing)
            return
        }
        viewModelScope.launch {
            val sid = repository.insertSchedule(
                LoadSchedule(
                    projectId = project.id,
                    name = "Cuadro de Carga · ${project.name}",
                    client = project.client,
                    address = project.address,
                    date = project.date
                )
            )
            repository.updateElectricalProject(project.copy(loadScheduleId = sid, updatedAt = System.currentTimeMillis()))
            onReady(sid)
        }
    }

    fun openOrEnsureBudget(project: ElectricalProject, onReady: (Long) -> Unit) {
        val existing = project.budgetId
        if (existing != null) {
            onReady(existing)
            return
        }
        viewModelScope.launch {
            val bid = repository.insertBudget(
                Budget(
                    projectId = project.id,
                    name = "Presupuesto · ${project.name}",
                    client = project.client,
                    address = project.address,
                    date = project.date
                )
            )
            repository.updateElectricalProject(project.copy(budgetId = bid, updatedAt = System.currentTimeMillis()))
            onReady(bid)
        }
    }

    fun importPlanIntoSchedule(project: ElectricalProject, onResult: (Int) -> Unit) {
        val planId = project.planId ?: return
        viewModelScope.launch {
            val schedId = project.loadScheduleId ?: repository.insertSchedule(
                LoadSchedule(
                    projectId = project.id,
                    name = "Cuadro de Carga · ${project.name}",
                    client = project.client,
                    address = project.address,
                    date = project.date
                )
            ).also {
                repository.updateElectricalProject(project.copy(loadScheduleId = it, updatedAt = System.currentTimeMillis()))
            }

            val count = ProjectPipelineImporter.importPlanToLoadSchedule(
                repository = repository,
                planId = planId,
                scheduleId = schedId,
                electricalProjectId = project.id
            )
            onResult(count)
        }
    }

    fun importPlanAndScheduleIntoBudget(project: ElectricalProject, onResult: (Int, Int) -> Unit) {
        viewModelScope.launch {
            val budgetId = project.budgetId ?: repository.insertBudget(
                Budget(
                    projectId = project.id,
                    name = "Presupuesto · ${project.name}",
                    client = project.client,
                    address = project.address,
                    date = project.date
                )
            ).also {
                repository.updateElectricalProject(project.copy(budgetId = it, updatedAt = System.currentTimeMillis()))
            }

            val (mats, labs) = ProjectPipelineImporter.importPlanAndScheduleToBudget(
                repository = repository,
                planId = project.planId,
                scheduleId = project.loadScheduleId,
                budgetId = budgetId,
                electricalProjectId = project.id
            )
            onResult(mats, labs)
        }
    }

    fun deliverUnifiedProjectPdf(
        context: Context,
        project: ElectricalProject,
        style: PdfStyle,
        saveAsDefault: Boolean
    ) {
        viewModelScope.launch {
            repository.updateElectricalProject(
                project.copy(pdfStyleJson = style.toJson(), updatedAt = System.currentTimeMillis())
            )
            if (saveAsDefault) {
                settingsRepository.updateDefaultPdfStyle(style)
            }

            val plan = project.planId?.let { repository.getProjectById(it).firstOrNull() }
            val elements = project.planId?.let { repository.getElementsForProject(it).firstOrNull() }.orEmpty()
            val schedule = project.loadScheduleId?.let { repository.getScheduleById(it).firstOrNull() }
            val circuits = project.loadScheduleId?.let { repository.getCircuitsForSchedule(it).firstOrNull() }.orEmpty()
            val budget = project.budgetId?.let { repository.getBudgetById(it).firstOrNull() }
            val materials = project.budgetId?.let { repository.getMaterialsForBudget(it).firstOrNull() }.orEmpty()
            val labors = project.budgetId?.let { repository.getLaborForBudget(it).firstOrNull() }.orEmpty()

            val file = withContext(Dispatchers.IO) {
                UnifiedPdfRenderer.generateProjectDeliveryPdf(
                    context = context,
                    project = project,
                    plan = plan,
                    elements = elements,
                    schedule = schedule,
                    circuits = circuits,
                    budget = budget,
                    materials = materials,
                    labors = labors,
                    settings = settings.value,
                    style = style
                )
            }
            CadExporter.shareFile(context, file, "PDF")
        }
    }

    fun exportProjectArchive(context: Context, projectId: Long) {
        viewModelScope.launch {
            ProjectSharingManager.exportElectricalProject(context, repository, projectId)
        }
    }

    fun importDocument(context: Context, uri: Uri) {
        viewModelScope.launch {
            val res = ProjectSharingManager.importDocument(context, repository, uri)
            Toast.makeText(
                context,
                if (res != null) "Proyecto importado correctamente" else "No se pudo importar el archivo",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
