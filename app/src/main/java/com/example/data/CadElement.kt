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
    val symbolType: String = "", // "LAMP", "LED_LAMP", "WALL_LAMP", "FLUORESCENT", "SWITCH_SIMPLE", "SWITCH_DOUBLE", "SWITCH_3WAY", etc.
    val switchPositions: String = "EMPTY,EMPTY,EMPTY", // Legacy field preserved for backward compatibility
    val pointsJson: String = "", // For manual conduit lines (including curves), complex walls, or coordinates list
    val conduitCables: String = "", // "type|size|color|use|material;..."
    val controlLetters: String = "", // Lowercase control letters e.g. "a", "a,b"
    val powerWatts: Float = 0f, // Power rating in Watts/VA for load schedule integration
    val mountingHeight: String = "", // Mounting height e.g. "0.30", "1.20"
    val circuitNumber: String = "", // Assigned circuit number e.g. "1", "C-1"
    val conduitMount: String = "CEILING", // "CEILING" (solid line) or "FLOOR" (dashed line)
    val isHomeRun: Boolean = false // True when conduit terminates with arrowhead returning to panel
)
