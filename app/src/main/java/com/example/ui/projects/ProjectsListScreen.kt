package com.example.ui.projects

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Project

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsListScreen(
    viewModel: ProjectsViewModel,
    onProjectClick: (Long) -> Unit,
    onLoadScheduleClick: (Long) -> Unit,
    onBudgetClick: (Long) -> Unit,
    onOpenSymbolLibrary: () -> Unit
) {
    val projects by viewModel.allProjects.collectAsState()
    var showCreateDialog by remember { mutableStateFlow(false) }
    var activeMenuTab by remember { mutableStateOf(0) } // 0 = Planos CAD, 1 = Cuadro de Carga, 2 = Presupuestos
    val context = LocalContext.current

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            viewModel.importProject(context, it)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ElectricBolt,
                            contentDescription = "Logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "ElectroCAD Residencial",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { importLauncher.launch("*/*") }) {
                        Icon(
                            imageVector = Icons.Default.FileDownload,
                            contentDescription = "Importar Proyecto (.electrocad)",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onOpenSymbolLibrary) {
                        Icon(
                            imageVector = Icons.Default.Category,
                            contentDescription = "Biblioteca de Símbolos",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = activeMenuTab == 0,
                    onClick = { activeMenuTab = 0 },
                    icon = { Icon(Icons.Default.DesignServices, contentDescription = null) },
                    label = { Text("Planos CAD") },
                    modifier = Modifier.testTag("planos_cad_tab")
                )
                NavigationBarItem(
                    selected = activeMenuTab == 1,
                    onClick = { activeMenuTab = 1 },
                    icon = { Icon(Icons.Default.TableChart, contentDescription = null) },
                    label = { Text("Cuadros de Carga") },
                    modifier = Modifier.testTag("cuadros_carga_tab")
                )
                NavigationBarItem(
                    selected = activeMenuTab == 2,
                    onClick = { activeMenuTab = 2 },
                    icon = { Icon(Icons.Default.Calculate, contentDescription = null) },
                    label = { Text("Presupuestos") },
                    modifier = Modifier.testTag("presupuestos_tab")
                )
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Default.Add, "Nuevo Proyecto") },
                text = { Text("Crear Proyecto") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_project_fab")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (projects.isEmpty()) {
                // Empty State
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.DesignServices,
                        contentDescription = "Sin planos",
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        modifier = Modifier.size(96.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Bienvenido a ElectroCAD",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Crea tu primer proyecto de plano eléctrico residencial utilizando el editor CAD integrado.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { showCreateDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Comenzar Ahora")
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                if (activeMenuTab == 0) {
                                    Text(
                                        "Fase 1: Editor de Planos CAD",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Diseña muros, puertas, ventanas, añade tomacorrientes, lámparas, interruptores configurables y traza canalizaciones en capas de forma interactiva.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                    )
                                } else if (activeMenuTab == 1) {
                                    Text(
                                        "Fase 2: Elaboración de Cuadros de Carga",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Elige un proyecto para configurar y calcular su cuadro de cargas, equilibrar las fases, verificar cumplimiento de breakers y exportar reporte técnico PDF.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                    )
                                } else {
                                    Text(
                                        "Fase 3: Materiales, Presupuesto y Mano de Obra",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Genera automáticamente la lista de materiales, longitudes exactas de conductores y canalizaciones, y el presupuesto de mano de obra eléctrica con reportes profesionales.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            "Proyectos Guardados",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    items(projects, key = { it.id }) { project ->
                        ProjectItem(
                            project = project,
                            onProjectClick = { 
                                when (activeMenuTab) {
                                    0 -> onProjectClick(project.id)
                                    1 -> onLoadScheduleClick(project.id)
                                    else -> onBudgetClick(project.id)
                                }
                            },
                            onShare = { viewModel.exportProject(context, project.id) },
                            onDelete = { viewModel.deleteProject(project) }
                        )
                    }
                }
            }

            if (showCreateDialog) {
                CreateProjectDialog(
                    onDismiss = { showCreateDialog = false },
                    onCreate = { name, client, address, city, dept, country, date, scale, unit, obs, designer ->
                        viewModel.createProject(name, client, address, city, dept, country, date, scale, unit, obs, designer) { newId ->
                            showCreateDialog = false
                            when (activeMenuTab) {
                                0 -> onProjectClick(newId)
                                1 -> onLoadScheduleClick(newId)
                                else -> onBudgetClick(newId)
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun ProjectItem(
    project: Project,
    onProjectClick: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onProjectClick() }
            .testTag("project_card_${project.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    project.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "Cliente: ${project.client}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "Diseñador: ${project.designer.ifEmpty { "Diseñador General" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "${project.city}, ${project.country}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SuggestionChip(
                        onClick = {},
                        label = { Text("Escala ${project.scale}") },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            labelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    SuggestionChip(
                        onClick = {},
                        label = { Text("Unidad: ${if (project.unitOfMeasure == "ft") "Pies" else "Metros"}") }
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxHeight()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("share_project_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir proyecto",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_project_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Eliminar proyecto",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Icon(
                    imageVector = Icons.Default.ArrowForwardIos,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun CreateProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (
        name: String, client: String, address: String, city: String,
        dept: String, country: String, date: String, scale: String,
        unit: String, observations: String, designer: String
    ) -> Unit
) {
    var name by remember { mutableStateFlow("") }
    var client by remember { mutableStateFlow("") }
    var designer by remember { mutableStateFlow("") }
    var address by remember { mutableStateFlow("") }
    var city by remember { mutableStateFlow("") }
    var dept by remember { mutableStateFlow("") }
    var country by remember { mutableStateFlow("") }
    var scale by remember { mutableStateFlow("1:50") }
    var unitOfMeasure by remember { mutableStateFlow("m") } // "m" or "ft"
    var observations by remember { mutableStateFlow("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Crear Nuevo Proyecto",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nombre del Proyecto *") },
                        modifier = Modifier.fillMaxWidth().testTag("input_project_name"),
                        singleLine = true
                    )
                }
                item {
                    OutlinedTextField(
                        value = client,
                        onValueChange = { client = it },
                        label = { Text("Cliente *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    OutlinedTextField(
                        value = designer,
                        onValueChange = { designer = it },
                        label = { Text("Nombre del Diseñador *") },
                        modifier = Modifier.fillMaxWidth().testTag("input_project_designer"),
                        singleLine = true
                    )
                }
                item {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Dirección") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text("Ciudad") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = dept,
                            onValueChange = { dept = it },
                            label = { Text("Departamento") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it },
                        label = { Text("País") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    Text(
                        "Parámetros del Plano",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Scale select
                        var expandedScale by remember { mutableStateFlow(false) }
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { expandedScale = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Escala: $scale")
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = expandedScale,
                                onDismissRequest = { expandedScale = false }
                            ) {
                                listOf("1:1", "1:0.5", "1:0.2", "1:20", "1:50", "1:100", "1:200").forEach { sc ->
                                    DropdownMenuItem(
                                        text = { Text(sc) },
                                        onClick = {
                                            scale = sc
                                            expandedScale = false
                                        }
                                    )
                                }
                            }
                        }

                        // Unit of measure
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = unitOfMeasure == "m",
                                    onClick = { unitOfMeasure = "m" }
                                )
                                Text("m (Metros)", fontSize = 12.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = unitOfMeasure == "ft",
                                    onClick = { unitOfMeasure = "ft" }
                                )
                                Text("ft (Pies)", fontSize = 12.sp)
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = observations,
                        onValueChange = { observations = it },
                        label = { Text("Observaciones / Notas") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        name, client, address, city, dept, country,
                        "2026-07-15", scale, unitOfMeasure, observations, designer
                    )
                },
                enabled = name.isNotBlank() && client.isNotBlank() && designer.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_project")
            ) {
                Text("Crear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

// Extension to represent mutable state concisely
fun <T> mutableStateFlow(value: T) = mutableStateOf(value)
