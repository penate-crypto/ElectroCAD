package com.example.ui.calculator

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.CadRepository
import com.example.data.CalculationRecord
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CalculatorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = CadRepository(AppDatabase.getDatabase(application))

    val history: StateFlow<List<CalculationRecord>> = repository.getCalculationHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveRecord(
        toolId: String,
        toolTitle: String,
        inputsSummary: String,
        resultSummary: String,
        formulaUsed: String
    ) {
        viewModelScope.launch {
            repository.insertCalculationRecord(
                CalculationRecord(
                    toolId = toolId,
                    toolTitle = toolTitle,
                    inputsSummary = inputsSummary,
                    resultSummary = resultSummary,
                    formulaUsed = formulaUsed
                )
            )
        }
    }

    fun deleteRecord(record: CalculationRecord) {
        viewModelScope.launch {
            repository.deleteCalculationRecord(record)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearCalculationHistory()
        }
    }
}
