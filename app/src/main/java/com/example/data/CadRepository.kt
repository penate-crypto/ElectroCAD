package com.example.data

import kotlinx.coroutines.flow.Flow

class CadRepository(private val database: AppDatabase) {
    private val projectDao = database.projectDao()
    private val electricalProjectDao = database.electricalProjectDao()
    private val calculationHistoryDao = database.calculationHistoryDao()
    private val cadElementDao = database.cadElementDao()
    private val customSymbolDao = database.customSymbolDao()
    private val loadCircuitDao = database.loadCircuitDao()
    private val loadScheduleDao = database.loadScheduleDao()
    private val budgetDao = database.budgetDao()

    // Convenience reactive flows
    @get:JvmName("allProjectsFlow")
    val allProjects: Flow<List<Project>> get() = projectDao.getAllProjects()
    @get:JvmName("allElectricalProjectsFlow")
    val allElectricalProjects: Flow<List<ElectricalProject>> get() = electricalProjectDao.getAllElectricalProjects()
    val allCalculations: Flow<List<CalculationRecord>> get() = calculationHistoryDao.getAllHistory()
    val allCadElements: Flow<List<CadElement>> get() = cadElementDao.getAllElements()
    @get:JvmName("allLoadSchedulesFlow")
    val allLoadSchedules: Flow<List<LoadSchedule>> get() = loadScheduleDao.getAllSchedules()
    val allLoadCircuits: Flow<List<LoadCircuit>> get() = loadCircuitDao.getAllCircuits()
    @get:JvmName("allBudgetsFlow")
    val allBudgets: Flow<List<Budget>> get() = budgetDao.getAllBudgets()
    val allProjectMaterials: Flow<List<ProjectMaterial>> get() = budgetDao.getAllProjectMaterials()
    val allProjectLabor: Flow<List<ProjectLabor>> get() = budgetDao.getAllProjectLabor()

    // CAD Plans API (stored in `projects` table)
    fun getAllProjects(): Flow<List<Project>> = projectDao.getAllProjects()
    fun getProjectById(id: Long): Flow<Project?> = projectDao.getProjectById(id)
    suspend fun insertProject(project: Project): Long = projectDao.insertProject(project)
    suspend fun updateProject(project: Project) = projectDao.updateProject(project.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteProject(project: Project) = projectDao.deleteProject(project)

    // Integrated Electrical Projects API
    fun getAllElectricalProjects(): Flow<List<ElectricalProject>> = electricalProjectDao.getAllElectricalProjects()
    fun getElectricalProjectById(id: Long): Flow<ElectricalProject?> = electricalProjectDao.getElectricalProjectById(id)
    suspend fun insertElectricalProject(project: ElectricalProject): Long = electricalProjectDao.insertElectricalProject(project)
    suspend fun updateElectricalProject(project: ElectricalProject) =
        electricalProjectDao.updateElectricalProject(project.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteElectricalProject(project: ElectricalProject) = electricalProjectDao.deleteElectricalProject(project)

    // Calculation History API
    fun getCalculationHistory(): Flow<List<CalculationRecord>> = calculationHistoryDao.getAllHistory()
    suspend fun insertCalculationRecord(record: CalculationRecord): Long = calculationHistoryDao.insertRecord(record)
    suspend fun deleteCalculationRecord(record: CalculationRecord) = calculationHistoryDao.deleteRecord(record)
    suspend fun clearCalculationHistory() = calculationHistoryDao.clearHistory()

    // Elements API
    fun getAllElements(): Flow<List<CadElement>> = cadElementDao.getAllElements()
    fun getElementsForProject(projectId: Long): Flow<List<CadElement>> =
        cadElementDao.getElementsForProject(projectId)
    suspend fun insertElement(element: CadElement): Long = cadElementDao.insertElement(element)
    suspend fun insertElements(elements: List<CadElement>) = cadElementDao.insertElements(elements)
    suspend fun updateElement(element: CadElement) = cadElementDao.updateElement(element)
    suspend fun deleteElement(element: CadElement) = cadElementDao.deleteElement(element)
    suspend fun deleteElements(elements: List<CadElement>) = cadElementDao.deleteElements(elements)
    suspend fun deleteElementsByProjectId(projectId: Long) = cadElementDao.deleteElementsByProjectId(projectId)

    // Custom Symbols API
    fun getAllCustomSymbols(): Flow<List<CustomSymbol>> = customSymbolDao.getAllCustomSymbols()
    suspend fun insertCustomSymbol(symbol: CustomSymbol): Long = customSymbolDao.insertCustomSymbol(symbol)
    suspend fun deleteCustomSymbol(symbol: CustomSymbol) = customSymbolDao.deleteCustomSymbol(symbol)

    // Load Schedules API (standalone or linked to ElectricalProject)
    fun getAllLoadSchedules(): Flow<List<LoadSchedule>> = loadScheduleDao.getAllSchedules()
    fun getScheduleById(scheduleId: Long): Flow<LoadSchedule?> = loadScheduleDao.getScheduleById(scheduleId)
    fun getScheduleForProject(projectId: Long): Flow<LoadSchedule?> = loadScheduleDao.getScheduleForProject(projectId)
    suspend fun insertSchedule(schedule: LoadSchedule): Long = loadScheduleDao.insertSchedule(schedule)
    suspend fun updateSchedule(schedule: LoadSchedule) =
        loadScheduleDao.updateSchedule(schedule.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteSchedule(schedule: LoadSchedule) {
        loadCircuitDao.deleteCircuitsByScheduleId(schedule.id)
        loadScheduleDao.deleteSchedule(schedule)
    }
    suspend fun deleteScheduleById(scheduleId: Long) {
        loadCircuitDao.deleteCircuitsByScheduleId(scheduleId)
        loadScheduleDao.deleteScheduleById(scheduleId)
    }

    // Load Circuits API
    fun getAllCircuits(): Flow<List<LoadCircuit>> = loadCircuitDao.getAllCircuits()
    fun getCircuitsForSchedule(scheduleId: Long): Flow<List<LoadCircuit>> =
        loadCircuitDao.getCircuitsForSchedule(scheduleId)
    fun getCircuitsForProject(projectId: Long): Flow<List<LoadCircuit>> =
        loadCircuitDao.getCircuitsForProject(projectId)
    suspend fun insertCircuit(circuit: LoadCircuit): Long = loadCircuitDao.insertCircuit(circuit)
    suspend fun insertCircuits(circuits: List<LoadCircuit>) = loadCircuitDao.insertCircuits(circuits)
    suspend fun updateCircuit(circuit: LoadCircuit) = loadCircuitDao.updateCircuit(circuit)
    suspend fun deleteCircuit(circuit: LoadCircuit) = loadCircuitDao.deleteCircuit(circuit)
    suspend fun deleteCircuitsByScheduleId(scheduleId: Long) = loadCircuitDao.deleteCircuitsByScheduleId(scheduleId)
    suspend fun deleteCircuitsByProjectId(projectId: Long) = loadCircuitDao.deleteCircuitsByProjectId(projectId)

    // Budgets API (standalone or linked to ElectricalProject)
    fun getAllBudgets(): Flow<List<Budget>> = budgetDao.getAllBudgets()
    fun getBudgetById(budgetId: Long): Flow<Budget?> = budgetDao.getBudgetById(budgetId)
    fun getBudgetByProjectId(projectId: Long): Flow<Budget?> = budgetDao.getBudgetByProjectId(projectId)
    suspend fun insertBudget(budget: Budget): Long = budgetDao.insertBudget(budget)
    suspend fun updateBudget(budget: Budget) =
        budgetDao.updateBudget(budget.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteBudget(budget: Budget) {
        budgetDao.deleteMaterialsByBudgetId(budget.id)
        budgetDao.deleteLaborByBudgetId(budget.id)
        budgetDao.deleteBudget(budget)
    }

    // Catalog & Labor Rates API
    fun getMaterialCatalog(): Flow<List<MaterialCatalogItem>> = budgetDao.getMaterialCatalog()
    suspend fun insertCatalogItem(item: MaterialCatalogItem) = budgetDao.insertCatalogItem(item)
    suspend fun updateCatalogItem(item: MaterialCatalogItem) = budgetDao.updateCatalogItem(item)
    suspend fun deleteCatalogItem(item: MaterialCatalogItem) = budgetDao.deleteCatalogItem(item)

    fun getLaborRates(): Flow<List<LaborRateItem>> = budgetDao.getLaborRates()
    suspend fun insertLaborRate(item: LaborRateItem) = budgetDao.insertLaborRate(item)
    suspend fun updateLaborRate(item: LaborRateItem) = budgetDao.updateLaborRate(item)
    suspend fun deleteLaborRate(item: LaborRateItem) = budgetDao.deleteLaborRate(item)

    // Materials & Labor by BudgetId
    fun getMaterialsForBudget(budgetId: Long): Flow<List<ProjectMaterial>> = budgetDao.getMaterialsForBudget(budgetId)
    suspend fun insertProjectMaterials(materials: List<ProjectMaterial>) = budgetDao.insertProjectMaterials(materials)
    suspend fun insertProjectMaterial(material: ProjectMaterial) = budgetDao.insertProjectMaterial(material)
    suspend fun updateProjectMaterial(material: ProjectMaterial) = budgetDao.updateProjectMaterial(material)
    suspend fun deleteProjectMaterial(material: ProjectMaterial) = budgetDao.deleteProjectMaterial(material)
    suspend fun deleteMaterialsByBudgetId(budgetId: Long) = budgetDao.deleteMaterialsByBudgetId(budgetId)
    suspend fun deleteAutoMaterialsByBudgetId(budgetId: Long) = budgetDao.deleteAutoMaterialsByBudgetId(budgetId)

    fun getLaborForBudget(budgetId: Long): Flow<List<ProjectLabor>> = budgetDao.getLaborForBudget(budgetId)
    suspend fun insertProjectLabors(labors: List<ProjectLabor>) = budgetDao.insertProjectLabors(labors)
    suspend fun insertProjectLabor(labor: ProjectLabor) = budgetDao.insertProjectLabor(labor)
    suspend fun updateProjectLabor(labor: ProjectLabor) = budgetDao.updateProjectLabor(labor)
    suspend fun deleteProjectLabor(labor: ProjectLabor) = budgetDao.deleteProjectLabor(labor)
    suspend fun deleteLaborByBudgetId(budgetId: Long) = budgetDao.deleteLaborByBudgetId(budgetId)
    suspend fun deleteAutoLaborByBudgetId(budgetId: Long) = budgetDao.deleteAutoLaborByBudgetId(budgetId)

    suspend fun checkAndSeedCatalog() {
        if (budgetDao.getCatalogCount() < 40) {
            budgetDao.deleteAllCatalogItems()
            val defaultMaterials = listOf(
                // Canalización
                MaterialCatalogItem(code = "T-PVC-12", name = "Tubo PVC Conduit 1/2\" x 3m", category = "Canalización", unit = "u", price = 1.50),
                MaterialCatalogItem(code = "T-PVC-34", name = "Tubo PVC Conduit 3/4\" x 3m", category = "Canalización", unit = "u", price = 2.20),
                MaterialCatalogItem(code = "T-PVC-10", name = "Tubo PVC Conduit 1\" x 3m", category = "Canalización", unit = "u", price = 3.50),
                MaterialCatalogItem(code = "T-EMT-12", name = "Tubo EMT Metálico 1/2\" x 3m", category = "Canalización", unit = "u", price = 4.50),
                MaterialCatalogItem(code = "T-EMT-34", name = "Tubo EMT Metálico 3/4\" x 3m", category = "Canalización", unit = "u", price = 6.20),
                MaterialCatalogItem(code = "T-EMT-10", name = "Tubo EMT Metálico 1\" x 3m", category = "Canalización", unit = "u", price = 8.50),
                MaterialCatalogItem(code = "T-TEC-12", name = "Tecnoducto flexible 1/2\" x m", category = "Canalización", unit = "m", price = 0.60),
                MaterialCatalogItem(code = "T-POL-12", name = "Poliducto naranja 1/2\" x m", category = "Canalización", unit = "m", price = 0.50),
                MaterialCatalogItem(code = "T-CAN-20", name = "Canaleta plástica 20x10mm x 2m", category = "Canalización", unit = "u", price = 2.00),
                MaterialCatalogItem(code = "C-REC-PVC", name = "Caja rectangular PVC 2\"x4\"", category = "Canalización", unit = "u", price = 0.80),
                MaterialCatalogItem(code = "C-REC-MET", name = "Caja rectangular Metálica 2\"x4\"", category = "Canalización", unit = "u", price = 1.20),
                MaterialCatalogItem(code = "C-OCT-PVC", name = "Caja octagonal PVC 4\"x4\"", category = "Canalización", unit = "u", price = 0.90),
                MaterialCatalogItem(code = "C-OCT-MET", name = "Caja octagonal Metálica 4\"x4\"", category = "Canalización", unit = "u", price = 1.50),
                MaterialCatalogItem(code = "C-SQ-PVC", name = "Caja cuadrada PVC 4\"x4\"", category = "Canalización", unit = "u", price = 1.20),
                MaterialCatalogItem(code = "C-SQ-MET", name = "Caja cuadrada Metálica 4\"x4\"", category = "Canalización", unit = "u", price = 1.80),
                MaterialCatalogItem(code = "CON-PVC-12", name = "Conector PVC 1/2\"", category = "Canalización", unit = "u", price = 0.25),
                MaterialCatalogItem(code = "CON-EMT-12", name = "Conector EMT 1/2\"", category = "Canalización", unit = "u", price = 0.60),
                MaterialCatalogItem(code = "COP-PVC-12", name = "Copla PVC 1/2\"", category = "Canalización", unit = "u", price = 0.20),
                MaterialCatalogItem(code = "COP-EMT-12", name = "Copla EMT 1/2\"", category = "Canalización", unit = "u", price = 0.50),
                MaterialCatalogItem(code = "CUR-PVC-12", name = "Curva PVC 90° 1/2\"", category = "Canalización", unit = "u", price = 0.40),
                MaterialCatalogItem(code = "CUR-EMT-12", name = "Curva EMT 90° 1/2\"", category = "Canalización", unit = "u", price = 1.20),
                MaterialCatalogItem(code = "ABR-MET-12", name = "Abrazadera metálica 1/2\"", category = "Canalización", unit = "u", price = 0.15),

                // Conductores
                MaterialCatalogItem(code = "W-14-BLK", name = "Alambre Cobre THHN #14 AWG Negro", category = "Conductores", unit = "m", price = 0.40),
                MaterialCatalogItem(code = "W-14-WHT", name = "Alambre Cobre THHN #14 AWG Blanco", category = "Conductores", unit = "m", price = 0.40),
                MaterialCatalogItem(code = "W-14-GRN", name = "Alambre Cobre THHN #14 AWG Verde", category = "Conductores", unit = "m", price = 0.40),
                MaterialCatalogItem(code = "W-12-BLK", name = "Alambre Cobre THHN #12 AWG Negro", category = "Conductores", unit = "m", price = 0.60),
                MaterialCatalogItem(code = "W-12-WHT", name = "Alambre Cobre THHN #12 AWG Blanco", category = "Conductores", unit = "m", price = 0.60),
                MaterialCatalogItem(code = "W-12-GRN", name = "Alambre Cobre THHN #12 AWG Verde", category = "Conductores", unit = "m", price = 0.60),
                MaterialCatalogItem(code = "W-12-RED", name = "Alambre Cobre THHN #12 AWG Rojo", category = "Conductores", unit = "m", price = 0.60),
                MaterialCatalogItem(code = "W-10-BLK", name = "Alambre Cobre THHN #10 AWG Negro", category = "Conductores", unit = "m", price = 0.90),
                MaterialCatalogItem(code = "W-10-WHT", name = "Alambre Cobre THHN #10 AWG Blanco", category = "Conductores", unit = "m", price = 0.90),
                MaterialCatalogItem(code = "W-10-RED", name = "Alambre Cobre THHN #10 AWG Rojo", category = "Conductores", unit = "m", price = 0.90),
                MaterialCatalogItem(code = "W-8-BLK", name = "Alambre Cobre THHN #8 AWG Negro", category = "Conductores", unit = "m", price = 1.50),
                MaterialCatalogItem(code = "W-8-WHT", name = "Alambre Cobre THHN #8 AWG Blanco", category = "Conductores", unit = "m", price = 1.50),
                MaterialCatalogItem(code = "W-6-BLK", name = "Alambre Cobre THHN #6 AWG Negro", category = "Conductores", unit = "m", price = 2.40),

                // Dispositivos
                MaterialCatalogItem(code = "DEV-SW-S", name = "Interruptor Simple 15A 120V", category = "Dispositivos", unit = "u", price = 1.80),
                MaterialCatalogItem(code = "DEV-SW-D", name = "Interruptor Doble 15A 120V", category = "Dispositivos", unit = "u", price = 2.80),
                MaterialCatalogItem(code = "DEV-SW-T", name = "Interruptor Triple 15A 120V", category = "Dispositivos", unit = "u", price = 3.80),
                MaterialCatalogItem(code = "DEV-SW-3W", name = "Interruptor Conmutable 3-Way 15A", category = "Dispositivos", unit = "u", price = 2.50),
                MaterialCatalogItem(code = "DEV-OUT-D", name = "Tomacorriente Doble con Tierra 15A 125V", category = "Dispositivos", unit = "u", price = 2.20),
                MaterialCatalogItem(code = "DEV-OUT-GFCI", name = "Tomacorriente GFCI Decora 15A 125V", category = "Dispositivos", unit = "u", price = 8.50),
                MaterialCatalogItem(code = "DEV-OUT-240", name = "Tomacorriente Especial 240V 30A", category = "Dispositivos", unit = "u", price = 5.00),
                MaterialCatalogItem(code = "DEV-OUT-FLR", name = "Tomacorriente de Piso Metálico", category = "Dispositivos", unit = "u", price = 12.00),
                MaterialCatalogItem(code = "DEV-OUT-WP", name = "Tomacorriente Exterior Resistente Agua (WP)", category = "Dispositivos", unit = "u", price = 4.50),
                MaterialCatalogItem(code = "DEV-PLATE-1", name = "Placa plástica blanca de 1 ventana", category = "Dispositivos", unit = "u", price = 0.50),
                MaterialCatalogItem(code = "DEV-PLATE-2", name = "Placa plástica blanca de 2 ventanas", category = "Dispositivos", unit = "u", price = 0.50),
                MaterialCatalogItem(code = "DEV-LAMP-SOC", name = "Boquilla cerámica E27", category = "Dispositivos", unit = "u", price = 1.00),
                MaterialCatalogItem(code = "DEV-LAMP-LED", name = "Lámpara Plafón LED 12W Redondo", category = "Dispositivos", unit = "u", price = 6.50),
                MaterialCatalogItem(code = "DEV-LAMP-REF", name = "Reflector LED Exterior 30W", category = "Dispositivos", unit = "u", price = 15.00),
                MaterialCatalogItem(code = "DEV-LAMP-EMG", name = "Lámpara de Emergencia LED Doble Foco", category = "Dispositivos", unit = "u", price = 18.00),
                MaterialCatalogItem(code = "DEV-FAN-CEIL", name = "Ventilador de Techo con Luz", category = "Dispositivos", unit = "u", price = 45.00),
                MaterialCatalogItem(code = "DEV-SEN-PIR", name = "Sensor de Movimiento PIR Techo", category = "Dispositivos", unit = "u", price = 8.00),
                MaterialCatalogItem(code = "DEV-PHO-CELL", name = "Fotocelda con Base 120V", category = "Dispositivos", unit = "u", price = 6.00),
                MaterialCatalogItem(code = "DEV-DET-SMK", name = "Detector de Humo Ionizado 9V", category = "Dispositivos", unit = "u", price = 12.00),
                MaterialCatalogItem(code = "DEV-BELL", name = "Timbre Zumbador con Pulsador", category = "Dispositivos", unit = "u", price = 7.50),

                // Distribución
                MaterialCatalogItem(code = "P-TAB-12", name = "Tablero de Distribución Metálico 12 Espacios", category = "Distribución", unit = "u", price = 25.00),
                MaterialCatalogItem(code = "P-TAB-24", name = "Tablero de Distribución Metálico 24 Espacios", category = "Distribución", unit = "u", price = 45.00),
                MaterialCatalogItem(code = "P-BRK-115", name = "Breaker Termomagnético 1P x 15A (QO/Homeline)", category = "Distribución", unit = "u", price = 5.50),
                MaterialCatalogItem(code = "P-BRK-120", name = "Breaker Termomagnético 1P x 20A (QO/Homeline)", category = "Distribución", unit = "u", price = 5.50),
                MaterialCatalogItem(code = "P-BRK-230", name = "Breaker Termomagnético 2P x 30A (QO/Homeline)", category = "Distribución", unit = "u", price = 12.00),
                MaterialCatalogItem(code = "P-BRK-240", name = "Breaker Termomagnético 2P x 40A (QO/Homeline)", category = "Distribución", unit = "u", price = 12.00),
                MaterialCatalogItem(code = "P-MET-1P", name = "Caja de Medidor Monofásico Ringless", category = "Distribución", unit = "u", price = 18.00),
                MaterialCatalogItem(code = "P-EARTH-ROD", name = "Varilla de Tierra Copperweld 5/8\" x 1.8m", category = "Distribución", unit = "u", price = 15.00),
                MaterialCatalogItem(code = "P-EARTH-CON", name = "Conector para varilla de tierra 5/8\"", category = "Distribución", unit = "u", price = 2.00)
            )
            budgetDao.insertCatalogItems(defaultMaterials)
        }

        if (budgetDao.getLaborRatesCount() < 75) {
            budgetDao.deleteAllLaborRates()
            val defaultLabor = listOf(
                // Tableros y Subtableros
                LaborRateItem(code = "L-TAB-4", description = "Tablero de 4 espacios", category = "Tableros y Subtableros", unit = "u", rate = 50.0),
                LaborRateItem(code = "L-TAB-6", description = "Tablero de 6 espacios", category = "Tableros y Subtableros", unit = "u", rate = 65.0),
                LaborRateItem(code = "L-TAB-8", description = "Tablero de 8 espacios", category = "Tableros y Subtableros", unit = "u", rate = 85.0),
                LaborRateItem(code = "L-TAB-12", description = "Tablero de 12 espacios", category = "Tableros y Subtableros", unit = "u", rate = 110.0),
                LaborRateItem(code = "L-BRK-S", description = "Cambio de breaker sencillo", category = "Tableros y Subtableros", unit = "u", rate = 15.0),
                LaborRateItem(code = "L-BRK-B", description = "Cambio de breaker bipolar", category = "Tableros y Subtableros", unit = "u", rate = 20.0),
                LaborRateItem(code = "L-SPD", description = "Instalación de protector de sobretensión (SPD)", category = "Tableros y Subtableros", unit = "u", rate = 40.0),
                LaborRateItem(code = "L-TAB-CHG", description = "Cambio de tablero existente", category = "Tableros y Subtableros", unit = "u", rate = 120.0),
                LaborRateItem(code = "L-TAB-BAL", description = "Balanceo y ordenamiento de cargas", category = "Tableros y Subtableros", unit = "u", rate = 50.0),

                // Sistema de Puesta a Tierra
                LaborRateItem(code = "L-SPAT-1", description = "SPAT con 1 barra", category = "Puesta a Tierra", unit = "u", rate = 45.0),
                LaborRateItem(code = "L-SPAT-2", description = "SPAT con 2 barras", category = "Puesta a Tierra", unit = "u", rate = 60.0),
                LaborRateItem(code = "L-SPAT-MED", description = "Medición de resistencia de tierra", category = "Puesta a Tierra", unit = "u", rate = 30.0),
                LaborRateItem(code = "L-SPAT-CHG", description = "Cambio de barra de tierra", category = "Puesta a Tierra", unit = "u", rate = 35.0),
                LaborRateItem(code = "L-SPAT-EQ", description = "Instalación de barra equipotencial", category = "Puesta a Tierra", unit = "u", rate = 40.0),

                // Nicopresado
                LaborRateItem(code = "L-NICO", description = "Conectores de compresión (por chicle)", category = "Nicopresado", unit = "u", rate = 20.0),

                // Circuitos
                LaborRateItem(code = "L-CIRC-OUT", description = "Tomacorriente con/sin polarización", category = "Circuitos", unit = "u", rate = 25.0),
                LaborRateItem(code = "L-CIRC-LUM", description = "Luminaria", category = "Circuitos", unit = "u", rate = 20.0),
                LaborRateItem(code = "L-CIRC-DED", description = "Circuito dedicado", category = "Circuitos", unit = "u", rate = 35.0),
                LaborRateItem(code = "L-CIRC-ESC2", description = "Interruptor de escalera (2 puntos)", category = "Circuitos", unit = "u", rate = 30.0),
                LaborRateItem(code = "L-CIRC-ESC3", description = "Interruptor de escalera (3 puntos)", category = "Circuitos", unit = "u", rate = 40.0),
                LaborRateItem(code = "L-CIRC-ESC4", description = "Interruptor de escalera (4 puntos)", category = "Circuitos", unit = "u", rate = 45.0),
                LaborRateItem(code = "L-CIRC-240", description = "Circuito especial 240 V", category = "Circuitos", unit = "u", rate = 40.0),
                LaborRateItem(code = "L-CIRC-DOU", description = "Circuito para ducha eléctrica", category = "Circuitos", unit = "u", rate = 80.0),
                LaborRateItem(code = "L-CIRC-EXT", description = "Circuito para extractor", category = "Circuitos", unit = "u", rate = 30.0),
                LaborRateItem(code = "L-CIRC-AC", description = "Punto para aire acondicionado", category = "Circuitos", unit = "u", rate = 60.0),
                LaborRateItem(code = "L-CIRC-COC", description = "Punto para cocina eléctrica", category = "Circuitos", unit = "u", rate = 70.0),
                LaborRateItem(code = "L-CIRC-HOR", description = "Punto para horno eléctrico", category = "Circuitos", unit = "u", rate = 70.0),
                LaborRateItem(code = "L-CIRC-SEC", description = "Punto para secadora eléctrica", category = "Circuitos", unit = "u", rate = 70.0),
                LaborRateItem(code = "L-CIRC-BOM", description = "Punto para bomba de agua", category = "Circuitos", unit = "u", rate = 60.0),
                LaborRateItem(code = "L-CIRC-POR", description = "Punto para portón eléctrico", category = "Circuitos", unit = "u", rate = 50.0),
                LaborRateItem(code = "L-CIRC-EV", description = "Punto para cargador de vehículo eléctrico", category = "Circuitos", unit = "u", rate = 120.0),

                // Acometidas
                LaborRateItem(code = "L-ACOM-120", description = "Acometida 120 V hasta 10 m", category = "Acometidas", unit = "u", rate = 45.0),
                LaborRateItem(code = "L-ACOM-240", description = "Acometida 240 V hasta 10 m", category = "Acometidas", unit = "u", rate = 55.0),
                LaborRateItem(code = "L-ACOM-CHG", description = "Cambio completo de acometida", category = "Acometidas", unit = "u", rate = 150.0),
                LaborRateItem(code = "L-ACOM-BASE", description = "Cambio de base para medidor", category = "Acometidas", unit = "u", rate = 60.0),
                LaborRateItem(code = "L-ACOM-MUFA", description = "Instalación de tubo mástil (mufa)", category = "Acometidas", unit = "u", rate = 75.0),
                LaborRateItem(code = "L-ACOM-REUB", description = "Reubicación de medidor", category = "Acometidas", unit = "u", rate = 120.0),

                // Prolongación de Líneas
                LaborRateItem(code = "L-LINE-120", description = "Línea 120 V por metro lineal", category = "Prolongación de Líneas", unit = "m", rate = 10.0),
                LaborRateItem(code = "L-LINE-240", description = "Línea 240 V por metro lineal", category = "Prolongación de Líneas", unit = "m", rate = 15.0),

                // Postes y Pie de Amigo
                LaborRateItem(code = "L-PST-GAL4", description = "Sembrar poste galvanizado de 4\"", category = "Postes y Pie de Amigo", unit = "u", rate = 60.0),
                LaborRateItem(code = "L-PST-VES4", description = "Vestir poste galvanizado de 4\"", category = "Postes y Pie de Amigo", unit = "u", rate = 20.0),
                LaborRateItem(code = "L-PST-PIE", description = "Colocar pie de amigo", category = "Postes y Pie de Amigo", unit = "u", rate = 30.0),

                // Rupturas de Pared (Empotrar)
                LaborRateItem(code = "L-RUP-TAB", description = "Para tablero o subtablero", category = "Rupturas y Empotrado", unit = "u", rate = 25.0),
                LaborRateItem(code = "L-RUP-CAN", description = "Canalización por metro lineal (Empotrar)", category = "Rupturas y Empotrado", unit = "m", rate = 5.0),
                LaborRateItem(code = "L-RUP-PERF", description = "Perforación de losa o muro", category = "Rupturas y Empotrado", unit = "u", rate = 15.0),

                // Canalización
                LaborRateItem(code = "L-CAN-TEC", description = "Tecnoducto por metro lineal", category = "Canalización", unit = "m", rate = 3.0),
                LaborRateItem(code = "L-CAN-EMTA", description = "EMT aluminio por metro lineal", category = "Canalización", unit = "m", rate = 6.0),
                LaborRateItem(code = "L-CAN-EMTG", description = "EMT galvanizado por metro lineal", category = "Canalización", unit = "m", rate = 8.0),
                LaborRateItem(code = "L-CAN-PVC", description = "Conduit PVC por metro lineal", category = "Canalización", unit = "m", rate = 5.0),
                LaborRateItem(code = "L-CAN-PLAS", description = "Canaleta plástica por metro lineal", category = "Canalización", unit = "m", rate = 4.0),
                LaborRateItem(code = "L-CAN-MET", description = "Canaleta metálica por metro lineal", category = "Canalización", unit = "m", rate = 7.0),
                LaborRateItem(code = "L-CAN-BXREC", description = "Instalación de caja rectangular", category = "Canalización", unit = "u", rate = 5.0),
                LaborRateItem(code = "L-CAN-BXOCT", description = "Instalación de caja octagonal", category = "Canalización", unit = "u", rate = 5.0),
                LaborRateItem(code = "L-CAN-BXPAS", description = "Instalación de caja de paso", category = "Canalización", unit = "u", rate = 8.0),

                // Iluminación
                LaborRateItem(code = "L-ILU-FAN", description = "Ventilador de techo", category = "Iluminación", unit = "u", rate = 40.0),
                LaborRateItem(code = "L-ILU-EMPF", description = "Empotrar luminaria en cielo falso", category = "Iluminación", unit = "u", rate = 5.0),
                LaborRateItem(code = "L-ILU-REF", description = "Reflector LED", category = "Iluminación", unit = "u", rate = 25.0),
                LaborRateItem(code = "L-ILU-FOT", description = "Fotocelda", category = "Iluminación", unit = "u", rate = 20.0),
                LaborRateItem(code = "L-ILU-SEN", description = "Sensor de movimiento", category = "Iluminación", unit = "u", rate = 25.0),
                LaborRateItem(code = "L-ILU-TIRA", description = "Tira LED", category = "Iluminación", unit = "u", rate = 20.0),
                LaborRateItem(code = "L-ILU-COLG", description = "Lámpara colgante (candil)", category = "Iluminación", unit = "u", rate = 30.0),
                LaborRateItem(code = "L-ILU-JARD", description = "Luminaria para jardín", category = "Iluminación", unit = "u", rate = 30.0),

                // Telecomunicaciones
                LaborRateItem(code = "L-TEL-TV", description = "Punto para TV coaxial", category = "Telecomunicaciones", unit = "u", rate = 20.0),
                LaborRateItem(code = "L-TEL-TEL", description = "Punto telefónico", category = "Telecomunicaciones", unit = "u", rate = 20.0),
                LaborRateItem(code = "L-TEL-RED", description = "Punto de red (RJ45)", category = "Telecomunicaciones", unit = "u", rate = 30.0),

                // Sistemas Especiales
                LaborRateItem(code = "L-ESP-TIMB", description = "Timbre residencial", category = "Sistemas Especiales", unit = "u", rate = 20.0),
                LaborRateItem(code = "L-ESP-VID", description = "Videoportero", category = "Sistemas Especiales", unit = "u", rate = 80.0),
                LaborRateItem(code = "L-ESP-INT", description = "Intercomunicador", category = "Sistemas Especiales", unit = "u", rate = 70.0),
                LaborRateItem(code = "L-ESP-CAM", description = "Cámara de seguridad", category = "Sistemas Especiales", unit = "u", rate = 35.0),
                LaborRateItem(code = "L-ESP-CERR", description = "Cerradura eléctrica", category = "Sistemas Especiales", unit = "u", rate = 50.0),
                LaborRateItem(code = "L-ESP-ALARM", description = "Alarma residencial", category = "Sistemas Especiales", unit = "u", rate = 100.0),

                // Reparaciones
                LaborRateItem(code = "L-REP-DIAG", description = "Diagnóstico y localización de fallas", category = "Reparaciones", unit = "u", rate = 25.0),
                LaborRateItem(code = "L-REP-CC", description = "Reparación de cortocircuito", category = "Reparaciones", unit = "u", rate = 35.0),
                LaborRateItem(code = "L-REP-CABL", description = "Cambio de cableado dañado", category = "Reparaciones", unit = "u", rate = 30.0),
                LaborRateItem(code = "L-REP-OUT", description = "Cambio de tomacorriente", category = "Reparaciones", unit = "u", rate = 15.0),
                LaborRateItem(code = "L-REP-SW", description = "Cambio de interruptor", category = "Reparaciones", unit = "u", rate = 15.0),
                LaborRateItem(code = "L-REP-POL", description = "Corrección de polaridad", category = "Reparaciones", unit = "u", rate = 20.0),
                LaborRateItem(code = "L-REP-FUGA", description = "Corrección de fuga a tierra", category = "Reparaciones", unit = "u", rate = 40.0),

                // Trabajos Exteriores
                LaborRateItem(code = "L-EXT-OUT", description = "Tomacorriente exterior impermeable", category = "Trabajos Exteriores", unit = "u", rate = 30.0),
                LaborRateItem(code = "L-EXT-JARD", description = "Luminaria para jardín (Exteriores)", category = "Trabajos Exteriores", unit = "u", rate = 30.0),
                LaborRateItem(code = "L-EXT-PISC", description = "Alimentación para bomba de piscina", category = "Trabajos Exteriores", unit = "u", rate = 80.0),
                LaborRateItem(code = "L-EXT-PORT", description = "Alimentación para portón eléctrico", category = "Trabajos Exteriores", unit = "u", rate = 60.0),

                // Complementos
                LaborRateItem(code = "L-COMP-FIR1", description = "Solicitud, firma y sello para nuevo servicio", category = "Complementos", unit = "u", rate = 30.0),
                LaborRateItem(code = "L-COMP-FIR2", description = "Solicitud, firma y sello para cambio de servicio", category = "Complementos", unit = "u", rate = 30.0),
                LaborRateItem(code = "L-COMP-PRES", description = "Evaluación y elaboración de presupuesto", category = "Complementos", unit = "u", rate = 20.0),
                LaborRateItem(code = "L-COMP-LEVA", description = "Levantamiento de plano eléctrico residencial", category = "Complementos", unit = "u", rate = 80.0),
                LaborRateItem(code = "L-COMP-DIS", description = "Diseño de instalación eléctrica residencial", category = "Complementos", unit = "u", rate = 150.0),
                LaborRateItem(code = "L-COMP-SUP", description = "Supervisión técnica (por visita)", category = "Complementos", unit = "u", rate = 50.0),
                LaborRateItem(code = "L-COMP-PREV", description = "Mantenimiento preventivo residencial", category = "Complementos", unit = "u", rate = 60.0),
                LaborRateItem(code = "L-COMP-CORR", description = "Mantenimiento correctivo residencial", category = "Complementos", unit = "u", rate = 50.0)
            )
            budgetDao.insertLaborRates(defaultLabor)
        }
        auditAndDeduplicateCatalog()
    }

    suspend fun auditAndDeduplicateCatalog(): Int {
        var duplicatesRemoved = 0

        val allMaterials = budgetDao.getAllCatalogItemsDirect()
        val materialsByCode = allMaterials.groupBy { it.code.trim().uppercase() }
        materialsByCode.forEach { (_, items) ->
            if (items.size > 1) {
                val bestItem = items.firstOrNull { it.isCustom } ?: items.first()
                items.forEach { item ->
                    if (item.id != bestItem.id) {
                        budgetDao.deleteCatalogItem(item)
                        duplicatesRemoved++
                    }
                }
            }
        }

        val allLabor = budgetDao.getAllLaborRatesDirect()
        val laborByCode = allLabor.groupBy { it.code.trim().uppercase() }
        laborByCode.forEach { (_, items) ->
            if (items.size > 1) {
                val bestItem = items.first()
                items.forEach { item ->
                    if (item.id != bestItem.id) {
                        budgetDao.deleteLaborRate(item)
                        duplicatesRemoved++
                    }
                }
            }
        }

        return duplicatesRemoved
    }
}
