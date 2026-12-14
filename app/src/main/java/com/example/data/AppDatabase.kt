package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC, id DESC")
    fun getAllProjects(): Flow<List<Project>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    fun getProjectById(id: Long): Flow<Project?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: Project): Long

    @Update
    suspend fun updateProject(project: Project)

    @Delete
    suspend fun deleteProject(project: Project)
}

@Dao
interface ElectricalProjectDao {
    @Query("SELECT * FROM electrical_projects ORDER BY updatedAt DESC, id DESC")
    fun getAllElectricalProjects(): Flow<List<ElectricalProject>>

    @Query("SELECT * FROM electrical_projects WHERE id = :id LIMIT 1")
    fun getElectricalProjectById(id: Long): Flow<ElectricalProject?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertElectricalProject(project: ElectricalProject): Long

    @Update
    suspend fun updateElectricalProject(project: ElectricalProject)

    @Delete
    suspend fun deleteElectricalProject(project: ElectricalProject)
}

@Dao
interface CalculationHistoryDao {
    @Query("SELECT * FROM calculation_history ORDER BY timestamp DESC LIMIT 50")
    fun getAllHistory(): Flow<List<CalculationRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: CalculationRecord): Long

    @Delete
    suspend fun deleteRecord(record: CalculationRecord)

    @Query("DELETE FROM calculation_history")
    suspend fun clearHistory()
}

@Dao
interface CadElementDao {
    @Query("SELECT * FROM cad_elements")
    fun getAllElements(): Flow<List<CadElement>>

    @Query("SELECT * FROM cad_elements WHERE projectId = :projectId")
    fun getElementsForProject(projectId: Long): Flow<List<CadElement>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertElement(element: CadElement): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertElements(elements: List<CadElement>)

    @Update
    suspend fun updateElement(element: CadElement)

    @Delete
    suspend fun deleteElement(element: CadElement)

    @Delete
    suspend fun deleteElements(elements: List<CadElement>)

    @Query("DELETE FROM cad_elements WHERE projectId = :projectId")
    suspend fun deleteElementsByProjectId(projectId: Long)
}

@Dao
interface CustomSymbolDao {
    @Query("SELECT * FROM custom_symbols ORDER BY name ASC")
    fun getAllCustomSymbols(): Flow<List<CustomSymbol>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomSymbol(symbol: CustomSymbol): Long

    @Delete
    suspend fun deleteCustomSymbol(symbol: CustomSymbol)
}

@Dao
interface LoadCircuitDao {
    @Query("SELECT * FROM load_circuits WHERE scheduleId = :scheduleId ORDER BY orderIndex ASC, id ASC")
    fun getCircuitsForSchedule(scheduleId: Long): Flow<List<LoadCircuit>>

    @Query("SELECT * FROM load_circuits WHERE projectId = :projectId ORDER BY orderIndex ASC, id ASC")
    fun getCircuitsForProject(projectId: Long): Flow<List<LoadCircuit>>

    @Query("SELECT * FROM load_circuits")
    fun getAllCircuits(): Flow<List<LoadCircuit>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCircuit(circuit: LoadCircuit): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCircuits(circuits: List<LoadCircuit>)

    @Update
    suspend fun updateCircuit(circuit: LoadCircuit)

    @Delete
    suspend fun deleteCircuit(circuit: LoadCircuit)

    @Query("DELETE FROM load_circuits WHERE scheduleId = :scheduleId")
    suspend fun deleteCircuitsByScheduleId(scheduleId: Long)

    @Query("DELETE FROM load_circuits WHERE projectId = :projectId")
    suspend fun deleteCircuitsByProjectId(projectId: Long)
}

@Dao
interface LoadScheduleDao {
    @Query("SELECT * FROM load_schedules ORDER BY updatedAt DESC, id DESC")
    fun getAllSchedules(): Flow<List<LoadSchedule>>

    @Query("SELECT * FROM load_schedules WHERE id = :id LIMIT 1")
    fun getScheduleById(id: Long): Flow<LoadSchedule?>

    @Query("SELECT * FROM load_schedules WHERE projectId = :projectId LIMIT 1")
    fun getScheduleForProject(projectId: Long): Flow<LoadSchedule?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: LoadSchedule): Long

    @Update
    suspend fun updateSchedule(schedule: LoadSchedule)

    @Delete
    suspend fun deleteSchedule(schedule: LoadSchedule)

    @Query("DELETE FROM load_schedules WHERE id = :id")
    suspend fun deleteScheduleById(id: Long)

    @Query("DELETE FROM load_schedules WHERE projectId = :projectId")
    suspend fun deleteScheduleByProjectId(projectId: Long)
}

@Database(
    entities = [
        Project::class,
        ElectricalProject::class,
        CadElement::class,
        CustomSymbol::class,
        LoadCircuit::class,
        LoadSchedule::class,
        MaterialCatalogItem::class,
        LaborRateItem::class,
        Budget::class,
        ProjectMaterial::class,
        ProjectLabor::class,
        CalculationRecord::class
    ],
    version = 8,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun electricalProjectDao(): ElectricalProjectDao
    abstract fun calculationHistoryDao(): CalculationHistoryDao
    abstract fun cadElementDao(): CadElementDao
    abstract fun customSymbolDao(): CustomSymbolDao
    abstract fun loadCircuitDao(): LoadCircuitDao
    abstract fun loadScheduleDao(): LoadScheduleDao
    abstract fun budgetDao(): BudgetDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Migrates schema from version 6 to version 7 without data loss:
         * - Adds unifilar metadata columns to `cad_elements`
         * - Converts legacy `SWITCH_BOX` + `switchPositions` records to explicit switch symbol types
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cad_elements ADD COLUMN controlLetters TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cad_elements ADD COLUMN powerWatts REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE cad_elements ADD COLUMN mountingHeight TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cad_elements ADD COLUMN circuitNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cad_elements ADD COLUMN conduitMount TEXT NOT NULL DEFAULT 'CEILING'")
                db.execSQL("ALTER TABLE cad_elements ADD COLUMN isHomeRun INTEGER NOT NULL DEFAULT 0")

                val updates = mutableListOf<Pair<Long, String>>()
                db.query(
                    "SELECT id, symbolType, switchPositions FROM cad_elements WHERE type = 'SYMBOL' AND symbolType = 'SWITCH_BOX'"
                ).use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow("id")
                    val posIdx = cursor.getColumnIndexOrThrow("switchPositions")
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idIdx)
                        val rawPositions = cursor.getString(posIdx).orEmpty()
                        updates.add(id to resolveLegacySwitchType(rawPositions))
                    }
                }
                updates.forEach { (id, newType) ->
                    db.execSQL(
                        "UPDATE cad_elements SET symbolType = ? WHERE id = ?",
                        arrayOf<Any>(newType, id)
                    )
                }
            }
        }

        /**
         * Migrates schema from version 7 to version 8 without data loss:
         * - Makes `load_schedules` and `budgets` first-class standalone entities with optional `projectId`
         * - Adds `electrical_projects` uniting each existing plan + load schedule + budget
         * - Adds `calculation_history` for the Electrical Calculator
         * - Preserves 100% of existing projects, elements, schedules, circuits, materials, and labor
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()

                // 1. Add link & PDF metadata columns to `projects` (CAD Plans)
                db.execSQL("ALTER TABLE projects ADD COLUMN electricalProjectId INTEGER")
                db.execSQL("ALTER TABLE projects ADD COLUMN pdfStyleJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE projects ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT $now")

                // 2. Create `electrical_projects` table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `electrical_projects` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `client` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `city` TEXT NOT NULL,
                        `department` TEXT NOT NULL,
                        `country` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `scale` TEXT NOT NULL,
                        `planId` INTEGER,
                        `loadScheduleId` INTEGER,
                        `budgetId` INTEGER,
                        `pdfStyleJson` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                // 3. Create `calculation_history` table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `calculation_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `toolId` TEXT NOT NULL,
                        `toolTitle` TEXT NOT NULL,
                        `inputsSummary` TEXT NOT NULL,
                        `resultSummary` TEXT NOT NULL,
                        `formulaUsed` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                // 4. Rebuild `load_schedules` with auto-generated `id` and optional `projectId`
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `load_schedules_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `projectId` INTEGER,
                        `name` TEXT NOT NULL,
                        `client` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `systemType` TEXT NOT NULL,
                        `reservePercent` REAL NOT NULL,
                        `demandFactor` REAL NOT NULL,
                        `isEmbedded` INTEGER NOT NULL,
                        `cabinetSize` INTEGER NOT NULL,
                        `mainBreakerBrand` TEXT NOT NULL,
                        `pdfStyleJson` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `load_schedules_new` (
                        `id`, `projectId`, `name`, `client`, `address`, `date`, `systemType`,
                        `reservePercent`, `demandFactor`, `isEmbedded`, `cabinetSize`, `mainBreakerBrand`,
                        `pdfStyleJson`, `updatedAt`
                    )
                    SELECT
                        ls.projectId,
                        ls.projectId,
                        COALESCE(p.name, 'Cuadro de Carga'),
                        COALESCE(p.client, ''),
                        COALESCE(p.address, ''),
                        COALESCE(p.date, ''),
                        'MONOFASICO_120_240',
                        ls.reservePercent,
                        ls.demandFactor,
                        ls.isEmbedded,
                        ls.cabinetSize,
                        ls.mainBreakerBrand,
                        '',
                        $now
                    FROM `load_schedules` ls
                    LEFT JOIN `projects` p ON p.id = ls.projectId
                    """.trimIndent()
                )
                // Also ensure any orphan circuits from projects without a load_schedules row get a schedule
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `load_schedules_new` (
                        `id`, `projectId`, `name`, `client`, `address`, `date`, `systemType`,
                        `reservePercent`, `demandFactor`, `isEmbedded`, `cabinetSize`, `mainBreakerBrand`,
                        `pdfStyleJson`, `updatedAt`
                    )
                    SELECT DISTINCT
                        lc.projectId,
                        lc.projectId,
                        COALESCE(p.name, 'Cuadro de Carga'),
                        COALESCE(p.client, ''),
                        COALESCE(p.address, ''),
                        COALESCE(p.date, ''),
                        'MONOFASICO_120_240',
                        30.0,
                        0.70,
                        1,
                        12,
                        'Square D',
                        '',
                        $now
                    FROM `load_circuits` lc
                    LEFT JOIN `projects` p ON p.id = lc.projectId
                    WHERE lc.projectId NOT IN (SELECT id FROM `load_schedules_new`)
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `load_schedules`")
                db.execSQL("ALTER TABLE `load_schedules_new` RENAME TO `load_schedules`")

                // 5. Rebuild `load_circuits` adding `scheduleId` and making `projectId` nullable
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `load_circuits_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `scheduleId` INTEGER NOT NULL,
                        `projectId` INTEGER,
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
                    INSERT INTO `load_circuits_new` (
                        `id`, `scheduleId`, `projectId`, `circuitNumber`, `spacesOccupied`, `poles`,
                        `voltage`, `numWires`, `installedLoad`, `ampsPhaseA`, `ampsPhaseB`,
                        `breakerSize`, `conductorSize`, `conductorColor`, `description`,
                        `breakerBrand`, `orderIndex`, `isManualAmps`
                    )
                    SELECT
                        id, projectId, projectId, circuitNumber, spacesOccupied, poles,
                        voltage, numWires, installedLoad, ampsPhaseA, ampsPhaseB,
                        breakerSize, conductorSize, conductorColor, description,
                        breakerBrand, orderIndex, isManualAmps
                    FROM `load_circuits`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `load_circuits`")
                db.execSQL("ALTER TABLE `load_circuits_new` RENAME TO `load_circuits`")

                // 6. Create `budgets` table and migrate `project_budget_configs` + any budget items
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `budgets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `projectId` INTEGER,
                        `name` TEXT NOT NULL,
                        `client` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `validityDays` INTEGER NOT NULL,
                        `currency` TEXT NOT NULL,
                        `discountPercent` REAL NOT NULL,
                        `taxPercent` REAL NOT NULL,
                        `wastePercent` REAL NOT NULL,
                        `observations` TEXT NOT NULL,
                        `includeInGeneralExport` INTEGER NOT NULL,
                        `pdfStyleJson` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `budgets` (
                        `id`, `projectId`, `name`, `client`, `address`, `date`,
                        `validityDays`, `currency`, `discountPercent`, `taxPercent`, `wastePercent`,
                        `observations`, `includeInGeneralExport`, `pdfStyleJson`, `updatedAt`
                    )
                    SELECT
                        bc.projectId,
                        bc.projectId,
                        COALESCE(p.name, 'Presupuesto'),
                        COALESCE(p.client, ''),
                        COALESCE(p.address, ''),
                        COALESCE(p.date, ''),
                        30,
                        'USD',
                        bc.discountPercent,
                        bc.taxPercent,
                        bc.wastePercent,
                        bc.observations,
                        bc.includeInGeneralExport,
                        '',
                        $now
                    FROM `project_budget_configs` bc
                    LEFT JOIN `projects` p ON p.id = bc.projectId
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `budgets` (
                        `id`, `projectId`, `name`, `client`, `address`, `date`,
                        `validityDays`, `currency`, `discountPercent`, `taxPercent`, `wastePercent`,
                        `observations`, `includeInGeneralExport`, `pdfStyleJson`, `updatedAt`
                    )
                    SELECT DISTINCT
                        src.projectId,
                        src.projectId,
                        COALESCE(p.name, 'Presupuesto'),
                        COALESCE(p.client, ''),
                        COALESCE(p.address, ''),
                        COALESCE(p.date, ''),
                        30,
                        'USD',
                        0.0,
                        15.0,
                        10.0,
                        '',
                        0,
                        '',
                        $now
                    FROM (
                        SELECT projectId FROM `project_materials`
                        UNION
                        SELECT projectId FROM `project_labor`
                    ) src
                    LEFT JOIN `projects` p ON p.id = src.projectId
                    WHERE src.projectId NOT IN (SELECT id FROM `budgets`)
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE IF EXISTS `project_budget_configs`")

                // 7. Rebuild `project_materials` with `budgetId` and nullable `projectId`
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `project_materials_new` (
                        `budgetId` INTEGER NOT NULL,
                        `projectId` INTEGER,
                        `code` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `quantity` REAL NOT NULL,
                        `priceUnit` REAL NOT NULL,
                        `isAutoGenerated` INTEGER NOT NULL,
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `project_materials_new` (
                        `budgetId`, `projectId`, `code`, `description`, `category`,
                        `unit`, `quantity`, `priceUnit`, `isAutoGenerated`, `id`
                    )
                    SELECT
                        projectId, projectId, code, description, category,
                        unit, quantity, priceUnit, isAutoGenerated, id
                    FROM `project_materials`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `project_materials`")
                db.execSQL("ALTER TABLE `project_materials_new` RENAME TO `project_materials`")

                // 8. Rebuild `project_labor` with `budgetId` and nullable `projectId`
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `project_labor_new` (
                        `budgetId` INTEGER NOT NULL,
                        `projectId` INTEGER,
                        `code` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `quantity` REAL NOT NULL,
                        `rateUnit` REAL NOT NULL,
                        `isAutoGenerated` INTEGER NOT NULL,
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `project_labor_new` (
                        `budgetId`, `projectId`, `code`, `description`, `category`,
                        `unit`, `quantity`, `rateUnit`, `isAutoGenerated`, `id`
                    )
                    SELECT
                        projectId, projectId, code, description, category,
                        unit, quantity, rateUnit, isAutoGenerated, id
                    FROM `project_labor`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `project_labor`")
                db.execSQL("ALTER TABLE `project_labor_new` RENAME TO `project_labor`")

                // 9. Migrate every existing v6/v7 Project into an ElectricalProject linking its plan, schedule & budget
                db.execSQL(
                    """
                    INSERT INTO `electrical_projects` (
                        `id`, `name`, `client`, `address`, `city`, `department`, `country`,
                        `date`, `scale`, `planId`, `loadScheduleId`, `budgetId`, `pdfStyleJson`, `updatedAt`
                    )
                    SELECT
                        p.id,
                        p.name,
                        p.client,
                        p.address,
                        p.city,
                        p.department,
                        p.country,
                        p.date,
                        p.scale,
                        p.id,
                        (SELECT ls.id FROM `load_schedules` ls WHERE ls.id = p.id LIMIT 1),
                        (SELECT b.id FROM `budgets` b WHERE b.id = p.id LIMIT 1),
                        '',
                        $now
                    FROM `projects` p
                    """.trimIndent()
                )
                db.execSQL("UPDATE `projects` SET electricalProjectId = id")
            }
        }

        fun resolveLegacySwitchType(switchPositions: String): String {
            val active = switchPositions
                .split(",")
                .map { it.trim().uppercase() }
                .filter { it.isNotEmpty() && it != "EMPTY" }

            return when {
                active.any { it.contains("FOUR") || it.contains("4_WAY") || it == "4WAY" } -> "SWITCH_4WAY"
                active.any { it.contains("THREE") || it.contains("3_WAY") || it == "3WAY" } -> "SWITCH_3WAY"
                active.any { it.contains("DIMMER") } -> "SWITCH_DIMMER"
                active.size >= 3 -> "SWITCH_TRIPLE"
                active.size == 2 -> "SWITCH_DOUBLE"
                else -> "SWITCH_SIMPLE"
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "electrocad_database"
                )
                    .addMigrations(MIGRATION_6_7, MIGRATION_7_8)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
