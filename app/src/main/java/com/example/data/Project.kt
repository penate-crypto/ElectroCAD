package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Represents a CAD electrical plan document (stored in the `projects` table for v6/v7 compatibility).
 * When [electricalProjectId] is null, the plan is standalone; otherwise it belongs to an [ElectricalProject].
 */
@Entity(tableName = "projects")
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val client: String,
    val address: String,
    val city: String,
    val department: String,
    val country: String,
    val date: String,
    val scale: String = "1:50",
    val unitOfMeasure: String = "m",
    val observations: String = "",
    val designer: String = "",
    val electricalProjectId: Long? = null,
    val pdfStyleJson: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Top-level integrated project uniting a CAD Plan, a Load Schedule, and a Budget into a 3-step workflow.
 */
@Entity(tableName = "electrical_projects")
data class ElectricalProject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val client: String,
    val address: String,
    val city: String,
    val department: String,
    val country: String,
    val date: String,
    val scale: String = "1:50",
    val planId: Long? = null,
    val loadScheduleId: Long? = null,
    val budgetId: Long? = null,
    val pdfStyleJson: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Saved electrical calculation history record.
 */
@Entity(tableName = "calculation_history")
data class CalculationRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val toolId: String,
    val toolTitle: String,
    val inputsSummary: String,
    val resultSummary: String,
    val formulaUsed: String,
    val timestamp: Long = System.currentTimeMillis()
)
