package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

@JsonClass(generateAdapter = true)
data class SharedProjectContainer(
    val version: Int = 1,
    val project: SharedProjectDto,
    val elements: List<SharedElementDto>,
    val circuits: List<SharedCircuitDto>
)

@JsonClass(generateAdapter = true)
data class SharedProjectDto(
    val name: String,
    val client: String,
    val address: String,
    val city: String,
    val department: String,
    val country: String,
    val date: String,
    val scale: String,
    val unitOfMeasure: String,
    val observations: String,
    val designer: String
)

@JsonClass(generateAdapter = true)
data class SharedElementDto(
    val layer: String,
    val type: String,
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
    val color: String = "",
    val thickness: Float = 2f,
    val isLocked: Boolean = false,
    val symbolType: String = "",
    val switchPositions: String = "EMPTY,EMPTY,EMPTY",
    val pointsJson: String = "",
    val conduitCables: String = ""
)

@JsonClass(generateAdapter = true)
data class SharedCircuitDto(
    val circuitNumber: String,
    val spacesOccupied: Int,
    val poles: Int,
    val voltage: Int,
    val numWires: Int,
    val installedLoad: Float,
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

object ProjectSharingManager {
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(SharedProjectContainer::class.java)

    suspend fun exportProject(context: Context, repository: CadRepository, projectId: Long) {
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val project = repository.getProjectById(projectId).firstOrNull() ?: return@withContext
                val elements = repository.getElementsForProject(projectId).firstOrNull() ?: emptyList()
                val circuits = repository.getCircuitsForProject(projectId).firstOrNull() ?: emptyList()

                val container = SharedProjectContainer(
                    version = 1,
                    project = SharedProjectDto(
                        name = project.name,
                        client = project.client,
                        address = project.address,
                        city = project.city,
                        department = project.department,
                        country = project.country,
                        date = project.date,
                        scale = project.scale,
                        unitOfMeasure = project.unitOfMeasure,
                        observations = project.observations,
                        designer = project.designer
                    ),
                    elements = elements.map {
                        SharedElementDto(
                            layer = it.layer,
                            type = it.type,
                            x1 = it.x1,
                            y1 = it.y1,
                            x2 = it.x2,
                            y2 = it.y2,
                            rotation = it.rotation,
                            scale = it.scale,
                            name = it.name,
                            description = it.description,
                            tag = it.tag,
                            notes = it.notes,
                            color = it.color,
                            thickness = it.thickness,
                            isLocked = it.isLocked,
                            symbolType = it.symbolType,
                            switchPositions = it.switchPositions,
                            pointsJson = it.pointsJson,
                            conduitCables = it.conduitCables
                        )
                    },
                    circuits = circuits.map {
                        SharedCircuitDto(
                            circuitNumber = it.circuitNumber,
                            spacesOccupied = it.spacesOccupied,
                            poles = it.poles,
                            voltage = it.voltage,
                            numWires = it.numWires,
                            installedLoad = it.installedLoad,
                            ampsPhaseA = it.ampsPhaseA,
                            ampsPhaseB = it.ampsPhaseB,
                            breakerSize = it.breakerSize,
                            conductorSize = it.conductorSize,
                            conductorColor = it.conductorColor,
                            description = it.description,
                            breakerBrand = it.breakerBrand,
                            orderIndex = it.orderIndex,
                            isManualAmps = it.isManualAmps
                        )
                    }
                )

                val jsonString = adapter.toJson(container)
                val safeName = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val filename = "Proyecto_${safeName}.electrocad"

                val cacheDir = File(context.cacheDir, "exports")
                if (!cacheDir.exists()) cacheDir.mkdirs()

                val file = File(cacheDir, filename)
                FileOutputStream(file).use { out ->
                    out.write(jsonString.toByteArray(Charsets.UTF_8))
                }

                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    shareFile(context, file)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    Toast.makeText(context, "Error al exportar: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun shareFile(context: Context, file: File) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Proyecto ElectroCAD: " + file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(intent, "Compartir Proyecto ElectroCAD"))
    }

    suspend fun importProject(context: Context, repository: CadRepository, uri: Uri): Boolean {
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext false
                val jsonString = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val container = adapter.fromJson(jsonString) ?: return@withContext false

                val projectDto = container.project
                val projectEntity = Project(
                    id = 0L,
                    name = projectDto.name,
                    client = projectDto.client,
                    address = projectDto.address,
                    city = projectDto.city,
                    department = projectDto.department,
                    country = projectDto.country,
                    date = projectDto.date,
                    scale = projectDto.scale,
                    unitOfMeasure = projectDto.unitOfMeasure,
                    observations = projectDto.observations,
                    designer = projectDto.designer
                )

                val newProjectId = repository.insertProject(projectEntity)

                val elements = container.elements.map {
                    CadElement(
                        id = 0L,
                        projectId = newProjectId,
                        layer = it.layer,
                        type = it.type,
                        x1 = it.x1,
                        y1 = it.y1,
                        x2 = it.x2,
                        y2 = it.y2,
                        rotation = it.rotation,
                        scale = it.scale,
                        name = it.name,
                        description = it.description,
                        tag = it.tag,
                        notes = it.notes,
                        color = it.color,
                        thickness = it.thickness,
                        isLocked = it.isLocked,
                        symbolType = it.symbolType,
                        switchPositions = it.switchPositions,
                        pointsJson = it.pointsJson,
                        conduitCables = it.conduitCables
                    )
                }
                repository.insertElements(elements)

                val circuits = container.circuits.map {
                    LoadCircuit(
                        id = 0L,
                        projectId = newProjectId,
                        circuitNumber = it.circuitNumber,
                        spacesOccupied = it.spacesOccupied,
                        poles = it.poles,
                        voltage = it.voltage,
                        numWires = it.numWires,
                        installedLoad = it.installedLoad,
                        ampsPhaseA = it.ampsPhaseA,
                        ampsPhaseB = it.ampsPhaseB,
                        breakerSize = it.breakerSize,
                        conductorSize = it.conductorSize,
                        conductorColor = it.conductorColor,
                        description = it.description,
                        breakerBrand = it.breakerBrand,
                        orderIndex = it.orderIndex,
                        isManualAmps = it.isManualAmps
                    )
                }
                repository.insertCircuits(circuits)

                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    Toast.makeText(context, "¡Proyecto '${projectDto.name}' importado con éxito!", Toast.LENGTH_LONG).show()
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    Toast.makeText(context, "Error al importar: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
                false
            }
        }
    }
}
