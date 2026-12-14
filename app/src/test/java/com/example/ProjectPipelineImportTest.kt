package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies the end-to-end sequential import pipeline:
 * Plano eléctrico (CAD) -> Cuadro de Carga -> Presupuesto
 * including preservation of manual budget items across re-imports.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProjectPipelineImportTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: CadRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = CadRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun importPlanToLoadScheduleAndThenToBudgetPreservesManualItems() = runBlocking {
        // 1. Create Plan, LoadSchedule, Budget and parent ElectricalProject
        val planId = repo.insertProject(
            Project(
                name = "Residencia Test",
                client = "Cliente A",
                address = "Calle 1",
                city = "San Salvador",
                department = "SS",
                country = "El Salvador",
                date = "2026-12-14",
                scale = "1:50"
            )
        )
        val scheduleId = repo.insertSchedule(
            LoadSchedule(name = "Cuadro Residencia", client = "Cliente A")
        )
        val budgetId = repo.insertBudget(
            Budget(name = "Presupuesto Residencia", client = "Cliente A")
        )
        val projectId = repo.insertElectricalProject(
            ElectricalProject(
                name = "Residencia Test",
                client = "Cliente A",
                address = "Calle 1",
                city = "San Salvador",
                department = "SS",
                country = "El Salvador",
                date = "2026-12-14",
                planId = planId,
                loadScheduleId = scheduleId,
                budgetId = budgetId
            )
        )

        val cablesLights = "THHN|14 AWG|Negro|Fase|Cobre;THHN|14 AWG|Blanco|Neutro|Cobre;THHN|14 AWG|Amarillo|Retorno|Cobre"
        val cablesOutlets = "THHN|12 AWG|Negro|Fase|Cobre;THHN|12 AWG|Blanco|Neutro|Cobre;THHN|12 AWG|Verde|Tierra|Cobre"

        // Populate CAD plan with panel, lamps, switches, outlets, and conduits
        val elements = listOf(
            CadElement(projectId = planId, layer = "Switches", type = "SYMBOL", x1 = 100f, y1 = 100f, symbolType = "MAIN_PANEL", name = "TP"),
            CadElement(projectId = planId, layer = "Lighting", type = "SYMBOL", x1 = 200f, y1 = 200f, symbolType = "LAMP", controlLetters = "a", powerWatts = 60f, circuitNumber = "C-1"),
            CadElement(projectId = planId, layer = "Lighting", type = "SYMBOL", x1 = 300f, y1 = 200f, symbolType = "LAMP", controlLetters = "a", powerWatts = 60f, circuitNumber = "C-1"),
            CadElement(projectId = planId, layer = "Switches", type = "SYMBOL", x1 = 200f, y1 = 300f, symbolType = "SWITCH_SIMPLE", controlLetters = "a", circuitNumber = "C-1"),
            CadElement(projectId = planId, layer = "Outlets", type = "SYMBOL", x1 = 150f, y1 = 350f, symbolType = "OUTLET_DOUBLE", powerWatts = 180f, circuitNumber = "C-2"),
            CadElement(projectId = planId, layer = "Outlets", type = "SYMBOL", x1 = 350f, y1 = 350f, symbolType = "OUTLET_GFCI", powerWatts = 180f, circuitNumber = "C-2"),
            CadElement(projectId = planId, layer = "Outlets", type = "SYMBOL", x1 = 450f, y1 = 350f, symbolType = "OUTLET_240V", powerWatts = 3600f, circuitNumber = "C-3"),
            CadElement(projectId = planId, layer = "Conduit", type = "CONDUIT", x1 = 100f, y1 = 100f, x2 = 300f, y2 = 200f, tag = "1/2\" EMT", conduitCables = cablesLights),
            CadElement(projectId = planId, layer = "Conduit", type = "CONDUIT", x1 = 150f, y1 = 350f, x2 = 350f, y2 = 350f, tag = "3/4\" PVC", conduitCables = cablesOutlets)
        )
        elements.forEach { repo.insertElement(it) }

        // 2. Import Plan -> LoadSchedule
        val importedCircuits = ProjectPipelineImporter.importPlanToLoadSchedule(
            repository = repo,
            planId = planId,
            scheduleId = scheduleId,
            electricalProjectId = projectId
        )
        assertEquals(3, importedCircuits)

        val circuits = repo.getCircuitsForSchedule(scheduleId).first()
        assertEquals(3, circuits.size)

        val c1 = circuits.first { it.circuitNumber.contains("1") }
        val c2 = circuits.first { it.circuitNumber.contains("2") }
        val c3 = circuits.first { it.circuitNumber.contains("3") }
        assertEquals(120, c1.voltage)
        assertEquals(120, c2.voltage)
        assertEquals(240, c3.voltage)
        assertEquals(2, c3.poles)
        assertEquals(3600f, c3.installedLoad, 0.1f)
        assertEquals(360f, c2.installedLoad, 0.1f)

        // 3. Add a manual material & manual labor entry before importing into Budget
        repo.insertProjectMaterial(
            ProjectMaterial(
                budgetId = budgetId,
                projectId = projectId,
                code = "MANUAL-MAT-01",
                description = "Cinta aislante 3M manual",
                category = "Varios",
                unit = "Rollo",
                quantity = 4.0,
                priceUnit = 3.5,
                isAutoGenerated = false
            )
        )
        repo.insertProjectLabor(
            ProjectLabor(
                budgetId = budgetId,
                projectId = projectId,
                code = "MANUAL-LAB-01",
                description = "Supervisión especial manual",
                category = "Complementos",
                unit = "Visita",
                quantity = 1.0,
                rateUnit = 50.0,
                isAutoGenerated = false
            )
        )

        // 4. Import Plan + LoadSchedule -> Budget
        val (matCount, labCount) = ProjectPipelineImporter.importPlanAndScheduleToBudget(
            repository = repo,
            planId = planId,
            scheduleId = scheduleId,
            budgetId = budgetId,
            electricalProjectId = projectId
        )
        assertTrue("Expected auto-generated materials > 0, got $matCount", matCount > 0)
        assertTrue("Expected auto-generated labor > 0, got $labCount", labCount > 0)

        val materials = repo.getMaterialsForBudget(budgetId).first()
        val labor = repo.getLaborForBudget(budgetId).first()

        // Verify manual items were preserved intact
        assertTrue(materials.any { it.code == "MANUAL-MAT-01" && !it.isAutoGenerated && it.quantity == 4.0 })
        assertTrue(labor.any { it.code == "MANUAL-LAB-01" && !it.isAutoGenerated && it.rateUnit == 50.0 })

        // Verify auto-generated items include conduit, devices, breakers
        assertTrue(materials.any { it.isAutoGenerated && it.category.contains("Breaker", ignoreCase = true) || it.description.contains("Breaker", ignoreCase = true) })
        assertTrue(materials.any { it.isAutoGenerated && (it.description.contains("EMT", ignoreCase = true) || it.description.contains("PVC", ignoreCase = true) || it.description.contains("THHN", ignoreCase = true)) })

        // 5. Re-running import should not duplicate auto-generated items and still preserve manual items
        ProjectPipelineImporter.importPlanAndScheduleToBudget(
            repository = repo,
            planId = planId,
            scheduleId = scheduleId,
            budgetId = budgetId,
            electricalProjectId = projectId
        )
        val materialsAfterReimport = repo.getMaterialsForBudget(budgetId).first()
        assertEquals(materials.size, materialsAfterReimport.size)
        assertEquals(1, materialsAfterReimport.count { it.code == "MANUAL-MAT-01" })
    }
}
