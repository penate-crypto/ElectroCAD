package com.example.ui.budget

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

class BudgetsListViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = CadRepository(AppDatabase.getDatabase(application))

    val budgets: StateFlow<List<Budget>> = repository.allBudgets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalsByBudget: StateFlow<Map<Long, Double>> = combine(
        repository.allBudgets,
        repository.allProjectMaterials,
        repository.allProjectLabor
    ) { allB, mats, labs ->
        val matsByB = mats.groupBy { it.budgetId }
        val labsByB = labs.groupBy { it.budgetId }
        allB.associate { b ->
            val matSub = matsByB[b.id].orEmpty().sumOf { it.quantity * it.priceUnit }
            val labSub = labsByB[b.id].orEmpty().sumOf { it.quantity * it.rateUnit }
            val gross = matSub + labSub
            val afterDisc = gross - gross * (b.discountPercent / 100.0)
            val grand = afterDisc + afterDisc * (b.taxPercent / 100.0)
            b.id to grand
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val electricalProjectNames: StateFlow<Map<Long, String>> = repository.allElectricalProjects
        .map { list -> list.associate { it.id to it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    init {
        viewModelScope.launch { repository.checkAndSeedCatalog() }
    }

    fun createBudget(
        name: String,
        client: String,
        address: String,
        validityDays: Int,
        currency: String,
        taxPercent: Double,
        discountPercent: Double,
        observations: String,
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val id = repository.insertBudget(
                Budget(
                    name = name.ifBlank { "Presupuesto Eléctrico" },
                    client = client,
                    address = address,
                    date = today,
                    validityDays = validityDays.coerceAtLeast(1),
                    currency = currency.ifBlank { "USD" },
                    taxPercent = taxPercent.coerceAtLeast(0.0),
                    discountPercent = discountPercent.coerceIn(0.0, 100.0),
                    observations = observations,
                    updatedAt = System.currentTimeMillis()
                )
            )
            onCreated(id)
        }
    }

    fun deleteBudget(budget: Budget) {
        viewModelScope.launch {
            repository.deleteMaterialsByBudgetId(budget.id)
            repository.deleteLaborByBudgetId(budget.id)
            repository.deleteBudget(budget)
        }
    }

    fun exportBudgetFile(context: Context, budgetId: Long) {
        viewModelScope.launch {
            ProjectSharingManager.exportBudget(context, repository, budgetId)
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
