package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseMigrationTest {

    @Test
    fun resolveLegacySwitchTypeMapsHistoricalPositionsAccurately() {
        assertEquals("SWITCH_SIMPLE", AppDatabase.resolveLegacySwitchType("SIMPLE,EMPTY,EMPTY"))
        assertEquals("SWITCH_DOUBLE", AppDatabase.resolveLegacySwitchType("SIMPLE,SIMPLE,EMPTY"))
        assertEquals("SWITCH_TRIPLE", AppDatabase.resolveLegacySwitchType("SIMPLE,SIMPLE,SIMPLE"))
        assertEquals("SWITCH_3WAY", AppDatabase.resolveLegacySwitchType("THREE_WAY,EMPTY,EMPTY"))
        assertEquals("SWITCH_4WAY", AppDatabase.resolveLegacySwitchType("FOUR_WAY,EMPTY,EMPTY"))
        assertEquals("SWITCH_DIMMER", AppDatabase.resolveLegacySwitchType("DIMMER,EMPTY,EMPTY"))
        assertEquals("SWITCH_SIMPLE", AppDatabase.resolveLegacySwitchType("EMPTY,EMPTY,EMPTY"))
    }

    @Test
    fun migration6To7PreservesDataAndMigratesLegacySwitchBox() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v6_to_v7.db"
        context.deleteDatabase(dbName)

        val v6Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `cad_elements` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `projectId` INTEGER NOT NULL,
                                `layer` TEXT NOT NULL,
                                `type` TEXT NOT NULL,
                                `x1` REAL NOT NULL,
                                `y1` REAL NOT NULL,
                                `x2` REAL NOT NULL,
                                `y2` REAL NOT NULL,
                                `rotation` REAL NOT NULL,
                                `scale` REAL NOT NULL,
                                `name` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `tag` TEXT NOT NULL,
                                `notes` TEXT NOT NULL,
                                `color` TEXT NOT NULL,
                                `thickness` REAL NOT NULL,
                                `isLocked` INTEGER NOT NULL,
                                `symbolType` TEXT NOT NULL,
                                `switchPositions` TEXT NOT NULL,
                                `pointsJson` TEXT NOT NULL,
                                `conduitCables` TEXT NOT NULL
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val db = v6Helper.writableDatabase
        db.execSQL(
            """
            INSERT INTO cad_elements (
                id, projectId, layer, type, x1, y1, x2, y2, rotation, scale,
                name, description, tag, notes, color, thickness, isLocked,
                symbolType, switchPositions, pointsJson, conduitCables
            ) VALUES
            (1, 10, 'Lighting', 'SYMBOL', 100.0, 200.0, 0.0, 0.0, 0.0, 1.0, 'Luz Sala', '', 'L1', '', '', 2.0, 0, 'LAMP', 'EMPTY,EMPTY,EMPTY', '', ''),
            (2, 10, 'Switches', 'SYMBOL', 120.0, 220.0, 0.0, 0.0, 0.0, 1.0, 'Sw Doble', '', 'S2', '', '', 2.0, 0, 'SWITCH_BOX', 'SIMPLE,SIMPLE,EMPTY', '', ''),
            (3, 10, 'Switches', 'SYMBOL', 140.0, 240.0, 0.0, 0.0, 0.0, 1.0, 'Sw Escalera', '', 'S3', '', '', 2.0, 0, 'SWITCH_BOX', 'THREE_WAY,EMPTY,EMPTY', '', ''),
            (4, 10, 'Conduit', 'CONDUIT', 100.0, 200.0, 300.0, 200.0, 0.0, 1.0, 'C-1', '', '1/2', '', '', 2.0, 0, '', 'EMPTY,EMPTY,EMPTY', '', 'THHN|12 AWG|Negro|Fase|Cobre')
            """.trimIndent()
        )

        AppDatabase.MIGRATION_6_7.migrate(db)

        val rows = mutableMapOf<Long, Map<String, Any?>>()
        db.query("SELECT * FROM cad_elements ORDER BY id ASC").use { cursor ->
            val colNames = cursor.columnNames.toSet()
            assertTrue("controlLetters column missing", "controlLetters" in colNames)
            assertTrue("powerWatts column missing", "powerWatts" in colNames)
            assertTrue("mountingHeight column missing", "mountingHeight" in colNames)
            assertTrue("circuitNumber column missing", "circuitNumber" in colNames)
            assertTrue("conduitMount column missing", "conduitMount" in colNames)
            assertTrue("isHomeRun column missing", "isHomeRun" in colNames)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow("id"))
                rows[id] = mapOf(
                    "symbolType" to cursor.getString(cursor.getColumnIndexOrThrow("symbolType")),
                    "name" to cursor.getString(cursor.getColumnIndexOrThrow("name")),
                    "controlLetters" to cursor.getString(cursor.getColumnIndexOrThrow("controlLetters")),
                    "powerWatts" to cursor.getFloat(cursor.getColumnIndexOrThrow("powerWatts")),
                    "mountingHeight" to cursor.getString(cursor.getColumnIndexOrThrow("mountingHeight")),
                    "circuitNumber" to cursor.getString(cursor.getColumnIndexOrThrow("circuitNumber")),
                    "conduitMount" to cursor.getString(cursor.getColumnIndexOrThrow("conduitMount")),
                    "isHomeRun" to cursor.getInt(cursor.getColumnIndexOrThrow("isHomeRun"))
                )
            }
        }

        assertEquals(4, rows.size)
        assertEquals("LAMP", rows[1L]?.get("symbolType"))
        assertEquals("Luz Sala", rows[1L]?.get("name"))
        assertEquals("SWITCH_DOUBLE", rows[2L]?.get("symbolType"))
        assertEquals("SWITCH_3WAY", rows[3L]?.get("symbolType"))
        assertEquals("CEILING", rows[4L]?.get("conduitMount"))
        assertEquals(0, rows[4L]?.get("isHomeRun"))
        assertEquals("", rows[1L]?.get("controlLetters"))

        db.close()
        v6Helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun migration6To7To8PreservesAllDataLosslessly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v6_to_v8.db"
        context.deleteDatabase(dbName)

        val v6Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `projects` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `name` TEXT NOT NULL,
                                `client` TEXT NOT NULL,
                                `address` TEXT NOT NULL,
                                `city` TEXT NOT NULL,
                                `department` TEXT NOT NULL,
                                `country` TEXT NOT NULL,
                                `date` TEXT NOT NULL,
                                `scale` TEXT NOT NULL,
                                `designer` TEXT NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `cad_elements` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `projectId` INTEGER NOT NULL,
                                `layer` TEXT NOT NULL,
                                `type` TEXT NOT NULL,
                                `x1` REAL NOT NULL,
                                `y1` REAL NOT NULL,
                                `x2` REAL NOT NULL,
                                `y2` REAL NOT NULL,
                                `rotation` REAL NOT NULL,
                                `scale` REAL NOT NULL,
                                `name` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `tag` TEXT NOT NULL,
                                `notes` TEXT NOT NULL,
                                `color` TEXT NOT NULL,
                                `thickness` REAL NOT NULL,
                                `isLocked` INTEGER NOT NULL,
                                `symbolType` TEXT NOT NULL,
                                `switchPositions` TEXT NOT NULL,
                                `pointsJson` TEXT NOT NULL,
                                `conduitCables` TEXT NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `load_schedules` (
                                `projectId` INTEGER PRIMARY KEY NOT NULL,
                                `reservePercent` REAL NOT NULL,
                                `demandFactor` REAL NOT NULL,
                                `isEmbedded` INTEGER NOT NULL,
                                `cabinetSize` INTEGER NOT NULL,
                                `mainBreakerBrand` TEXT NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `load_circuits` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `projectId` INTEGER NOT NULL,
                                `circuitNumber` TEXT NOT NULL,
                                `spacesOccupied` INTEGER NOT NULL,
                                `poles` INTEGER NOT NULL,
                                `voltage` INTEGER NOT NULL,
                                `numWires` INTEGER NOT NULL,
                                `installedLoad` REAL NOT NULL,
                                `ampsPhaseA` REAL NOT NULL,
                                `ampsPhaseB` REAL NOT NULL,
                                `breakerSize` TEXT NOT NULL,
                                `conductorSize` TEXT NOT NULL,
                                `conductorColor` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `breakerBrand` TEXT NOT NULL,
                                `orderIndex` INTEGER NOT NULL,
                                `isManualAmps` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `project_budget_configs` (
                                `projectId` INTEGER PRIMARY KEY NOT NULL,
                                `discountPercent` REAL NOT NULL,
                                `taxPercent` REAL NOT NULL,
                                `wastePercent` REAL NOT NULL,
                                `observations` TEXT NOT NULL,
                                `includeInGeneralExport` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `project_materials` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `projectId` INTEGER NOT NULL,
                                `code` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `category` TEXT NOT NULL,
                                `unit` TEXT NOT NULL,
                                `quantity` REAL NOT NULL,
                                `priceUnit` REAL NOT NULL,
                                `isAutoGenerated` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `project_labor` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `projectId` INTEGER NOT NULL,
                                `code` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `category` TEXT NOT NULL,
                                `unit` TEXT NOT NULL,
                                `quantity` REAL NOT NULL,
                                `rateUnit` REAL NOT NULL,
                                `isAutoGenerated` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val db = v6Helper.writableDatabase
        db.execSQL(
            """
            INSERT INTO projects (id, name, client, address, city, department, country, date, scale, designer)
            VALUES (10, 'Casa Histórica', 'Ing. Pérez', 'Av. Central 45', 'San Salvador', 'SS', 'El Salvador', '2026-01-15', '1:50', 'M. Torres')
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO cad_elements (
                id, projectId, layer, type, x1, y1, x2, y2, rotation, scale,
                name, description, tag, notes, color, thickness, isLocked,
                symbolType, switchPositions, pointsJson, conduitCables
            ) VALUES (1, 10, 'Switches', 'SYMBOL', 120.0, 220.0, 0.0, 0.0, 0.0, 1.0, 'Sw Doble', '', 'S2', '', '', 2.0, 0, 'SWITCH_BOX', 'SIMPLE,SIMPLE,EMPTY', '', '')
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO load_schedules (projectId, reservePercent, demandFactor, isEmbedded, cabinetSize, mainBreakerBrand)
            VALUES (10, 25.0, 0.80, 1, 12, 'Square D')
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO load_circuits (
                id, projectId, circuitNumber, spacesOccupied, poles, voltage, numWires,
                installedLoad, ampsPhaseA, ampsPhaseB, breakerSize, conductorSize, conductorColor,
                description, breakerBrand, orderIndex, isManualAmps
            ) VALUES (1, 10, 'C-1', 1, 1, 120, 2, 1200.0, 10.0, 0.0, '1x15A', '14 AWG', 'Negro', 'Iluminación', 'Square D', 1, 0)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO project_budget_configs (projectId, discountPercent, taxPercent, wastePercent, observations, includeInGeneralExport)
            VALUES (10, 5.0, 13.0, 10.0, 'Incluye pruebas', 1)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO project_materials (id, projectId, code, description, category, unit, quantity, priceUnit, isAutoGenerated)
            VALUES (1, 10, 'MAT-01', 'Cable THHN #12', 'Conductores', 'm', 100.0, 0.85, 0)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO project_labor (id, projectId, code, description, category, unit, quantity, rateUnit, isAutoGenerated)
            VALUES (1, 10, 'LAB-01', 'Tablero de 12 espacios', 'Tableros', 'u', 1.0, 110.0, 0)
            """.trimIndent()
        )

        // Execute v6 -> v7 -> v8 sequentially
        AppDatabase.MIGRATION_6_7.migrate(db)
        AppDatabase.MIGRATION_7_8.migrate(db)

        // Verify electrical_projects created and linked
        db.query("SELECT id, name, planId, loadScheduleId, budgetId FROM electrical_projects").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(10L, c.getLong(0))
            assertEquals("Casa Histórica", c.getString(1))
            assertEquals(10L, c.getLong(2))
            assertEquals(10L, c.getLong(3))
            assertEquals(10L, c.getLong(4))
        }

        // Verify standalone load_schedules & load_circuits preserved
        db.query("SELECT id, projectId, name, reservePercent, demandFactor FROM load_schedules").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(10L, c.getLong(0))
            assertEquals(10L, c.getLong(1))
            assertEquals("Casa Histórica", c.getString(2))
            assertEquals(25.0f, c.getFloat(3), 0.01f)
            assertEquals(0.80f, c.getFloat(4), 0.01f)
        }
        db.query("SELECT id, scheduleId, circuitNumber, installedLoad FROM load_circuits").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1L, c.getLong(0))
            assertEquals(10L, c.getLong(1))
            assertEquals("C-1", c.getString(2))
            assertEquals(1200.0f, c.getFloat(3), 0.01f)
        }

        // Verify standalone budgets, materials, and labor preserved
        db.query("SELECT id, projectId, name, discountPercent, taxPercent, observations FROM budgets").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(10L, c.getLong(0))
            assertEquals(10L, c.getLong(1))
            assertEquals("Casa Histórica", c.getString(2))
            assertEquals(5.0f, c.getFloat(3), 0.01f)
            assertEquals(13.0f, c.getFloat(4), 0.01f)
            assertEquals("Incluye pruebas", c.getString(5))
        }
        db.query("SELECT budgetId, code, quantity, priceUnit FROM project_materials").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(10L, c.getLong(0))
            assertEquals("MAT-01", c.getString(1))
            assertEquals(100.0f, c.getFloat(2), 0.01f)
            assertEquals(0.85f, c.getFloat(3), 0.01f)
        }
        db.query("SELECT budgetId, code, rateUnit FROM project_labor").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(10L, c.getLong(0))
            assertEquals("LAB-01", c.getString(1))
            assertEquals(110.0f, c.getFloat(2), 0.01f)
        }

        // Verify calculation_history table exists and accepts inserts
        db.execSQL(
            """
            INSERT INTO calculation_history (toolId, toolTitle, inputsSummary, resultSummary, formulaUsed, timestamp)
            VALUES ('ohm', 'Ley de Ohm', 'V=120V, R=12Ω', 'I=10 A', 'I = V / R', 1700000000000)
            """.trimIndent()
        )
        db.query("SELECT COUNT(*) FROM calculation_history").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }

        db.close()
        v6Helper.close()
        context.deleteDatabase(dbName)
    }
}
