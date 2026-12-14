package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cad_elements")
data class CadElement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val layer: String, // "Architecture", "Conduit", "Lighting", "Outlets", "Switches", "Text", "Dimensions", "References"
    val type: String,  // "WALL", "DOOR", "WINDOW", "COLUMN", "ROOM_LABEL", "STAIRS", "TEXT", "DIMENSION", "SYMBOL", "CONDUIT"
    val x1: Float,
    val y1: Float,
    val x2: Float = 0f,
    val y2: Float = 0f,
    val rotation: Float = 0f,
    val scale: Float = 1f,
    val name: String = "",
    val description: String = "",
    val tag: String = "",
    val notes: String = "",
    val color: String = "", // Hex string, e.g. "#FF0000". If empty, uses layer color.
    val thickness: Float = 2f,
    val isLocked: Boolean = false,
    val symbolType: String = "", // "LAMP", "LED_LAMP", "REFLECTOR", "EMERGENCY_LAMP", "CEILING_FAN", "WALL_FAN", "EXTRACTOR", etc.
    val switchPositions: String = "EMPTY,EMPTY,EMPTY", // 3 switch box positions config e.g., "SIMPLE,THREE_WAY,EMPTY"
    val pointsJson: String = "", // For manual conduit lines (including curves), complex walls, or coordinates list
    val conduitCables: String = "" // "type|color|use;type|color|use;..."
)
