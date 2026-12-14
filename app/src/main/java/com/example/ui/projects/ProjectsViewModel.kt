package com.example.ui.projects

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.CadRepository
import com.example.data.Project
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProjectsViewModel(application: Application) : AndroidViewModel(application) {
    val repository: CadRepository

    val allProjects: StateFlow<List<Project>>

    init {
        val database = AppDatabase.getDatabase(application)
        repository = CadRepository(database)

        allProjects = repository.getAllProjects()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )
    }

    fun createProject(
        name: String,
        client: String,
        address: String,
        city: String,
        department: String,
        country: String,
        date: String,
        scale: String,
        unitOfMeasure: String,
        observations: String,
        designer: String,
        onSuccess: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val project = Project(
                name = name.ifEmpty { "Proyecto Nuevo" },
                client = client.ifEmpty { "Cliente General" },
                address = address.ifEmpty { "Dirección" },
                city = city.ifEmpty { "Ciudad" },
                department = department.ifEmpty { "Departamento" },
                country = country.ifEmpty { "País" },
                date = date.ifEmpty { "2026-07-15" },
                scale = scale.ifEmpty { "1:50" },
                unitOfMeasure = unitOfMeasure.ifEmpty { "m" },
                observations = observations,
                designer = designer.ifEmpty { "Diseñador General" }
            )
            val newId = repository.insertProject(project)
            onSuccess(newId)
        }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch {
            repository.deleteElementsByProjectId(project.id)
            repository.deleteProject(project)
        }
    }

    fun exportProject(context: android.content.Context, projectId: Long) {
        viewModelScope.launch {
            com.example.data.ProjectSharingManager.exportProject(context, repository, projectId)
        }
    }

    fun importProject(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch {
            com.example.data.ProjectSharingManager.importProject(context, repository, uri)
        }
    }
}
