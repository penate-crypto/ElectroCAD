package com.example.ui.projects

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.pdf.PdfCustomizationDialog
import com.example.ui.pdf.PdfStyle
import com.example.ui.theme.LocalBlueprintColors
import com.example.ui.theme.TechnicalTagStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElectricalProjectWizardScreen(
    viewModel: ElectricalProjectsViewModel,
    onBack: () -> Unit,
    onOpenPlanEditor: (Long) -> Unit,
    onOpenLoadSchedule: (Long) -> Unit,
    onOpenBudget: (Long) -> Unit
) {
    val context = LocalContext.current
    val summary by viewModel.selectedSummary.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bpColors = LocalBlueprintColors.current

    var showDeliveryPdfDialog by remember { mutableStateOf(false) }

    val project = summary?.project

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            project?.name ?: "Proyecto eléctrico",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            project?.client?.takeIf { it.isNotBlank() }?.let { "Cliente: $it" } ?: "Asistente en 3 pasos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("wizard_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                actions = {
                    if (project != null) {
                        IconButton(onClick = { viewModel.exportProjectArchive(context, project.id) }) {
                            Icon(Icons.Default.Share, contentDescription = "Compartir archivo .electrocad")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        if (summary == null || project == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val s = summary!!

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Overall Progress Banner
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, bpColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Progreso del proyecto", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${s.completedStepsCount} de 3 pasos",
                            style = TechnicalTagStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { s.completedStepsCount / 3f },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        "Completa el flujo en orden: primero dibuja el plano eléctrico, luego importa al cuadro de carga y genera el presupuesto.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // STEP 1: Plano Eléctrico
            WizardStepCard(
                stepNumber = 1,
                title = "Plano eléctrico",
                subtitle = if (s.planElementsCount > 0) {
                    "${s.planElementsCount} elementos · ${s.planSymbolsCount} símbolos en el lienzo"
                } else {
                    "Dibuja arquitectura, tuberías y simbología unifilar"
                },
                statusLabel = if (s.step1Completed) "Completo" else "Pendiente",
                statusColor = if (s.step1Completed) bpColors.outlet else bpColors.lighting,
                icon = Icons.Default.Architecture,
                enabled = true,
                primaryActionLabel = if (s.step1Completed) "Editar plano" else "Abrir editor CAD",
                onPrimaryAction = { viewModel.openOrEnsurePlan(project, onOpenPlanEditor) }
            )

            // STEP 2: Cuadro de Carga
            WizardStepCard(
                stepNumber = 2,
                title = "Cuadro de carga",
                subtitle = when {
                    !s.step2Enabled -> "Requiere al menos 1 elemento en el plano eléctrico"
                    s.circuitsCount > 0 -> "${s.circuitsCount} circuitos · ${String.format(Locale.US, "%.0f VA", s.totalInstalledVA)} instalados"
                    else -> "Importa automáticamente los símbolos del plano o agrega circuitos manualmente"
                },
                statusLabel = when {
                    s.step2Completed -> "Completo"
                    s.step2Enabled -> "En progreso"
                    else -> "Bloqueado"
                },
                statusColor = when {
                    s.step2Completed -> bpColors.outlet
                    s.step2Enabled -> bpColors.lighting
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                icon = Icons.Default.TableChart,
                enabled = s.step2Enabled,
                primaryActionLabel = "Abrir cuadro de carga",
                onPrimaryAction = { viewModel.openOrEnsureSchedule(project, onOpenLoadSchedule) },
                secondaryActionLabel = "Importar del plano",
                onSecondaryAction = {
                    viewModel.importPlanIntoSchedule(project) { synced ->
                        Toast.makeText(
                            context,
                            if (synced > 0) "Importados $synced circuito(s) desde el plano"
                            else "Agrega símbolos eléctricos en el plano primero",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )

            // STEP 3: Presupuesto
            WizardStepCard(
                stepNumber = 3,
                title = "Presupuesto",
                subtitle = when {
                    !s.step3Enabled -> "Requiere al menos 1 circuito en el cuadro de carga"
                    s.budgetItemsCount > 0 -> "${s.budgetItemsCount} partidas · Total ${String.format(Locale.US, "$%.2f", s.budgetGrandTotal)}"
                    else -> "Importa cantidades de materiales y mano de obra del plano y cuadro de carga"
                },
                statusLabel = when {
                    s.step3Completed -> "Completo"
                    s.step3Enabled -> "En progreso"
                    else -> "Bloqueado"
                },
                statusColor = when {
                    s.step3Completed -> bpColors.outlet
                    s.step3Enabled -> bpColors.lighting
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                icon = Icons.Default.RequestQuote,
                enabled = s.step3Enabled,
                primaryActionLabel = "Abrir presupuesto",
                onPrimaryAction = { viewModel.openOrEnsureBudget(project, onOpenBudget) },
                secondaryActionLabel = "Importar del plano y cuadro",
                onSecondaryAction = {
                    viewModel.importPlanAndScheduleIntoBudget(project) { mats, labs ->
                        Toast.makeText(
                            context,
                            "Importados $mats materiales y $labs ítems de mano de obra",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )

            // DELIVERABLE CARD
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Entrega integral del proyecto", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Un solo PDF profesional: portada, índice, plano, cuadro de simbología, cuadro de carga y presupuesto.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = { showDeliveryPdfDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("deliver_project_pdf_btn")
                    ) {
                        Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Entregar proyecto (PDF unificado)", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { viewModel.exportProjectArchive(context, project.id) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Compartir archivo editable (.electrocad)")
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDeliveryPdfDialog && project != null) {
        val initialStyle = remember(project.pdfStyleJson, settings.defaultPdfStyle, settings.creatorProfile) {
            PdfStyle
                .fromJson(project.pdfStyleJson, settings.defaultPdfStyle)
                .withCreatorFallback(settings.creatorProfile)
        }
        PdfCustomizationDialog(
            initialStyle = initialStyle,
            documentTitle = project.name,
            documentSubtitle = "Entrega integral · Plano + Cuadro de Carga + Presupuesto",
            documentTypeLabel = "PROYECTO ELÉCTRICO",
            confirmLabel = "Generar entrega PDF",
            onDismiss = { showDeliveryPdfDialog = false },
            onConfirm = { chosenStyle, saveAsDefault ->
                viewModel.deliverUnifiedProjectPdf(context, project, chosenStyle, saveAsDefault)
                showDeliveryPdfDialog = false
            }
        )
    }
}

@Composable
private fun WizardStepCard(
    stepNumber: Int,
    title: String,
    subtitle: String,
    statusLabel: String,
    statusColor: Color,
    icon: ImageVector,
    enabled: Boolean,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val bpColors = LocalBlueprintColors.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        border = BorderStroke(1.dp, if (enabled) bpColors.border else bpColors.border.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().testTag("wizard_step_$stepNumber")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = statusColor, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text("Paso $stepNumber · $title", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        statusLabel,
                        style = TechnicalTagStyle,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        enabled = enabled,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("wizard_step_${stepNumber}_import_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(secondaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Button(
                    onClick = onPrimaryAction,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("wizard_step_${stepNumber}_open_btn")
                ) {
                    Text(primaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
