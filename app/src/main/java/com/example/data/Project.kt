package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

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
    val unitOfMeasure: String = "m", // "m" for meters, "ft" for feet
    val observations: String = "",
    val designer: String = ""
)
