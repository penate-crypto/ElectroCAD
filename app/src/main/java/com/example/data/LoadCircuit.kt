package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "load_circuits")
data class LoadCircuit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scheduleId: Long = 0,
    val projectId: Long? = null,
    val circuitNumber: String,
    val spacesOccupied: Int,
    val poles: Int,
    val voltage: Int, // 120, 208, 240
    val numWires: Int,
    val installedLoad: Float, // VA
    val ampsPhaseA: Float,
    val ampsPhaseB: Float,
    val breakerSize: String,
    val conductorSize: String,
    val conductorColor: String,
    val description: String,
    val breakerBrand: String = "Square D",
    val orderIndex: Int = 0,
    val isManualAmps: Boolean = false
)
