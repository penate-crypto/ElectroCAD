package com.example.ui.plans

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppSettings
import com.example.data.CadElement
import com.example.data.Project
import com.example.ui.cad.CadCanvasDrawer
import com.example.ui.cad.CadCanvasRenderCache
import com.example.ui.cad.ElectricalSymbols
import com.example.ui.theme.ElectroTheme
import com.example.ui.theme.ElectroTitle
import com.example.ui.theme.LocalBlueprintColors
import com.example.ui.theme.TechnicalTagStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansListScreen(
    viewModel: PlansViewModel,
    onBack: () -> Unit,
    onOpenPlan: (Long) -> Unit,
    onOpenSymbolLibrary: () -> Unit
) {
    val context = LocalContext.current
    val plans by viewModel.allPlans.collectAsStateWithLifecycle()
    val elementsByPlan by viewModel.elementsByPlan.collectAsStateWithLifecycle()
    val projectNames by viewModel.electricalProjectNames.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bpColors = LocalBlueprintColors.current

    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var planToDelete by remember { mutableStateOf<Project?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importDocument(context, uri)
    }

    val filteredPlans = remember(plans, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) plans
        else plans.filter {
            it.name.lowercase(Locale.ROOT).contains(q) ||
                it.client.lowercase(Locale.ROOT).contains(q) ||
                it.city.lowercase(Locale.ROOT).contains(q)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        ElectroTitle("Planos eléctricos", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "${plans.size} ${if (plans.size == 1) "plano guardado" else "planos guardados"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("plans_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenSymbolLibrary,
                        modifier = Modifier.testTag("plans_symbols_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "Librería de símbolos", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = { importLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.testTag("plans_import_btn")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = "Importar archivo .electrocad")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nuevo plano", fontWeight = FontWeight.SemiBold) },
                shape = RoundedCornerShape(ElectroTheme.style.buttonRadius),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_plan_fab")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar por nombre, cliente o ciudad...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("plans_search_input")
            )

            if (filteredPlans.isEmpty()) {
                PlansEmptyState(
                    isSearching = searchQuery.isNotBlank(),
                    onCreateClick = { showCreateDialog = true },
                    onClearSearch = { searchQuery = "" }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(filteredPlans, key = { it.id }) { plan ->
                        val planElements = elementsByPlan[plan.id].orEmpty()
                        val linkedProjectName = plan.electricalProjectId?.let { projectNames[it] }
                        PlanStandaloneCard(
                            plan = plan,
                            elements = planElements,
                            linkedProjectName = linkedProjectName,
                            settings = settings,
                            onOpen = { onOpenPlan(plan.id) },
                            onShare = { viewModel.exportPlanFile(context, plan.id) },
                            onDelete = { planToDelete = plan }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlanDialog(
            defaultDesigner = settings.creatorProfile.displayName,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, client, address, city, dept, country, scale, unit, obs, designer ->
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                viewModel.createPlan(
                    name, client, address, city, dept, country, today, scale, unit, obs, designer
                ) { newId ->
                    showCreateDialog = false
                    onOpenPlan(newId)
                }
            }
        )
    }

    planToDelete?.let { plan ->
        AlertDialog(
            onDismissRequest = { planToDelete = null },
            title = { Text("Eliminar plano eléctrico") },
            text = { Text("¿Seguro que deseas eliminar \"${plan.name}\"? Esta acción no se puede deshacer.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePlan(plan)
                        planToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { planToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun PlanStandaloneCard(
    plan: Project,
    elements: List<CadElement>,
    linkedProjectName: String?,
    settings: AppSettings,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val bpColors = LocalBlueprintColors.current
    val previewCache = remember { CadCanvasRenderCache() }
    val symbolCount = remember(elements) { elements.count { it.type == "SYMBOL" } }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bpColors.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plan_card_${plan.id}")
            .clickable(onClick = onOpen)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(MaterialTheme.colorScheme.background, bpColors.surfaceElevated)
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    CadCanvasDrawer.drawPlanMiniPreview(
                        drawScope = this,
                        elements = elements,
                        isDark = bpColors.isDark,
                        settings = settings,
                        cache = previewCache
                    )
                }

                if (elements.isEmpty()) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Architecture,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            "Lienzo vacío · Toca para diseñar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }

                if (linkedProjectName != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Proyecto: $linkedProjectName",
                            style = TechnicalTagStyle,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, bpColors.border)
                    ) {
                        Text(
                            text = "ESC ${plan.scale}",
                            style = TechnicalTagStyle,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, bpColors.border)
                    ) {
                        Text(
                            text = "${elements.size} elem · $symbolCount símb",
                            style = TechnicalTagStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = bpColors.border)

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = plan.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = plan.client.ifBlank { "Sin cliente" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (plan.date.isNotBlank()) {
                                Text(
                                    text = plan.date,
                                    style = TechnicalTagStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row {
                        IconButton(onClick = onShare) {
                            Icon(Icons.Default.Share, contentDescription = "Compartir plano", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar plano", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Abrir editor CAD")
                }
            }
        }
    }
}

@Composable
private fun PlansEmptyState(
    isSearching: Boolean,
    onCreateClick: () -> Unit,
    onClearSearch: () -> Unit
) {
    val bpColors = LocalBlueprintColors.current
    val primary = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.widthIn(max = 360.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, bpColors.border),
                modifier = Modifier.size(136.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    val w = size.width
                    val h = size.height
                    for (i in 1..4) {
                        drawLine(bpColors.gridMajor, Offset(w * i / 5f, 0f), Offset(w * i / 5f, h), strokeWidth = 1f)
                        drawLine(bpColors.gridMajor, Offset(0f, h * i / 5f), Offset(w, h * i / 5f), strokeWidth = 1f)
                    }
                    drawRoundRect(
                        color = primary.copy(alpha = 0.85f),
                        topLeft = Offset(w * 0.14f, h * 0.16f),
                        size = Size(w * 0.72f, h * 0.68f),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(width = 3f)
                    )
                    ElectricalSymbols.drawToCompose(this, "LAMP", Offset(w * 0.50f, h * 0.44f), w * 0.12f, bpColors.lighting)
                    ElectricalSymbols.drawToCompose(this, "SWITCH_SIMPLE", Offset(w * 0.28f, h * 0.70f), w * 0.09f, bpColors.switches)
                    ElectricalSymbols.drawToCompose(this, "OUTLET_DOUBLE", Offset(w * 0.74f, h * 0.66f), w * 0.09f, bpColors.outlet)
                }
            }

            Text(
                text = if (isSearching) "Sin resultados" else "Diseña tu primer plano eléctrico",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = if (isSearching) {
                    "No se encontraron planos que coincidan con tu búsqueda."
                } else {
                    "Crea planos unifilares residenciales independientes con simbología profesional y exportación a PDF."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = if (isSearching) onClearSearch else onCreateClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("plans_empty_cta_btn")
            ) {
                Icon(if (isSearching) Icons.Default.Refresh else Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isSearching) "Mostrar todos" else "Crear primer plano")
            }
        }
    }
}

@Composable
private fun CreatePlanDialog(
    defaultDesigner: String,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var client by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var scale by remember { mutableStateOf("1:50") }
    var unit by remember { mutableStateOf("m") }
    var designer by remember { mutableStateOf(defaultDesigner) }
    var observations by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo plano eléctrico", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del plano *") },
                    placeholder = { Text("Ej. Planta Baja Familia López") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("plan_name_input")
                )
                OutlinedTextField(
                    value = client,
                    onValueChange = { client = it },
                    label = { Text("Cliente") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = scale,
                        onValueChange = { scale = it },
                        label = { Text("Escala") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unidad (m/ft)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = designer,
                    onValueChange = { designer = it },
                    label = { Text("Proyectista / Instalador") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { showAdvanced = !showAdvanced }, contentPadding = PaddingValues(0.dp)) {
                    Icon(if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showAdvanced) "Ocultar ubicación y notas" else "Agregar ubicación y notas")
                }
                AnimatedVisibility(visible = showAdvanced) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Dirección") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Ciudad") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
                            OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("País") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = observations, onValueChange = { observations = it }, label = { Text("Observaciones") }, maxLines = 2, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, client, address, city, department, country, scale, unit, observations, designer) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("confirm_create_plan_btn")
            ) {
                Text("Crear plano")
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
