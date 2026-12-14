package com.example.ui.load

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LoadSchedule
import com.example.ui.theme.ElectroTheme
import com.example.ui.theme.ElectroTitle
import com.example.ui.theme.LocalBlueprintColors
import com.example.ui.theme.TechnicalTagStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoadSchedulesListScreen(
    viewModel: LoadSchedulesListViewModel,
    onBack: () -> Unit,
    onOpenSchedule: (Long) -> Unit
) {
    val context = LocalContext.current
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val circuitsBySchedule by viewModel.circuitsBySchedule.collectAsStateWithLifecycle()
    val projectNames by viewModel.electricalProjectNames.collectAsStateWithLifecycle()
    val bpColors = LocalBlueprintColors.current

    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var scheduleToDelete by remember { mutableStateOf<LoadSchedule?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importDocument(context, uri) }

    val filtered = remember(schedules, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) schedules
        else schedules.filter {
            it.name.lowercase(Locale.ROOT).contains(q) ||
                it.client.lowercase(Locale.ROOT).contains(q)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        ElectroTitle("Cuadros de carga", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "${schedules.size} ${if (schedules.size == 1) "cuadro guardado" else "cuadros guardados"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("loads_list_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                actions = {
                    IconButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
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
                text = { Text("Nuevo cuadro", fontWeight = FontWeight.SemiBold) },
                shape = RoundedCornerShape(ElectroTheme.style.buttonRadius),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_load_schedule_fab")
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
                placeholder = { Text("Buscar cuadro de carga o cliente...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Limpiar")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.widthIn(max = 360.dp)
                    ) {
                        Icon(
                            Icons.Default.TableChart,
                            contentDescription = null,
                            tint = bpColors.outlet,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            if (searchQuery.isNotBlank()) "Sin resultados" else "Crea tu primer cuadro de carga",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Diseña tableros monofásicos o trifásicos con cálculo automático de fases, desbalance y exportación a PDF.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showCreateDialog = true },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nuevo cuadro de carga")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { schedule ->
                        val circuits = circuitsBySchedule[schedule.id].orEmpty()
                        val totalVA = circuits.sumOf { it.installedLoad.toDouble() }
                        val linkedProject = schedule.projectId?.let { projectNames[it] }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, bpColors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("load_schedule_card_${schedule.id}")
                                .clickable { onOpenSchedule(schedule.id) }
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        if (linkedProject != null) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.padding(bottom = 4.dp)
                                            ) {
                                                Text(
                                                    "Proyecto: $linkedProject",
                                                    style = TechnicalTagStyle,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            schedule.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${schedule.client.ifBlank { "Sin cliente" }} · ${schedule.date.ifBlank { "Hoy" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = { viewModel.exportScheduleFile(context, schedule.id) }) {
                                            Icon(Icons.Default.Share, contentDescription = "Compartir")
                                        }
                                        IconButton(onClick = { scheduleToDelete = schedule }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AssistChip(
                                        onClick = { onOpenSchedule(schedule.id) },
                                        label = { Text("${circuits.size} circuitos") }
                                    )
                                    AssistChip(
                                        onClick = { onOpenSchedule(schedule.id) },
                                        label = { Text(String.format(Locale.US, "%.0f VA", totalVA)) }
                                    )
                                    AssistChip(
                                        onClick = { onOpenSchedule(schedule.id) },
                                        label = { Text("${schedule.cabinetSize} esp.") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateLoadScheduleDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, client, address, sysType, size, brand, embedded, reserve, fd ->
                viewModel.createSchedule(
                    name, client, address, sysType, size, brand, embedded, reserve, fd
                ) { newId ->
                    showCreateDialog = false
                    onOpenSchedule(newId)
                }
            }
        )
    }

    scheduleToDelete?.let { sched ->
        AlertDialog(
            onDismissRequest = { scheduleToDelete = null },
            title = { Text("Eliminar cuadro de carga") },
            text = { Text("¿Eliminar \"${sched.name}\" y todos sus circuitos?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSchedule(sched)
                        scheduleToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { scheduleToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun CreateLoadScheduleDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, Int, String, Boolean, Float, Float) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var client by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var systemType by remember { mutableStateOf("MONOFASICO_120_240") }
    var cabinetSize by remember { mutableStateOf(12) }
    var brand by remember { mutableStateOf("Square D") }
    var isEmbedded by remember { mutableStateOf(true) }
    var reserve by remember { mutableStateOf("30") }
    var demandFactor by remember { mutableStateOf("0.70") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo cuadro de carga", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del tablero / cuadro *") },
                    placeholder = { Text("Ej. Tablero Principal TP-1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_load_schedule_name")
                )
                OutlinedTextField(
                    value = client,
                    onValueChange = { client = it },
                    label = { Text("Cliente") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Dirección / Ubicación") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Sistema eléctrico", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = systemType == "MONOFASICO_120_240",
                        onClick = { systemType = "MONOFASICO_120_240" },
                        label = { Text("Monofásico 120/240V") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = systemType == "TRIFASICO",
                        onClick = { systemType = "TRIFASICO" },
                        label = { Text("Trifásico") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text("Marca") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cabinetSize.toString(),
                        onValueChange = { cabinetSize = it.toIntOrNull() ?: 12 },
                        label = { Text("Espacios") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reserve,
                        onValueChange = { reserve = it },
                        label = { Text("Reserva %") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = demandFactor,
                        onValueChange = { demandFactor = it },
                        label = { Text("Factor Demanda") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Montaje empotrado", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isEmbedded, onCheckedChange = { isEmbedded = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        name,
                        client,
                        address,
                        systemType,
                        cabinetSize.coerceIn(4, 84),
                        brand,
                        isEmbedded,
                        reserve.toFloatOrNull() ?: 30f,
                        demandFactor.toFloatOrNull() ?: 0.70f
                    )
                },
                modifier = Modifier.testTag("confirm_create_load_schedule_btn")
            ) { Text("Crear") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
