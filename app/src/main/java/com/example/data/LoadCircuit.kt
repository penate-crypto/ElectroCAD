package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "load_circuits")
data class LoadCircuit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val circuitNumber: String,
    val spacesOccupied: Int,
    val poles: Int,
    val voltage: Int, // 120 or 240
    val numWires: Int, // 2 (for F+N) or 3 (for F+F+N / F+F+T) etc. (Prompt says: "Número de hilos (solo fases)")
    val installedLoad: Float, // VA
    val ampsPhaseA: Float,
    val ampsPhaseB: Float,
    val breakerSize: String, // Protection Breaker, e.g. "1x15A", "2x30A"
    val conductorSize: String, // Calibre, e.g. "12 AWG"
    val conductorColor: String, // Color, e.g. "Negro"
    val description: String,
    val breakerBrand: String = "Square D", // Brand, e.g. "Square D"
    val orderIndex: Int = 0,
    val isManualAmps: Boolean = false
)
