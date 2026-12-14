package com.example.ui.budget

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetAndMaterialsScreen(
    viewModel: BudgetAndMaterialsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val projectState by viewModel.project.collectAsStateWithLifecycle()
    val materialsState by viewModel.projectMaterials.collectAsStateWithLifecycle()
    val laborState by viewModel.projectLabor.collectAsStateWithLifecycle()
    val configState by viewModel.budgetConfig.collectAsStateWithLifecycle()

    val globalCatalog by viewModel.globalCatalog.collectAsStateWithLifecycle()
    val globalLaborRates by viewModel.globalLaborRates.collectAsStateWithLifecycle()

    val matSubtotal by viewModel.materialsSubtotal.collectAsStateWithLifecycle()
    val labSubtotal by viewModel.laborSubtotal.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(0) } // 0 = Resumen, 1 = Materiales, 2 = Mano Obra, 3 = Catálogos

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            projectState?.name ?: "Presupuesto Eléctrico",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            "Materiales y Presupuesto Profesional",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("budget_back_button")) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Regresar")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.analyzeAndGenerateBudget()
                            Toast.makeText(context, "Presupuesto recalculado desde el plano CAD", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("budget_recalculate_top")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Recalcular desde Plano")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Tab Layout
            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Resumen", fontSize = 13.sp) },
                    icon = { Icon(Icons.Default.Calculate, contentDescription = null, size = 18) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Materiales", fontSize = 13.sp) },
                    icon = { Icon(Icons.Default.List, contentDescription = null, size = 18) }
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("Mano Obra", fontSize = 13.sp) },
                    icon = { Icon(Icons.Default.Construction, contentDescription = null, size = 18) }
                )
                Tab(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    text = { Text("Catálogo", fontSize = 13.sp) },
                    icon = { Icon(Icons.Default.FolderOpen, contentDescription = null, size = 18) }
                )
            }

            AnimatedContent(
                targetState = activeTab,
                label = "budget_tabs_transition",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { targetTab ->
                when (targetTab) {
                    0 -> SummaryTab(
                        project = projectState,
                        config = configState ?: ProjectBudgetConfig(projectId = projectState?.id ?: 0L),
                        materials = materialsState,
                        labors = laborState,
                        matSub = matSubtotal,
                        labSub = labSubtotal,
                        onUpdateConfig = { viewModel.updateBudgetConfig(it) },
                        onRecalculate = { viewModel.analyzeAndGenerateBudget() }
                    )
                    1 -> MaterialsTab(
                        projectId = projectState?.id ?: 0L,
                        materials = materialsState,
                        globalCatalog = globalCatalog,
                        onAdd = { viewModel.addProjectMaterial(it) },
                        onUpdate = { viewModel.updateProjectMaterial(it) },
                        onDelete = { viewModel.deleteProjectMaterial(it) }
                    )
                    2 -> LaborTab(
                        projectId = projectState?.id ?: 0L,
                        labors = laborState,
                        globalRates = globalLaborRates,
                        onAdd = { viewModel.addProjectLabor(it) },
                        onUpdate = { viewModel.updateProjectLabor(it) },
                        onDelete = { viewModel.deleteProjectLabor(it) }
                    )
                    3 -> CatalogTab(
                        catalog = globalCatalog,
                        rates = globalLaborRates,
                        onAddCatalog = { viewModel.addCatalogItem(it) },
                        onUpdateCatalog = { viewModel.updateCatalogItem(it) },
                        onDeleteCatalog = { viewModel.deleteCatalogItem(it) },
                        onAddRate = { viewModel.addLaborRate(it) },
                        onUpdateRate = { viewModel.updateLaborRate(it) },
                        onDeleteRate = { viewModel.deleteLaborRate(it) },
                        onAuditCatalog = { callback -> viewModel.runCatalogAudit(callback) }
                    )
                }
            }
        }
    }
}

// Icon helper function to specify size parameter
@Composable
private fun Icon(
    imageVector: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    size: Int
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = Modifier.size(size.dp)
    )
}

@Composable
fun SummaryTab(
    project: Project?,
    config: ProjectBudgetConfig,
    materials: List<ProjectMaterial>,
    labors: List<ProjectLabor>,
    matSub: Double,
    labSub: Double,
    onUpdateConfig: (ProjectBudgetConfig) -> Unit,
    onRecalculate: () -> Unit
) {
    val context = LocalContext.current
    val totalBruto = matSub + labSub
    val discountAmount = totalBruto * (config.discountPercent / 100.0)
    val discountedSubtotal = totalBruto - discountAmount
    val taxAmount = discountedSubtotal * (config.taxPercent / 100.0)
    val grandTotal = discountedSubtotal + taxAmount

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            // General Budget Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "RESUMEN ECONÓMICO",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtotal Materiales:", fontSize = 14.sp)
                        Text(String.format(Locale.US, "$%.2f", matSub), fontWeight = FontWeight.Medium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtotal Mano de Obra:", fontSize = 14.sp)
                        Text(String.format(Locale.US, "$%.2f", labSub), fontWeight = FontWeight.Medium)
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtotal Bruto:", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(String.format(Locale.US, "$%.2f", totalBruto), fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(String.format(Locale.US, "Descuento (%.1f%%):", config.discountPercent), fontSize = 14.sp)
                        Text(String.format(Locale.US, "-$%.2f", discountAmount), color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(String.format(Locale.US, "Impuesto IVA/Sales (%.1f%%):", config.taxPercent), fontSize = 14.sp)
                        Text(String.format(Locale.US, "$%.2f", taxAmount), fontWeight = FontWeight.Medium)
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("TOTAL PROYECTO:", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        Text(String.format(Locale.US, "$%.2f", grandTotal), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        item {
            // Configuration Controls
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Configuraciones del Presupuesto", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        OutlinedTextField(
                            value = if (config.discountPercent == 0.0) "" else config.discountPercent.toString(),
                            onValueChange = { newVal ->
                                val parsed = newVal.toDoubleOrNull() ?: 0.0
                                onUpdateConfig(config.copy(discountPercent = parsed))
                            },
                            label = { Text("Descuento %") },
                            modifier = Modifier.weight(1f).testTag("discount_input"),
                            shape = RoundedCornerShape(8.dp)
                        )

                        OutlinedTextField(
                            value = if (config.taxPercent == 0.0) "" else config.taxPercent.toString(),
                            onValueChange = { newVal ->
                                val parsed = newVal.toDoubleOrNull() ?: 0.0
                                onUpdateConfig(config.copy(taxPercent = parsed))
                            },
                            label = { Text("Impuesto %") },
                            modifier = Modifier.weight(1f).testTag("tax_input"),
                            shape = RoundedCornerShape(8.dp)
                        )

                        OutlinedTextField(
                            value = if (config.wastePercent == 0.0) "" else config.wastePercent.toString(),
                            onValueChange = { newVal ->
                                val parsed = newVal.toDoubleOrNull() ?: 0.0
                                onUpdateConfig(config.copy(wastePercent = parsed))
                            },
                            label = { Text("Desperdicio %") },
                            modifier = Modifier.weight(1f).testTag("waste_input"),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = config.observations,
                        onValueChange = { onUpdateConfig(config.copy(observations = it)) },
                        label = { Text("Observaciones del Presupuesto") },
                        modifier = Modifier.fillMaxWidth().testTag("observations_input"),
                        shape = RoundedCornerShape(8.dp),
                        maxLines = 3
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Include Budget in General PDF Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Incluir presupuesto en la exportación general", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Si está activo, el PDF general unificado incluirá estos presupuestos.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = config.includeInGeneralExport,
                            onCheckedChange = { onUpdateConfig(config.copy(includeInGeneralExport = it)) },
                            modifier = Modifier.testTag("include_general_export_switch")
                        )
                    }
                }
            }
        }

        item {
            // Document Generation Action Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Exportación Profesional (Fase 3)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Genera y comparte documentación económica lista para presentar al cliente.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                if (project != null) {
                                    BudgetExporter.exportBudget(context, project, materials, labors, config, "PDF")
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("export_pdf_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, size = 18)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Exportar PDF", fontSize = 13.sp)
                        }

                        Button(
                            onClick = {
                                if (project != null) {
                                    BudgetExporter.exportBudget(context, project, materials, labors, config, "CSV")
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("export_csv_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, size = 18)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Exportar Excel (CSV)", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

data class MaterialCategoryGroup(
    val category: String,
    val standardItems: List<MaterialCatalogItem>,
    val customItems: List<ProjectMaterial>
)

data class LaborCategoryGroup(
    val category: String,
    val standardItems: List<LaborRateItem>,
    val customItems: List<ProjectLabor>
)

@Composable
fun MaterialsTab(
    projectId: Long,
    materials: List<ProjectMaterial>,
    globalCatalog: List<MaterialCatalogItem>,
    onAdd: (ProjectMaterial) -> Unit,
    onUpdate: (ProjectMaterial) -> Unit,
    onDelete: (ProjectMaterial) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingMaterial by remember { mutableStateOf<ProjectMaterial?>(null) }

    val categories = remember(globalCatalog, materials) {
        val predefined = listOf("Canalización", "Conductores", "Dispositivos", "Distribución", "Otros")
        val actual = (globalCatalog.map { it.category } + materials.map { it.category }).distinct()
        (predefined + actual).distinct()
    }

    val groupedCategories = remember(globalCatalog, materials, categories) {
        categories.map { category ->
            val standardCatalogInCat = globalCatalog.filter { it.category == category }.distinctBy { it.code }
            val standardCodes = standardCatalogInCat.map { it.code }.toSet()
            val customMaterialsInCat = materials.filter { it.category == category && !standardCodes.contains(it.code) }
            MaterialCategoryGroup(
                category = category,
                standardItems = standardCatalogInCat,
                customItems = customMaterialsInCat
            )
        }.filter { it.standardItems.isNotEmpty() || it.customItems.isNotEmpty() }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_material_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Añadir Material")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            groupedCategories.forEach { group ->
                val category = group.category
                item {
                    Text(
                        category.uppercase(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                // Render standard items
                group.standardItems.forEach { catItem ->
                        val matchingProjMaterial = materials.firstOrNull { it.code == catItem.code }
                        val qty = matchingProjMaterial?.quantity ?: 0.0

                        item(key = "mat_${catItem.code}") {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (matchingProjMaterial != null) {
                                            editingMaterial = matchingProjMaterial
                                        } else {
                                            editingMaterial = ProjectMaterial(
                                                projectId = projectId,
                                                code = catItem.code,
                                                description = catItem.name,
                                                category = catItem.category,
                                                unit = catItem.unit,
                                                quantity = 1.0,
                                                priceUnit = catItem.price,
                                                isAutoGenerated = false
                                            )
                                        }
                                    },
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (qty > 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(catItem.code, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                                            if (matchingProjMaterial?.isAutoGenerated == true) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text("AUTO", fontSize = 8.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp), fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                        Text(catItem.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text("Unidad: ${catItem.unit} • Precio: $${String.format(Locale.US, "%.2f", matchingProjMaterial?.priceUnit ?: catItem.price)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (qty > 0) {
                                            Text("Total: " + String.format(Locale.US, "$%.2f", qty * (matchingProjMaterial?.priceUnit ?: catItem.price)), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (qty > 0) {
                                            IconButton(
                                                onClick = {
                                                    if (matchingProjMaterial != null) {
                                                        val newQty = qty - 1.0
                                                        if (newQty <= 0) {
                                                            onDelete(matchingProjMaterial)
                                                        } else {
                                                            onUpdate(matchingProjMaterial.copy(quantity = newQty))
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Remove, contentDescription = "Restar", modifier = Modifier.size(18.dp))
                                            }
                                            Text(
                                                text = String.format(Locale.US, "%.1f", qty),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (matchingProjMaterial != null) {
                                                        onUpdate(matchingProjMaterial.copy(quantity = qty + 1.0))
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = "Sumar", modifier = Modifier.size(18.dp))
                                            }
                                        } else {
                                            Button(
                                                onClick = {
                                                    onAdd(
                                                        ProjectMaterial(
                                                            projectId = projectId,
                                                            code = catItem.code,
                                                            description = catItem.name,
                                                            category = catItem.category,
                                                            unit = catItem.unit,
                                                            quantity = 1.0,
                                                            priceUnit = catItem.price,
                                                            isAutoGenerated = false
                                                        )
                                                    )
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Añadir", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                // Render custom items
                group.customItems.forEach { customMat ->
                        item(key = "cust_mat_${customMat.id}") {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingMaterial = customMat },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(customMat.code, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                                        Text(customMat.description, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text("Unidad: ${customMat.unit} • Precio: $${String.format(Locale.US, "%.2f", customMat.priceUnit)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Total: " + String.format(Locale.US, "$%.2f", customMat.quantity * customMat.priceUnit), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                val newQty = customMat.quantity - 1.0
                                                if (newQty <= 0) {
                                                    onDelete(customMat)
                                                } else {
                                                    onUpdate(customMat.copy(quantity = newQty))
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Restar", modifier = Modifier.size(18.dp))
                                        }
                                        Text(
                                            text = String.format(Locale.US, "%.1f", customMat.quantity),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        IconButton(
                                            onClick = {
                                                onUpdate(customMat.copy(quantity = customMat.quantity + 1.0))
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Sumar", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

            if (globalCatalog.isEmpty() && materials.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        Text("No hay materiales en el catálogo o proyecto.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddMaterialDialog(
            catalog = globalCatalog,
            categories = categories,
            onDismiss = { showAddDialog = false },
            onConfirm = { onAdd(it); showAddDialog = false }
        )
    }

    if (editingMaterial != null) {
        EditMaterialDialog(
            material = editingMaterial!!,
            onDismiss = { editingMaterial = null },
            onConfirm = { onUpdate(it); editingMaterial = null },
            onDelete = { onDelete(it); editingMaterial = null }
        )
    }
}

@Composable
fun LaborTab(
    projectId: Long,
    labors: List<ProjectLabor>,
    globalRates: List<LaborRateItem>,
    onAdd: (ProjectLabor) -> Unit,
    onUpdate: (ProjectLabor) -> Unit,
    onDelete: (ProjectLabor) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingLabor by remember { mutableStateOf<ProjectLabor?>(null) }

    val categories = remember(globalRates, labors) {
        val predefined = listOf(
            "Tableros y Subtableros",
            "Puesta a Tierra",
            "Nicopresado",
            "Circuitos",
            "Acometidas",
            "Prolongación de Líneas",
            "Postes y Pie de Amigo",
            "Rupturas y Empotrado",
            "Canalización",
            "Iluminación",
            "Telecomunicaciones",
            "Sistemas Especiales",
            "Reparaciones",
            "Trabajos Exteriores",
            "Complementos"
        )
        val actual = (globalRates.map { it.category } + labors.map { it.category }).distinct()
        (predefined + actual).distinct()
    }

    val groupedCategories = remember(globalRates, labors, categories) {
        categories.map { category ->
            val standardRatesInCat = globalRates.filter { it.category == category }.distinctBy { it.code }
            val standardCodes = standardRatesInCat.map { it.code }.toSet()
            val customLaborsInCat = labors.filter { it.category == category && !standardCodes.contains(it.code) }
            LaborCategoryGroup(
                category = category,
                standardItems = standardRatesInCat,
                customItems = customLaborsInCat
            )
        }.filter { it.standardItems.isNotEmpty() || it.customItems.isNotEmpty() }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_labor_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Añadir Mano de Obra")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            groupedCategories.forEach { group ->
                val category = group.category
                item {
                    Text(
                        category.uppercase(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                // Render standard items
                group.standardItems.forEach { rateItem ->
                        val matchingProjLabor = labors.firstOrNull { it.code == rateItem.code }
                        val qty = matchingProjLabor?.quantity ?: 0.0

                        item(key = "std_${rateItem.code}") {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (matchingProjLabor != null) {
                                            editingLabor = matchingProjLabor
                                        } else {
                                            editingLabor = ProjectLabor(
                                                projectId = projectId,
                                                code = rateItem.code,
                                                description = rateItem.description,
                                                category = rateItem.category,
                                                unit = rateItem.unit,
                                                quantity = 1.0,
                                                rateUnit = rateItem.rate,
                                                isAutoGenerated = false
                                            )
                                        }
                                    },
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (qty > 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(rateItem.code, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                                            if (matchingProjLabor?.isAutoGenerated == true) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text("AUTO", fontSize = 8.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp), fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                        Text(rateItem.description, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text("Unidad: ${rateItem.unit} • Tarifa: $${String.format(Locale.US, "%.2f", matchingProjLabor?.rateUnit ?: rateItem.rate)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (qty > 0) {
                                            Text("Total: " + String.format(Locale.US, "$%.2f", qty * (matchingProjLabor?.rateUnit ?: rateItem.rate)), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (qty > 0) {
                                            IconButton(
                                                onClick = {
                                                    if (matchingProjLabor != null) {
                                                        val newQty = qty - 1.0
                                                        if (newQty <= 0) {
                                                            onDelete(matchingProjLabor)
                                                        } else {
                                                            onUpdate(matchingProjLabor.copy(quantity = newQty))
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Remove, contentDescription = "Restar", modifier = Modifier.size(18.dp))
                                            }
                                            Text(
                                                text = String.format(Locale.US, "%.1f", qty),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (matchingProjLabor != null) {
                                                        onUpdate(matchingProjLabor.copy(quantity = qty + 1.0))
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = "Sumar", modifier = Modifier.size(18.dp))
                                            }
                                        } else {
                                            Button(
                                                onClick = {
                                                    onAdd(
                                                        ProjectLabor(
                                                            projectId = projectId,
                                                            code = rateItem.code,
                                                            description = rateItem.description,
                                                            category = rateItem.category,
                                                            unit = rateItem.unit,
                                                            quantity = 1.0,
                                                            rateUnit = rateItem.rate,
                                                            isAutoGenerated = false
                                                        )
                                                    )
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Añadir", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                // Render custom items
                group.customItems.forEach { customLab ->
                        item(key = "cust_${customLab.id}") {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingLabor = customLab },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(customLab.code, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                                        Text(customLab.description, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text("Unidad: ${customLab.unit} • Tarifa: $${String.format(Locale.US, "%.2f", customLab.rateUnit)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Total: " + String.format(Locale.US, "$%.2f", customLab.quantity * customLab.rateUnit), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                val newQty = customLab.quantity - 1.0
                                                if (newQty <= 0) {
                                                    onDelete(customLab)
                                                } else {
                                                    onUpdate(customLab.copy(quantity = newQty))
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Restar", modifier = Modifier.size(18.dp))
                                        }
                                        Text(
                                            text = String.format(Locale.US, "%.1f", customLab.quantity),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        IconButton(
                                            onClick = {
                                                onUpdate(customLab.copy(quantity = customLab.quantity + 1.0))
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Sumar", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

            if (globalRates.isEmpty() && labors.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        Text("No hay mano de obra en el tarifario o proyecto.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddLaborDialog(
            rates = globalRates,
            categories = categories,
            onDismiss = { showAddDialog = false },
            onConfirm = { onAdd(it); showAddDialog = false }
        )
    }

    if (editingLabor != null) {
        EditLaborDialog(
            labor = editingLabor!!,
            onDismiss = { editingLabor = null },
            onConfirm = { onUpdate(it); editingLabor = null },
            onDelete = { onDelete(it); editingLabor = null }
        )
    }
}

@Composable
fun CatalogTab(
    catalog: List<MaterialCatalogItem>,
    rates: List<LaborRateItem>,
    onAddCatalog: (MaterialCatalogItem) -> Unit,
    onUpdateCatalog: (MaterialCatalogItem) -> Unit,
    onDeleteCatalog: (MaterialCatalogItem) -> Unit,
    onAddRate: (LaborRateItem) -> Unit,
    onUpdateRate: (LaborRateItem) -> Unit,
    onDeleteRate: (LaborRateItem) -> Unit,
    onAuditCatalog: ((Int) -> Unit) -> Unit
) {
    var innerTab by remember { mutableStateOf(0) } // 0 = Materiales, 1 = Mano de Obra
    var showAddDialog by remember { mutableStateOf(false) }
    var editingMaterialItem by remember { mutableStateOf<MaterialCatalogItem?>(null) }
    var editingRateItem by remember { mutableStateOf<LaborRateItem?>(null) }
    var showImportCsvDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabRow(
                selectedTabIndex = innerTab,
                modifier = Modifier.width(260.dp)
            ) {
                Tab(selected = innerTab == 0, onClick = { innerTab = 0 }, text = { Text("Precios", fontSize = 12.sp) })
                Tab(selected = innerTab == 1, onClick = { innerTab = 1 }, text = { Text("Tarifas L.", fontSize = 12.sp) })
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Audit button
                IconButton(
                    onClick = {
                        onAuditCatalog { count ->
                            Toast.makeText(
                                context,
                                if (count > 0) "Auditoría completada: Se eliminaron $count elementos duplicados."
                                else "Catálogo auditado: No se encontraron elementos duplicados.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    modifier = Modifier.testTag("audit_catalog_trigger")
                ) {
                    Icon(Icons.Default.FactCheck, contentDescription = "Auditar Catálogo")
                }

                // Import/Export buttons
                IconButton(
                    onClick = { showImportCsvDialog = true },
                    modifier = Modifier.testTag("import_csv_trigger")
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = "Importar/Pegar CSV")
                }
            }
        }

        Scaffold(
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_catalog_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Añadir al Catálogo")
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (innerTab == 0) {
                    items(catalog, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingMaterialItem = item },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.code, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                                    Text(item.name, fontSize = 14.sp)
                                    Text("${item.category} • Unidad: ${item.unit}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    String.format(Locale.US, "$%.2f", item.price),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                } else {
                    items(rates, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingRateItem = item },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.code, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                                    Text(item.description, fontSize = 14.sp)
                                    Text("${item.category} • Unidad: ${item.unit}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    String.format(Locale.US, "$%.2f", item.rate),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        if (innerTab == 0) {
            AddCatalogMaterialDialog(
                onDismiss = { showAddDialog = false },
                onConfirm = { onAddCatalog(it); showAddDialog = false }
            )
        } else {
            AddCatalogRateDialog(
                onDismiss = { showAddDialog = false },
                onConfirm = { onAddRate(it); showAddDialog = false }
            )
        }
    }

    if (editingMaterialItem != null) {
        EditCatalogMaterialDialog(
            item = editingMaterialItem!!,
            onDismiss = { editingMaterialItem = null },
            onConfirm = { onUpdateCatalog(it); editingMaterialItem = null },
            onDelete = { onDeleteCatalog(it); editingMaterialItem = null }
        )
    }

    if (editingRateItem != null) {
        EditCatalogRateDialog(
            item = editingRateItem!!,
            onDismiss = { editingRateItem = null },
            onConfirm = { onUpdateRate(it); editingRateItem = null },
            onDelete = { onDeleteRate(it); editingRateItem = null }
        )
    }

    if (showImportCsvDialog) {
        ImportCsvDialog(
            onDismiss = { showImportCsvDialog = false },
            onConfirm = { csvString ->
                try {
                    var importedCount = 0
                    val lines = csvString.split("\n")
                    lines.forEach { line ->
                        val parts = line.split(",").map { it.trim() }
                        if (parts.size >= 5) {
                            val code = parts[0]
                            val name = parts[1]
                            val cat = parts[2]
                            val unit = parts[3]
                            val price = parts[4].toDoubleOrNull() ?: 0.0
                            if (code.isNotEmpty() && name.isNotEmpty()) {
                                onAddCatalog(MaterialCatalogItem(code = code, name = name, category = cat, unit = unit, price = price, isCustom = true))
                                importedCount++
                            }
                        }
                    }
                    Toast.makeText(context, "Se importaron $importedCount materiales de precios CSV", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Error de importación: ${e.message}", Toast.LENGTH_LONG).show()
                }
                showImportCsvDialog = false
            }
        )
    }
}

// Dialogs

@Composable
fun AddMaterialDialog(
    catalog: List<MaterialCatalogItem>,
    categories: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (ProjectMaterial) -> Unit
) {
    var selectedItem by remember { mutableStateOf<MaterialCatalogItem?>(null) }
    var quantityText by remember { mutableStateOf("1") }
    var customPriceText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir Material") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Elige un material del catálogo general:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                
                // Simplified selection dropdown
                var dropdownExpanded by remember { mutableStateOf(false) }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { dropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedItem?.name ?: "Seleccionar material...")
                    }
                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        catalog.forEach { item ->
                            DropdownMenuItem(
                                text = { Text("${item.code} - ${item.name} ($${item.price})") },
                                onClick = { selectedItem = item; dropdownExpanded = false }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it },
                    label = { Text("Cantidad") },
                    modifier = Modifier.fillMaxWidth().testTag("add_mat_qty_input")
                )

                OutlinedTextField(
                    value = customPriceText,
                    onValueChange = { customPriceText = it },
                    placeholder = { Text(selectedItem?.price?.toString() ?: "Precio unitario") },
                    label = { Text("Precio Unitario Personalizado (Opcional)") },
                    modifier = Modifier.fillMaxWidth().testTag("add_mat_price_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val item = selectedItem
                    if (item != null) {
                        val qty = quantityText.toDoubleOrNull() ?: 1.0
                        val price = customPriceText.toDoubleOrNull() ?: item.price
                        onConfirm(
                            ProjectMaterial(
                                projectId = 0, // set by VM
                                code = item.code,
                                description = item.name,
                                category = item.category,
                                unit = item.unit,
                                quantity = qty,
                                priceUnit = price,
                                isAutoGenerated = false
                            )
                        )
                    }
                },
                enabled = selectedItem != null
            ) {
                Text("Añadir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun EditMaterialDialog(
    material: ProjectMaterial,
    onDismiss: () -> Unit,
    onConfirm: (ProjectMaterial) -> Unit,
    onDelete: (ProjectMaterial) -> Unit
) {
    var quantityText by remember { mutableStateOf(material.quantity.toString()) }
    var priceText by remember { mutableStateOf(material.priceUnit.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Material") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(material.description, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Código: ${material.code} • Unidad: ${material.unit}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it },
                    label = { Text("Cantidad") },
                    modifier = Modifier.fillMaxWidth().testTag("edit_mat_qty_input")
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Precio Unitario") },
                    modifier = Modifier.fillMaxWidth().testTag("edit_mat_price_input")
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = { onDelete(material) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
                Button(
                    onClick = {
                        val q = quantityText.toDoubleOrNull() ?: material.quantity
                        val p = priceText.toDoubleOrNull() ?: material.priceUnit
                        onConfirm(material.copy(quantity = q, priceUnit = p))
                    }
                ) {
                    Text("Guardar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun AddLaborDialog(
    rates: List<LaborRateItem>,
    categories: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (ProjectLabor) -> Unit
) {
    var selectedItem by remember { mutableStateOf<LaborRateItem?>(null) }
    var quantityText by remember { mutableStateOf("1") }
    var customRateText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir Mano de Obra") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Elige una actividad del catálogo:", fontSize = 12.sp, fontWeight = FontWeight.Bold)

                var dropdownExpanded by remember { mutableStateOf(false) }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { dropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedItem?.description ?: "Seleccionar actividad...")
                    }
                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        rates.forEach { item ->
                            DropdownMenuItem(
                                text = { Text("${item.code} - ${item.description} ($${item.rate})") },
                                onClick = { selectedItem = item; dropdownExpanded = false }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it },
                    label = { Text("Cantidad / Horas") },
                    modifier = Modifier.fillMaxWidth().testTag("add_lab_qty_input")
                )

                OutlinedTextField(
                    value = customRateText,
                    onValueChange = { customRateText = it },
                    placeholder = { Text(selectedItem?.rate?.toString() ?: "Tarifa unitaria") },
                    label = { Text("Tarifa Especial (Opcional)") },
                    modifier = Modifier.fillMaxWidth().testTag("add_lab_rate_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val item = selectedItem
                    if (item != null) {
                        val qty = quantityText.toDoubleOrNull() ?: 1.0
                        val rate = customRateText.toDoubleOrNull() ?: item.rate
                        onConfirm(
                            ProjectLabor(
                                projectId = 0,
                                code = item.code,
                                description = item.description,
                                category = item.category,
                                unit = item.unit,
                                quantity = qty,
                                rateUnit = rate,
                                isAutoGenerated = false
                            )
                        )
                    }
                },
                enabled = selectedItem != null
            ) {
                Text("Añadir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun EditLaborDialog(
    labor: ProjectLabor,
    onDismiss: () -> Unit,
    onConfirm: (ProjectLabor) -> Unit,
    onDelete: (ProjectLabor) -> Unit
) {
    var quantityText by remember { mutableStateOf(labor.quantity.toString()) }
    var rateText by remember { mutableStateOf(labor.rateUnit.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Actividad") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(labor.description, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Código: ${labor.code} • Unidad: ${labor.unit}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it },
                    label = { Text("Cantidad / Horas") },
                    modifier = Modifier.fillMaxWidth().testTag("edit_lab_qty_input")
                )

                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("Tarifa Unitaria") },
                    modifier = Modifier.fillMaxWidth().testTag("edit_lab_rate_input")
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = { onDelete(labor) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
                Button(
                    onClick = {
                        val q = quantityText.toDoubleOrNull() ?: labor.quantity
                        val r = rateText.toDoubleOrNull() ?: labor.rateUnit
                        onConfirm(labor.copy(quantity = q, rateUnit = r))
                    }
                ) {
                    Text("Guardar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun AddCatalogMaterialDialog(
    onDismiss: () -> Unit,
    onConfirm: (MaterialCatalogItem) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Canalización") }
    var unit by remember { mutableStateOf("u") }
    var priceText by remember { mutableStateOf("") }

    val categories = listOf("Canalización", "Conductores", "Dispositivos", "Distribución", "Otros")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir al Catálogo de Materiales") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Código (ej. MAT-01)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre del Material") }, modifier = Modifier.fillMaxWidth())
                
                var dropdownExpanded by remember { mutableStateOf(false) }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { dropdownExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Categoría: $category")
                    }
                    DropdownMenu(expanded = dropdownExpanded, onDismissRequest = { dropdownExpanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(text = { Text(cat) }, onClick = { category = cat; dropdownExpanded = false })
                        }
                    }
                }

                OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unidad (u, m, ft)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Precio Estándar") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = priceText.toDoubleOrNull() ?: 0.0
                    onConfirm(MaterialCatalogItem(code = code, name = name, category = category, unit = unit, price = p, isCustom = true))
                },
                enabled = code.isNotEmpty() && name.isNotEmpty()
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun EditCatalogMaterialDialog(
    item: MaterialCatalogItem,
    onDismiss: () -> Unit,
    onConfirm: (MaterialCatalogItem) -> Unit,
    onDelete: (MaterialCatalogItem) -> Unit
) {
    var name by remember { mutableStateOf(item.name) }
    var priceText by remember { mutableStateOf(item.price.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Catálogo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Código: ${item.code}", fontWeight = FontWeight.Bold)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre del Material") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Precio Estándar") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onDelete(item) }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text("Eliminar")
                }
                Button(onClick = {
                    val p = priceText.toDoubleOrNull() ?: item.price
                    onConfirm(item.copy(name = name, price = p))
                }) {
                    Text("Guardar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun AddCatalogRateDialog(
    onDismiss: () -> Unit,
    onConfirm: (LaborRateItem) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Canalización") }
    var unit by remember { mutableStateOf("u") }
    var rateText by remember { mutableStateOf("") }

    val categories = listOf("Canalización", "Conductores", "Dispositivos", "Tableros", "Acometida", "Servicios")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir al Catálogo de Mano de Obra") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Código (ej. LAB-01)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Descripción del Trabajo") }, modifier = Modifier.fillMaxWidth())

                var dropdownExpanded by remember { mutableStateOf(false) }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { dropdownExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Categoría: $category")
                    }
                    DropdownMenu(expanded = dropdownExpanded, onDismissRequest = { dropdownExpanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(text = { Text(cat) }, onClick = { category = cat; dropdownExpanded = false })
                        }
                    }
                }

                OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unidad (u, m, Global)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = rateText, onValueChange = { rateText = it }, label = { Text("Tarifa Estándar") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val r = rateText.toDoubleOrNull() ?: 0.0
                    onConfirm(LaborRateItem(code = code, description = description, category = category, unit = unit, rate = r))
                },
                enabled = code.isNotEmpty() && description.isNotEmpty()
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun EditCatalogRateDialog(
    item: LaborRateItem,
    onDismiss: () -> Unit,
    onConfirm: (LaborRateItem) -> Unit,
    onDelete: (LaborRateItem) -> Unit
) {
    var description by remember { mutableStateOf(item.description) }
    var rateText by remember { mutableStateOf(item.rate.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Tarifa de Trabajo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Código: ${item.code}", fontWeight = FontWeight.Bold)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Descripción de Actividad") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = rateText, onValueChange = { rateText = it }, label = { Text("Tarifa Estándar") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onDelete(item) }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text("Eliminar")
                }
                Button(onClick = {
                    val r = rateText.toDoubleOrNull() ?: item.rate
                    onConfirm(item.copy(description = description, rate = r))
                }) {
                    Text("Guardar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun ImportCsvDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pastedCsv by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pegar e Importar Precios CSV") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Pega el contenido CSV (formato: Código, Nombre, Categoría, Unidad, Precio):", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = pastedCsv,
                    onValueChange = { pastedCsv = it },
                    placeholder = { Text("MAT-01, Tubo PVC, Canalización, u, 1.50\nMAT-02, Alambre Cobre, Conductores, m, 0.45") },
                    modifier = Modifier.fillMaxWidth().height(150.dp).testTag("csv_pasted_input"),
                    maxLines = 10
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pastedCsv) },
                enabled = pastedCsv.isNotBlank()
            ) {
                Text("Importar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
