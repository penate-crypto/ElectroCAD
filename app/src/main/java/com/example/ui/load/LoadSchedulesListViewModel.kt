package com.example.ui.load

import android.app.Application
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LoadSchedulesListViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = CadRepository(AppDatabase.getDatabase(application))

    val schedules: StateFlow<List<LoadSchedule>> = repository.allLoadSchedules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val circuitsBySchedule: StateFlow<Map<Long, List<LoadCircuit>>> = repository.allLoadCircuits
        .map { list -> list.groupBy { it.scheduleId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val electricalProjectNames: StateFlow<Map<Long, String>> = repository.allElectricalProjects
        .map { list -> list.associate { it.id to it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun createSchedule(
        name: String,
        client: String,
        address: String,
        systemType: String,
        cabinetSize: Int,
        brand: String,
        isEmbedded: Boolean,
        reservePercent: Float,
        demandFactor: Float,
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val id = repository.insertSchedule(
                LoadSchedule(
                    name = name.ifBlank { "Cuadro de Carga" },
                    client = client,
                    address = address,
                    date = today,
                    systemType = systemType,
                    cabinetSize = cabinetSize,
                    mainBreakerBrand = brand.ifBlank { "Square D" },
                    isEmbedded = isEmbedded,
                    reservePercent = reservePercent,
                    demandFactor = demandFactor,
                    updatedAt = System.currentTimeMillis()
                )
            )
            onCreated(id)
        }
    }

    fun deleteSchedule(schedule: LoadSchedule) {
        viewModelScope.launch {
            repository.deleteCircuitsByScheduleId(schedule.id)
            repository.deleteSchedule(schedule)
        }
    }

    fun exportScheduleFile(context: Context, scheduleId: Long) {
        viewModelScope.launch {
            ProjectSharingManager.exportLoadSchedule(context, repository, scheduleId)
        }
    }

    fun importDocument(context: Context, uri: Uri) {
        viewModelScope.launch {
            val res = ProjectSharingManager.importDocument(context, repository, uri)
            Toast.makeText(
                context,
                if (res != null) "Archivo importado correctamente" else "No se pudo importar el archivo",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
