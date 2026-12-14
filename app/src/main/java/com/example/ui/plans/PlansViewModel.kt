package com.example.ui.plans

import android.app.Application
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class PlansViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = CadRepository(database)
    private val settingsRepository = AppSettingsRepository.getInstance(application)

    val allPlans: StateFlow<List<Project>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val elementsByPlan: StateFlow<Map<Long, List<CadElement>>> = repository.allCadElements
        .map { list -> list.groupBy { it.projectId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val electricalProjectNames: StateFlow<Map<Long, String>> = repository.allElectricalProjects
        .map { list -> list.associate { it.id to it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun createPlan(
        name: String,
        client: String,
        address: String,
        city: String,
        department: String,
        country: String,
        date: String,
        scale: String,
        unit: String,
        observations: String,
        designer: String,
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val defaultDesigner = designer.ifBlank { settings.value.creatorProfile.displayName }
            val plan = Project(
                name = name.ifBlank { "Plano Eléctrico Sin Nombre" },
                client = client,
                address = address,
                city = city,
                department = department,
                country = country,
                date = date,
                scale = scale.ifBlank { "1:50" },
                unitOfMeasure = unit.ifBlank { "m" },
                observations = observations,
                designer = defaultDesigner,
                updatedAt = System.currentTimeMillis()
            )
            val id = repository.insertProject(plan)
            onCreated(id)
        }
    }

    fun deletePlan(plan: Project) {
        viewModelScope.launch {
            repository.deleteElementsByProjectId(plan.id)
            repository.deleteProject(plan)
        }
    }

    fun exportPlanFile(context: Context, planId: Long) {
        viewModelScope.launch {
            ProjectSharingManager.exportPlan(context, repository, planId)
        }
    }

    fun importDocument(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = ProjectSharingManager.importDocument(context, repository, uri)
            Toast.makeText(
                context,
                if (result != null) "Importado correctamente" else "No se pudo importar el archivo .electrocad",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
