package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "load_schedules")
data class LoadSchedule(
    @PrimaryKey val projectId: Long,
    val reservePercent: Float = 30f, // Initial configurable 30% or 50%
    val demandFactor: Float = 0.70f, // Editable, defaults to 0.70 (FD)
    val isEmbedded: Boolean = true, // true = Empotrada, false = Superficial
    val cabinetSize: Int = 12, // Spaces in the panel (e.g. 12, 16, 24, 30, 42)
    val mainBreakerBrand: String = "Square D" // Chosen brand for panel elements
)
