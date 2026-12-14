package com.example.ui.load

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.LoadCircuit
import com.example.data.LoadSchedule
import com.example.ui.theme.ElectroTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoadScheduleScreen(
    viewModel: LoadScheduleViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val schedule by viewModel.currentSchedule.collectAsState()
    val linkedProject by viewModel.linkedProject.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val circuits by viewModel.circuits.collectAsState()

    // Real-time calculation values
    val totalLoad by viewModel.totalInstalledLoad.collectAsState()
    val reserveVA by viewModel.reserveVA.collectAsState()
    val totalWithReserve by viewModel.totalLoadWithReserve.collectAsState()
    val demandFactor by viewModel.demandFactor.collectAsState()
    val totalDemandVA by viewModel.totalDemandVA.collectAsState()
    val totalDemandCurrent by viewModel.totalDemandCurrent.collectAsState()
    val phaseAAmps by viewModel.phaseAAmps.collectAsState()
    val phaseBAmps by viewModel.phaseBAmps.collectAsState()
    val phaseAVA by viewModel.phaseAVA.collectAsState()
    val phaseBVA by viewModel.phaseBVA.collectAsState()
    val desbalancePercent by viewModel.desbalancePercent.collectAsState()
    val recommendations by viewModel.recommendations.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingCircuit by remember { mutableStateOf<LoadCircuit?>(null) }
    var showMetadataDialog by remember { mutableStateOf(false) }
    var showPdfCustomizer by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(0) } // 0 = Cuadro, 1 = Análisis

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            schedule?.name ?: "Cuadro de Carga",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = buildString {
                            if (!schedule?.client.isNullOrBlank()) append("Cliente: ${schedule?.client}")
                            if (linkedProject != null) {
                                if (isNotEmpty()) append(" · ")
                                append("Proyecto: ${linkedProject?.name}")
                            }
                            if (isEmpty()) {
                                append(if (schedule?.systemType == "TRIFASICO") "Sistema Trifásico" else "Sistema Monofásico 120/240V")
                            }
                        }
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("load_schedule_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                actions = {
                    IconButton(onClick = { showMetadataDialog = true }) {
                        Icon(Icons.Default.EditNote, contentDescription = "Editar datos del cuadro")
                    }
                    if (linkedProject?.planId != null) {
                        IconButton(
                            onClick = {
                                viewModel.syncLoadsFromLinkedPlan { synced ->
                                    val msg = if (synced > 0) {
                                        "Importados $synced circuito(s) desde el plano eléctrico"
                                    } else {
                                        "Agrega símbolos eléctricos en el plano del proyecto primero"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.testTag("sync_cad_loads_btn")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = "Importar desde plano")
                        }
                    }
                    IconButton(
                        onClick = { showPdfCustomizer = true },
                        modifier = Modifier.testTag("export_load_schedule_pdf_btn")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Exportar PDF")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (activeTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    icon = { Icon(Icons.Default.Add, "Agregar Circuito") },
                    text = { Text("Agregar Circuito") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_circuit_fab")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Configuration summary row (Super compact design)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Configuración del Tablero",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Instalación: ", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                            OutlinedButton(
                                onClick = { viewModel.updateIsEmbedded(!(schedule?.isEmbedded ?: true)) },
                                modifier = Modifier.height(28.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(if (schedule?.isEmbedded == true) "Empotrado" else "Superficial", fontSize = 10.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Spaces Selection
                        Box(modifier = Modifier.weight(1f)) {
                            var expandedSize by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = { expandedSize = true },
                                modifier = Modifier.fillMaxWidth().height(28.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Espacios: ${schedule?.cabinetSize ?: 12}", fontSize = 10.sp)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(
                                expanded = expandedSize,
                                onDismissRequest = { expandedSize = false }
                            ) {
                                listOf(8, 12, 16, 24, 30, 42).forEach { size ->
                                    DropdownMenuItem(
                                        text = { Text("$size Espacios", fontSize = 12.sp) },
                                        onClick = {
                                            viewModel.updateCabinetSize(size)
                                            expandedSize = false
                                        }
                                    )
                                }
                            }
                        }

                        // Reserve Config
                        Box(modifier = Modifier.weight(1f)) {
                            var expandedReserve by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = { expandedReserve = true },
                                modifier = Modifier.fillMaxWidth().height(28.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Reserva: ${(schedule?.reservePercent ?: 30f).toInt()}%", fontSize = 10.sp)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(
                                expanded = expandedReserve,
                                onDismissRequest = { expandedReserve = false }
                            ) {
                                listOf(0f, 10f, 15f, 20f, 30f, 40f, 50f).forEach { r ->
                                    DropdownMenuItem(
                                        text = { Text("$r%", fontSize = 12.sp) },
                                        onClick = {
                                            viewModel.updateReservePercent(r)
                                            expandedReserve = false
                                        }
                                    )
                                }
                            }
                        }

                        // Demand Factor
                        Box(modifier = Modifier.weight(1f)) {
                            var expandedFd by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = { expandedFd = true },
                                modifier = Modifier.fillMaxWidth().height(28.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("F.D.: ${schedule?.demandFactor ?: 0.70f}", fontSize = 10.sp)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(
                                expanded = expandedFd,
                                onDismissRequest = { expandedFd = false }
                            ) {
                                listOf(0.50f, 0.60f, 0.70f, 0.80f, 0.90f, 1.00f).forEach { fd ->
                                    DropdownMenuItem(
                                        text = { Text(fd.toString(), fontSize = 12.sp) },
                                        onClick = {
                                            viewModel.updateDemandFactor(fd)
                                            expandedFd = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Screen Tabs
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Cuadro", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.TableChart, contentDescription = null) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Análisis", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.Analytics, contentDescription = null) }
                )
            }

            // Active Panel
            Box(modifier = Modifier.weight(1f)) {
                when (activeTab) {
                    0 -> {
                        CircuitScheduleTab(
                            circuits = circuits,
                            viewModel = viewModel,
                            onEdit = { editingCircuit = it },
                            totalLoad = totalLoad,
                            reserveVA = reserveVA,
                            totalWithReserve = totalWithReserve,
                            demandFactor = demandFactor,
                            totalDemandVA = totalDemandVA,
                            totalDemandCurrent = totalDemandCurrent,
                            phaseAAmps = phaseAAmps,
                            phaseBAmps = phaseBAmps,
                            phaseAVA = phaseAVA,
                            phaseBVA = phaseBVA,
                            desbalancePercent = desbalancePercent
                        )
                    }
                    1 -> {
                        AnalysisAndRecommendationsTab(
                            circuits = circuits,
                            schedule = schedule,
                            totalDemandVA = totalDemandVA,
                            totalDemandCurrent = totalDemandCurrent,
                            desbalancePercent = desbalancePercent,
                            recommendations = recommendations
                        )
                    }
                }
            }
        }

        // Add Dialog
        if (showAddDialog) {
            AddEditCircuitDialog(
                allCircuits = circuits,
                onDismiss = { showAddDialog = false },
                onSave = { cNum, spaces, poles, volt, wires, load, ampA, ampB, breaker, size, color, desc, brand, isManual ->
                    viewModel.addCircuit(
                        cNum, spaces, poles, volt, wires, load, ampA, ampB, breaker, size, color, desc, brand, isManual
                    )
                    showAddDialog = false
                },
                defaultCircuitNumber = (circuits.size + 1).toString()
            )
        }

        // Edit Dialog
        if (editingCircuit != null) {
            AddEditCircuitDialog(
                circuit = editingCircuit,
                allCircuits = circuits,
                onDismiss = { editingCircuit = null },
                onSave = { cNum, spaces, poles, volt, wires, load, ampA, ampB, breaker, size, color, desc, brand, isManual ->
                    editingCircuit?.let {
                        viewModel.updateCircuit(
                            it.copy(
                                circuitNumber = cNum,
                                spacesOccupied = spaces,
                                poles = poles,
                                voltage = volt,
                                numWires = wires,
                                installedLoad = load,
                                ampsPhaseA = ampA,
                                ampsPhaseB = ampB,
                                breakerSize = breaker,
                                conductorSize = size,
                                conductorColor = color,
                                description = desc,
                                breakerBrand = brand,
                                isManualAmps = isManual
                            )
                        )
                    }
                    editingCircuit = null
                },
                defaultCircuitNumber = editingCircuit?.circuitNumber ?: ""
            )
        }

        if (showMetadataDialog && schedule != null) {
            val s = schedule!!
            var name by remember(s) { mutableStateOf(s.name) }
            var client by remember(s) { mutableStateOf(s.client) }
            var address by remember(s) { mutableStateOf(s.address) }
            var systemType by remember(s) { mutableStateOf(s.systemType) }
            var brand by remember(s) { mutableStateOf(s.mainBreakerBrand) }

            AlertDialog(
                onDismissRequest = { showMetadataDialog = false },
                title = { Text("Datos del cuadro de carga", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Cliente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Dirección") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Marca tablero") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = systemType == "MONOFASICO_120_240",
                                onClick = { systemType = "MONOFASICO_120_240" },
                                label = { Text("Monofásico") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = systemType == "TRIFASICO",
                                onClick = { systemType = "TRIFASICO" },
                                label = { Text("Trifásico") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.updateMetadata(name, client, address, systemType, brand)
                        showMetadataDialog = false
                    }) { Text("Guardar") }
                },
                dismissButton = {
                    TextButton(onClick = { showMetadataDialog = false }) { Text("Cancelar") }
                }
            )
        }

        if (showPdfCustomizer && schedule != null) {
            val s = schedule!!
            val initialStyle = remember(s.pdfStyleJson, settings.defaultPdfStyle, settings.creatorProfile) {
                com.example.ui.pdf.PdfStyle
                    .fromJson(s.pdfStyleJson, settings.defaultPdfStyle)
                    .withCreatorFallback(settings.creatorProfile)
            }
            com.example.ui.pdf.PdfCustomizationDialog(
                initialStyle = initialStyle,
                documentTitle = s.name,
                documentSubtitle = "Cuadro de carga · ${circuits.size} circuitos · ${s.cabinetSize} espacios",
                documentTypeLabel = "CUADRO DE CARGA",
                confirmLabel = "Generar y compartir PDF",
                onDismiss = { showPdfCustomizer = false },
                onConfirm = { style, saveAsDefault ->
                    viewModel.savePdfStyle(style, saveAsDefault)
                    val file = com.example.ui.pdf.UnifiedPdfRenderer.generateLoadSchedulePdf(
                        context = context,
                        schedule = s,
                        circuits = circuits,
                        style = style
                    )
                    if (file != null) {
                        com.example.ui.cad.CadExporter.shareFile(context, file, "PDF")
                    } else {
                        Toast.makeText(context, "Error al generar PDF", Toast.LENGTH_SHORT).show()
                    }
                    showPdfCustomizer = false
                }
            )
        }
    }
}

// 1. Tab - Circuit Schedule Table
@Composable
fun CircuitScheduleTab(
    circuits: List<LoadCircuit>,
    viewModel: LoadScheduleViewModel,
    onEdit: (LoadCircuit) -> Unit,
    totalLoad: Float,
    reserveVA: Float,
    totalWithReserve: Float,
    demandFactor: Float,
    totalDemandVA: Float,
    totalDemandCurrent: Float,
    phaseAAmps: Float,
    phaseBAmps: Float,
    phaseAVA: Float,
    phaseBVA: Float,
    desbalancePercent: Float
) {
    if (circuits.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.ElectricBolt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                modifier = Modifier.size(72.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "No hay circuitos agregados",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Presiona el botón '+' para agregar el primer circuito de tu cuadro de carga.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp, top = 8.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Listado de Circuitos",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "${circuits.size} Circuitos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            }

            items(circuits) { circuit ->
                CircuitRowItem(
                    circuit = circuit,
                    onEdit = { onEdit(circuit) },
                    onDelete = { viewModel.deleteCircuit(circuit) },
                    onUp = { viewModel.moveCircuitUp(circuit) },
                    onDown = { viewModel.moveCircuitDown(circuit) }
                )
            }

            // Real-time calculations block
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Resultados y Cálculos",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        CalculationRow("Carga Instalada Total:", String.format("%.1f VA", totalLoad))
                        CalculationRow("Reserva:", String.format("%.1f VA", reserveVA))
                        CalculationRow("Carga Instalada + Reserva:", String.format("%.1f VA", totalWithReserve))
                        CalculationRow("Factor de Demanda (F.D.):", String.format("%.2f", demandFactor))
                        CalculationRow("Demanda Total Calculada:", String.format("%.1f VA", totalDemandVA), isHighlight = true)
                        CalculationRow("Corriente Total Estimada (240V):", String.format("%.1f A", totalDemandCurrent))

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        CalculationRow("Carga Fase A:", String.format("%.1f VA (%.1f A)", phaseAVA, phaseAAmps))
                        CalculationRow("Carga Fase B:", String.format("%.1f VA (%.1f A)", phaseBVA, phaseBAmps))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Porcentaje de Desbalance:",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            val isUnbalanced = desbalancePercent > 10f
                            Text(
                                String.format("%.1f %%", desbalancePercent),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (isUnbalanced) MaterialTheme.colorScheme.error else ElectroTheme.colors.success,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CalculationRow(label: String, value: String, isHighlight: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = if (isHighlight) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            fontWeight = if (isHighlight) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            value,
            style = if (isHighlight) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = if (isHighlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun CircuitRowItem(
    circuit: LoadCircuit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header: Circuit # and description
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "C-${circuit.circuitNumber}",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        circuit.description.ifEmpty { "Circuito General" },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Row {
                    IconButton(onClick = onUp, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Subir", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDown, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Bajar", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Tech specs row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    RowSpec("Potencia:", "${circuit.installedLoad} VA")
                    RowSpec("Polos/Hilos:", "${circuit.poles}P / ${circuit.numWires}F")
                    RowSpec("Voltaje:", "${circuit.voltage}V")
                }
                Column(modifier = Modifier.weight(1.2f)) {
                    RowSpec("Fase A:", "${circuit.ampsPhaseA} A")
                    RowSpec("Fase B:", "${circuit.ampsPhaseB} A")
                    RowSpec("Protección:", circuit.breakerSize)
                }
                Column(modifier = Modifier.weight(1f)) {
                    RowSpec("Conductor:", circuit.conductorSize)
                    RowSpec("Color:", circuit.conductorColor)
                    RowSpec("Marca:", circuit.breakerBrand)
                }
            }
        }
    }
}

@Composable
fun RowSpec(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

// 2. Tab - Graphical Panel Board
@Composable
fun PanelBoardVisualizationTab(
    circuits: List<LoadCircuit>,
    cabinetSize: Int
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Text(
                "Esquema Físico del Tablero Eléctrico",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }

        item {
            // Panel Board Frame
            val style = ElectroTheme.style
            Box(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(style.cardRadius))
                    .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(style.cardRadius))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Panel Header Plate
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(style.iconBoxRadius))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(style.iconBoxRadius))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "CENTRO DE DISTRIBUCIÓN - 120/240V",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Draw slots in 2 columns (Odd on left, Even on right)
                    val rowsCount = cabinetSize / 2
                    for (rowIdx in 0 until rowsCount) {
                        val leftSlotNumber = rowIdx * 2 + 1
                        val rightSlotNumber = rowIdx * 2 + 2

                        val leftCircuit = circuits.find { c ->
                            val slotStart = c.circuitNumber.toIntOrNull() ?: 0
                            leftSlotNumber == slotStart || (c.poles == 2 && leftSlotNumber == slotStart + 2)
                        }

                        val rightCircuit = circuits.find { c ->
                            val slotStart = c.circuitNumber.toIntOrNull() ?: 0
                            rightSlotNumber == slotStart || (c.poles == 2 && rightSlotNumber == slotStart + 2)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left Breaker Slot
                            BreakerSlotWidget(
                                slotNumber = leftSlotNumber,
                                circuit = leftCircuit,
                                isLeft = true,
                                modifier = Modifier.weight(1f)
                            )

                            // Main vertical busbar separator in the middle
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(MaterialTheme.colorScheme.outline)
                            )

                            // Right Breaker Slot
                            BreakerSlotWidget(
                                slotNumber = rightSlotNumber,
                                circuit = rightCircuit,
                                isLeft = false,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Bottom main rating
                    Text(
                        "CAPACIDAD MÁXIMA: $cabinetSize ESPACIOS",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun BreakerSlotWidget(
    slotNumber: Int,
    circuit: LoadCircuit?,
    isLeft: Boolean,
    modifier: Modifier = Modifier
) {
    val isPhaseA = (slotNumber == 1 || slotNumber == 2 || slotNumber == 5 || slotNumber == 6 || slotNumber == 9 || slotNumber == 10 || slotNumber == 13 || slotNumber == 14 || slotNumber == 17 || slotNumber == 18 || slotNumber == 21 || slotNumber == 22 || slotNumber == 25 || slotNumber == 26 || slotNumber == 29 || slotNumber == 30 || slotNumber == 33 || slotNumber == 34 || slotNumber == 37 || slotNumber == 38 || slotNumber == 41 || slotNumber == 42)
    val planColors = ElectroTheme.colors.plan
    val phaseColor = if (isPhaseA) planColors.panel else planColors.conduit
    val slotRadius = ElectroTheme.style.iconBoxRadius

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(slotRadius))
            .background(
                if (circuit != null) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                width = if (circuit != null) 1.5.dp else 1.dp,
                color = if (circuit != null) phaseColor else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(slotRadius)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = if (isLeft) Arrangement.Start else Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLeft) {
                Text(
                    slotNumber.toString(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Column(horizontalAlignment = Alignment.Start) {
                    if (circuit != null) {
                        Text(
                            "C-${circuit.circuitNumber}",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            circuit.description.ifEmpty { "Activo" },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            "VACÍO",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                    if (circuit != null) {
                        Text(
                            "C-${circuit.circuitNumber}",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            circuit.description.ifEmpty { "Activo" },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End
                        )
                    } else {
                        Text(
                            "VACÍO",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    slotNumber.toString(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}

// 3. Tab - Analysis and Recommendations & Compliance Check
@Composable
fun AnalysisAndRecommendationsTab(
    circuits: List<LoadCircuit>,
    schedule: LoadSchedule?,
    totalDemandVA: Float,
    totalDemandCurrent: Float,
    desbalancePercent: Float,
    recommendations: PanelRecommendations
) {
    var showCompliance by remember { mutableStateOf(true) }

    // Collect all compliance warnings
    val warnings = remember(circuits, schedule, totalDemandVA, totalDemandCurrent, desbalancePercent, recommendations) {
        val list = mutableListOf<String>()

        // 1. Poles match spaces
        circuits.forEach { c ->
            if (c.poles != c.spacesOccupied) {
                list.add("Circuito C-${c.circuitNumber}: El número de polos (${c.poles}) no coincide con los espacios ocupados (${c.spacesOccupied}).")
            }
        }

        // 2. Breaker compatibility with conductor size (Ampacity checks)
        circuits.forEach { c ->
            val breakerRating = c.breakerSize.filter { it.isDigit() }.toIntOrNull() ?: 0
            val condSizeClean = c.conductorSize.uppercase()
            if (breakerRating > 0) {
                if (condSizeClean.contains("14") && breakerRating > 15) {
                    list.add("Peligro de Seguridad C-${c.circuitNumber}: Conductor calibre 14 AWG admite un interruptor máximo de 15A. Protección actual: ${c.breakerSize}.")
                }
                if (condSizeClean.contains("12") && breakerRating > 20) {
                    list.add("Peligro de Seguridad C-${c.circuitNumber}: Conductor calibre 12 AWG admite un interruptor máximo de 20A. Protección actual: ${c.breakerSize}.")
                }
                if (condSizeClean.contains("10") && breakerRating > 30) {
                    list.add("Peligro de Seguridad C-${c.circuitNumber}: Conductor calibre 10 AWG admite un interruptor máximo de 30A. Protección actual: ${c.breakerSize}.")
                }
            }
        }

        // 3. Phase balance
        if (desbalancePercent > 10f) {
            list.add("Advertencia de Desbalance: El desequilibrio de cargas entre las fases es de ${String.format("%.1f%%", desbalancePercent)}, superando el límite del 10% de la norma NEC. Se recomienda re-distribuir las cargas conectando circuitos de alta potencia en la fase menos cargada.")
        }

        // 4. Panel space limit
        val totalOccupiedSpaces = circuits.sumOf { it.spacesOccupied }
        val maxAvailable = schedule?.cabinetSize ?: 12
        if (totalOccupiedSpaces > maxAvailable) {
            list.add("Sobrecarga de Espacios: Los circuitos ocupan un total de $totalOccupiedSpaces espacios, superando la capacidad del tablero de $maxAvailable espacios.")
        }

        // 5. Main breaker capacity
        val recMainRating = recommendations.mainBreaker.filter { it.isDigit() }.toIntOrNull() ?: 0
        if (recMainRating > 0 && totalDemandCurrent > recMainRating) {
            list.add("Sobrecarga de Demanda: La corriente total calculada de ${String.format("%.1f A", totalDemandCurrent)} supera la capacidad recomendada de protección principal del tablero (${recommendations.mainBreaker}).")
        }

        list
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Análisis de Cumplimiento Técnico (NEC)",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mostrar", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = 8.dp))
                    Switch(
                        checked = showCompliance,
                        onCheckedChange = { showCompliance = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }

        // Compliance Status Block
        item {
            AnimatedVisibility(visible = showCompliance) {
                val okColor = ElectroTheme.colors.success
                val statusAccent = if (warnings.isEmpty()) okColor else MaterialTheme.colorScheme.error
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(ElectroTheme.style.cardRadius),
                    border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.45f)),
                    colors = CardDefaults.cardColors(
                        containerColor = if (warnings.isEmpty()) okColor.copy(alpha = 0.10f) else MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (warnings.isEmpty()) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = statusAccent,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (warnings.isEmpty()) "Tablero Eléctrico Conforme (Norma NEC)" else "Se Detectaron Conflictos Técnicos",
                            fontWeight = FontWeight.Bold,
                            color = statusAccent,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (warnings.isEmpty()) {
                        Text(
                            "Todos los parámetros eléctricos se encuentran dentro de los límites y holguras establecidos por el Código Eléctrico Nacional. El sistema está perfectamente balanceado.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            warnings.forEach { warning ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("•", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                    Text(
                                        warning,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    item {
            Text(
                "Especificaciones de Acometida Recomendadas",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Recommendations List
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    RecommendationItem("Tipo de Servicio:", recommendations.serviceType)
                    RecommendationItem("Interruptor Principal (Main):", recommendations.mainBreaker)
                    RecommendationItem("Tamaño Mínimo del Tablero:", recommendations.cabinetSize)
                    RecommendationItem("Capacidad de Barras:", recommendations.busbars)
                    RecommendationItem("Calibre Recomendado Acometida:", recommendations.feederConductorSize)
                    RecommendationItem("Tipo de Conductor Acometida:", recommendations.feederConductorType)
                    RecommendationItem("Tubería para Acometida:", "${recommendations.conduitType} / ${recommendations.feederConduitDiameter}")
                }
            }
        }
    }
}

@Composable
fun RecommendationItem(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1.2f)
        )
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.8f)
        )
    }
}

// 4. Dialog - Add/Edit Circuit Form
@Composable
fun AddEditCircuitDialog(
    circuit: LoadCircuit? = null,
    allCircuits: List<LoadCircuit> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        circuitNumber: String,
        spacesOccupied: Int,
        poles: Int,
        voltage: Int,
        numWires: Int,
        installedLoad: Float,
        ampsPhaseA: Float,
        ampsPhaseB: Float,
        breakerSize: String,
        conductorSize: String,
        conductorColor: String,
        description: String,
        breakerBrand: String,
        isManualAmps: Boolean
    ) -> Unit,
    defaultCircuitNumber: String
) {
    val startSpace = remember(circuit, allCircuits) {
        if (circuit == null) {
            allCircuits.sumOf { it.spacesOccupied } + 1
        } else {
            allCircuits.takeWhile { it.id != circuit.id }.sumOf { it.spacesOccupied } + 1
        }
    }

    var circuitNumber by remember { mutableStateOf(circuit?.circuitNumber ?: defaultCircuitNumber) }
    var description by remember { mutableStateOf(circuit?.description ?: "") }
    var installedLoadStr by remember { mutableStateOf(circuit?.installedLoad?.toInt()?.toString() ?: "1500") }
    var voltage by remember { mutableStateOf(circuit?.voltage ?: 120) } // 120 or 240
    var poles by remember { mutableStateOf(circuit?.poles ?: 1) }
    var spacesOccupied by remember { mutableStateOf(circuit?.spacesOccupied ?: 1) }
    var numWires by remember { mutableStateOf(circuit?.numWires ?: 1) }

    // Manual or Auto Amp state
    var isManualAmps by remember { mutableStateOf(circuit?.isManualAmps ?: false) }
    var ampsPhaseAStr by remember { mutableStateOf(circuit?.ampsPhaseA?.toString() ?: "12.5") }
    var ampsPhaseBStr by remember { mutableStateOf(circuit?.ampsPhaseB?.toString() ?: "0.0") }

    var breakerSize by remember { mutableStateOf(circuit?.breakerSize ?: "1x20A") }
    var conductorSize by remember { mutableStateOf(circuit?.conductorSize ?: "12 AWG") }
    var conductorColor by remember { mutableStateOf(circuit?.conductorColor ?: "Negro") }
    var breakerBrand by remember { mutableStateOf(circuit?.breakerBrand ?: "Square D") }

    // Automatic trigger based on load and voltage changes
    LaunchedEffect(installedLoadStr, voltage, spacesOccupied, startSpace, isManualAmps) {
        if (!isManualAmps) {
            val load = installedLoadStr.toFloatOrNull() ?: 0f
            if (voltage == 240) {
                val calculatedAmps = if (load > 0) load / 240f else 0f
                ampsPhaseAStr = String.format(java.util.Locale.US, "%.2f", calculatedAmps)
                ampsPhaseBStr = String.format(java.util.Locale.US, "%.2f", calculatedAmps)
            } else {
                val spaces = spacesOccupied.coerceAtLeast(1)
                val currentPerSpace = if (spaces > 0) load / (120f * spaces) else 0f

                var newAmpsA = 0f
                var newAmpsB = 0f

                for (i in 0 until spaces) {
                    val spaceNum = startSpace + i
                    val phase = if (((spaceNum - 1) % 4) == 0 || ((spaceNum - 1) % 4) == 1) "A" else "B"
                    if (phase == "A") {
                        newAmpsA += currentPerSpace
                    } else {
                        newAmpsB += currentPerSpace
                    }
                }

                ampsPhaseAStr = String.format(java.util.Locale.US, "%.2f", newAmpsA)
                ampsPhaseBStr = String.format(java.util.Locale.US, "%.2f", newAmpsB)
            }
        }
    }

    // Automatic space and poles trigger based on voltage
    LaunchedEffect(voltage) {
        if (voltage == 240) {
            poles = 2
            spacesOccupied = 2
            numWires = 2
            breakerSize = "2x30A"
            conductorSize = "10 AWG"
        } else {
            poles = 1
            spacesOccupied = 1
            numWires = 1
            breakerSize = "1x20A"
            conductorSize = "12 AWG"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (circuit == null) "Agregar Circuito" else "Editar Circuito C-${circuit.circuitNumber}",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = circuitNumber,
                            onValueChange = { circuitNumber = it },
                            label = { Text("No. Circuito *") },
                            modifier = Modifier.weight(1f).testTag("input_circuit_number"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Descripción *") },
                            modifier = Modifier.weight(2f).testTag("input_circuit_desc"),
                            singleLine = true
                        )
                    }
                }

                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("Voltaje:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = voltage == 120, onClick = { voltage = 120 })
                                Text("120 V", fontSize = 14.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = voltage == 240, onClick = { voltage = 240 })
                                Text("240 V", fontSize = 14.sp)
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = installedLoadStr,
                        onValueChange = { installedLoadStr = it },
                        label = { Text("Carga (VA) *") },
                        modifier = Modifier.fillMaxWidth().testTag("input_circuit_va"),
                        singleLine = true
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = poles.toString(),
                            onValueChange = { poles = it.toIntOrNull() ?: 1 },
                            label = { Text("Polos") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = spacesOccupied.toString(),
                            onValueChange = { spacesOccupied = it.toIntOrNull() ?: 1 },
                            label = { Text("Espacios") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = numWires.toString(),
                            onValueChange = { numWires = it.toIntOrNull() ?: 1 },
                            label = { Text("Fases (Hilos)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(checked = isManualAmps, onCheckedChange = { isManualAmps = it })
                        Text("Especificar Amperios de Fase manualmente", fontSize = 12.sp)
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ampsPhaseAStr,
                            onValueChange = { ampsPhaseAStr = it },
                            label = { Text("Amperios Fase A") },
                            modifier = Modifier.weight(1f),
                            enabled = isManualAmps,
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = ampsPhaseBStr,
                            onValueChange = { ampsPhaseBStr = it },
                            label = { Text("Amperios Fase B") },
                            modifier = Modifier.weight(1f),
                            enabled = isManualAmps,
                            singleLine = true
                        )
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Breaker Select
                        var expandedBreaker by remember { mutableStateOf(false) }
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = breakerSize,
                                onValueChange = { breakerSize = it },
                                label = { Text("Breaker") },
                                modifier = Modifier.fillMaxWidth(),
                                readOnly = true,
                                trailingIcon = {
                                    IconButton(onClick = { expandedBreaker = true }) {
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                    }
                                }
                            )
                            DropdownMenu(
                                expanded = expandedBreaker,
                                onDismissRequest = { expandedBreaker = false }
                            ) {
                                listOf("1x15A", "1x20A", "1x30A", "2x20A", "2x30A", "2x40A", "2x50A", "2x60A").forEach { b ->
                                    DropdownMenuItem(
                                        text = { Text(b) },
                                        onClick = {
                                            breakerSize = b
                                            expandedBreaker = false
                                        }
                                    )
                                }
                            }
                        }

                        // Conductor Size Select
                        var expandedCond by remember { mutableStateOf(false) }
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = conductorSize,
                                onValueChange = { conductorSize = it },
                                label = { Text("Conductor") },
                                modifier = Modifier.fillMaxWidth(),
                                readOnly = true,
                                trailingIcon = {
                                    IconButton(onClick = { expandedCond = true }) {
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                    }
                                }
                            )
                            DropdownMenu(
                                expanded = expandedCond,
                                onDismissRequest = { expandedCond = false }
                            ) {
                                listOf("14 AWG", "12 AWG", "10 AWG", "8 AWG", "6 AWG", "4 AWG").forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text(c) },
                                        onClick = {
                                            conductorSize = c
                                            expandedCond = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = conductorColor,
                            onValueChange = { conductorColor = it },
                            label = { Text("Color Conductor") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )

                        // Brand Select (Square D, Siemens, Eaton, Schneider, CHINT, etc.)
                        var expandedBrand by remember { mutableStateOf(false) }
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = breakerBrand,
                                onValueChange = { breakerBrand = it },
                                label = { Text("Marca") },
                                modifier = Modifier.fillMaxWidth(),
                                readOnly = true,
                                trailingIcon = {
                                    IconButton(onClick = { expandedBrand = true }) {
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                    }
                                }
                            )
                            DropdownMenu(
                                expanded = expandedBrand,
                                onDismissRequest = { expandedBrand = false }
                            ) {
                                listOf("Square D", "Siemens", "Eaton", "Schneider", "CHINT", "General Electric").forEach { b ->
                                    DropdownMenuItem(
                                        text = { Text(b) },
                                        onClick = {
                                            breakerBrand = b
                                            expandedBrand = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val load = installedLoadStr.toFloatOrNull() ?: 0f
                    val ampA = ampsPhaseAStr.replace(",", ".").toFloatOrNull() ?: 0f
                    val ampB = ampsPhaseBStr.replace(",", ".").toFloatOrNull() ?: 0f
                    onSave(
                        circuitNumber, spacesOccupied, poles, voltage, numWires, load, ampA, ampB,
                        breakerSize, conductorSize, conductorColor, description, breakerBrand, isManualAmps
                    )
                },
                enabled = circuitNumber.isNotBlank() && description.isNotBlank() && installedLoadStr.isNotBlank(),
                modifier = Modifier.testTag("save_circuit_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
