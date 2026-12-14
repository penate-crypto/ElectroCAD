package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "load_schedules")
data class LoadSchedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null, // Optional link to ElectricalProject.id (null = standalone)
    val name: String = "",
    val client: String = "",
    val address: String = "",
    val date: String = "",
    val systemType: String = "MONOFASICO_120_240", // "MONOFASICO_120_240" or "TRIFASICO"
    val reservePercent: Float = 30f,
    val demandFactor: Float = 0.70f,
    val isEmbedded: Boolean = true,
    val cabinetSize: Int = 12,
    val mainBreakerBrand: String = "Square D",
    val pdfStyleJson: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
