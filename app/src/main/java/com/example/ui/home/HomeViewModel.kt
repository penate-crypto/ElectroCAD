package com.example.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*

enum class RecentDocType(val label: String) {
    PLAN("Plano"),
    LOAD_SCHEDULE("Cuadro de carga"),
    BUDGET("Presupuesto"),
    PROJECT("Proyecto")
}

data class RecentDocumentItem(
    val id: Long,
    val title: String,
    val subtitle: String,
    val type: RecentDocType,
    val updatedAt: Long
)

data class HomeUiState(
    val userName: String = "Electricista",
    val plansCount: Int = 0,
    val calculationsCount: Int = 0,
    val loadSchedulesCount: Int = 0,
    val budgetsCount: Int = 0,
    val projectsCount: Int = 0,
    val recentDocs: List<RecentDocumentItem> = emptyList()
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = CadRepository(AppDatabase.getDatabase(application))
    private val settingsRepository = AppSettingsRepository.getInstance(application)

    val uiState: StateFlow<HomeUiState> = combine(
        settingsRepository.settingsFlow,
        repository.allProjects,
        repository.allLoadSchedules,
        repository.allBudgets,
        repository.allElectricalProjects,
        repository.allCalculations
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val settings = arr[0] as AppSettings
        @Suppress("UNCHECKED_CAST")
        val plans = arr[1] as List<Project>
        @Suppress("UNCHECKED_CAST")
        val schedules = arr[2] as List<LoadSchedule>
        @Suppress("UNCHECKED_CAST")
        val budgets = arr[3] as List<Budget>
        @Suppress("UNCHECKED_CAST")
        val projects = arr[4] as List<ElectricalProject>
        @Suppress("UNCHECKED_CAST")
        val calculations = arr[5] as List<CalculationRecord>

        val recents = buildList {
            plans.forEach { p ->
                add(
                    RecentDocumentItem(
                        id = p.id,
                        title = p.name,
                        subtitle = p.client.ifBlank { "Escala ${p.scale}" },
                        type = RecentDocType.PLAN,
                        updatedAt = p.updatedAt
                    )
                )
            }
            schedules.forEach { s ->
                add(
                    RecentDocumentItem(
                        id = s.id,
                        title = s.name,
                        subtitle = s.client.ifBlank { "${s.cabinetSize} espacios" },
                        type = RecentDocType.LOAD_SCHEDULE,
                        updatedAt = s.updatedAt
                    )
                )
            }
            budgets.forEach { b ->
                add(
                    RecentDocumentItem(
                        id = b.id,
                        title = b.name,
                        subtitle = b.client.ifBlank { b.currency },
                        type = RecentDocType.BUDGET,
                        updatedAt = b.updatedAt
                    )
                )
            }
            projects.forEach { ep ->
                add(
                    RecentDocumentItem(
                        id = ep.id,
                        title = ep.name,
                        subtitle = ep.client.ifBlank { "Proyecto integral" },
                        type = RecentDocType.PROJECT,
                        updatedAt = ep.updatedAt
                    )
                )
            }
        }.sortedByDescending { it.updatedAt }.take(5)

        HomeUiState(
            userName = settings.creatorProfile.displayName,
            plansCount = plans.size,
            calculationsCount = calculations.size,
            loadSchedulesCount = schedules.size,
            budgetsCount = budgets.size,
            projectsCount = projects.size,
            recentDocs = recents
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())
}
