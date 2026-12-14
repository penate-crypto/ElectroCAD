package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_symbols")
data class CustomSymbol(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String, // "ILUMINACION", "INTERRUPTORES", "TOMACORRIENTES", "DISPOSITIVOS_ESPECIALES", "CANALIZACION", "DISTRIBUCION"
    val pointsJson: String, // SVG or coordinate path representations
    val isUserCreated: Boolean = true
)
