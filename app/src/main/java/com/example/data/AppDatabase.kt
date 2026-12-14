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
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY id DESC")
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
interface CadElementDao {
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
    @Query("SELECT * FROM load_circuits WHERE projectId = :projectId ORDER BY orderIndex ASC, id ASC")
    fun getCircuitsForProject(projectId: Long): Flow<List<LoadCircuit>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCircuit(circuit: LoadCircuit): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCircuits(circuits: List<LoadCircuit>)

    @Update
    suspend fun updateCircuit(circuit: LoadCircuit)

    @Delete
    suspend fun deleteCircuit(circuit: LoadCircuit)

    @Query("DELETE FROM load_circuits WHERE projectId = :projectId")
    suspend fun deleteCircuitsByProjectId(projectId: Long)
}

@Dao
interface LoadScheduleDao {
    @Query("SELECT * FROM load_schedules WHERE projectId = :projectId LIMIT 1")
    fun getScheduleForProject(projectId: Long): Flow<LoadSchedule?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: LoadSchedule): Long

    @Update
    suspend fun updateSchedule(schedule: LoadSchedule)

    @Query("DELETE FROM load_schedules WHERE projectId = :projectId")
    suspend fun deleteScheduleByProjectId(projectId: Long)
}

@Database(
    entities = [
        Project::class,
        CadElement::class,
        CustomSymbol::class,
        LoadCircuit::class,
        LoadSchedule::class,
        MaterialCatalogItem::class,
        LaborRateItem::class,
        ProjectMaterial::class,
        ProjectLabor::class,
        ProjectBudgetConfig::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun cadElementDao(): CadElementDao
    abstract fun customSymbolDao(): CustomSymbolDao
    abstract fun loadCircuitDao(): LoadCircuitDao
    abstract fun loadScheduleDao(): LoadScheduleDao
    abstract fun budgetDao(): BudgetDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "electrocad_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
