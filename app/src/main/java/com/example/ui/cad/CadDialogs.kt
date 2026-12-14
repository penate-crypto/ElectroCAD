package com.example.ui.cad

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.CadElement
import com.example.data.Project
import com.example.data.SwitchNotationMode
import com.example.data.ThemeMode
import com.example.ui.theme.LocalBlueprintColors
import com.example.ui.theme.TechnicalTagStyle
import java.util.Locale

@Composable
fun LayerManagerDialog(
    layers: Map<String, LayerState>,
    activeLayer: String,
    onSelectActiveLayer: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onCreateLayer: (String) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newLayerName by remember { mutableStateOf("") }
    val bpColors = LocalBlueprintColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gestor de capas", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newLayerName,
                        onValueChange = { newLayerName = it },
                        placeholder = { Text("Nueva capa...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (newLayerName.isNotBlank()) {
                                onCreateLayer(newLayerName.trim())
                                newLayerName = ""
                            }
                        }
                    ) {
                        Icon(Icons.Default.AddCircle, contentDescription = "Agregar capa", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                layers.values.forEach { layer ->
                    val isActive = layer.name == activeLayer
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (isActive) MaterialTheme.colorScheme.primary else bpColors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectActiveLayer(layer.name) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = layer.name,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onToggleVisibility(layer.name) }) {
                                Icon(
                                    if (layer.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Visibilidad",
                                    tint = if (layer.isVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onToggleLock(layer.name) }) {
                                Icon(
                                    if (layer.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = "Bloqueo",
                                    tint = if (layer.isLocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (layers.size > 1) {
                                IconButton(onClick = { onDeleteLayer(layer.name) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar capa", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
fun CadSettingsDialog(
    settings: AppSettings,
    onThemeChange: (ThemeMode) -> Unit,
    onNotationChange: (SwitchNotationMode) -> Unit,
    onSwitchCircleChange: (Boolean) -> Unit,
    onSymbolScaleChange: (Float) -> Unit,
    onConduitThicknessChange: (Float) -> Unit,
    onLineThicknessChange: (Float) -> Unit,
    onGridSizeChange: (Float) -> Unit,
    onShowMinimapChange: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val bpColors = LocalBlueprintColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configuración del editor", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Theme
                Text("Tema", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = bpColors.border)

                // Switch Notation
                Text("Norma de interruptores", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                SwitchNotationMode.entries.forEach { mode ->
                    val sel = settings.switchNotationMode == mode
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (sel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else bpColors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNotationChange(mode) }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = sel, onClick = { onNotationChange(mode) })
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(mode.title, style = MaterialTheme.typography.labelLarge)
                                Text(mode.subtitle, style = TechnicalTagStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Switch circle toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Interruptores con círculo", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settings.switchWithCircle, onCheckedChange = onSwitchCircleChange)
                }

                // Minimap toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mostrar minimapa en lienzo", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settings.showMinimap, onCheckedChange = onShowMinimapChange)
                }

                HorizontalDivider(color = bpColors.border)

                // Sliders
                SettingSliderRow(
                    label = "Escala de símbolos",
                    valueText = String.format(Locale.US, "%.2fx", settings.symbolScale),
                    value = settings.symbolScale,
                    range = 0.6f..1.8f,
                    onValueChange = onSymbolScaleChange
                )
                SettingSliderRow(
                    label = "Grosor de tubería",
                    valueText = String.format(Locale.US, "%.1f", settings.conduitThickness),
                    value = settings.conduitThickness,
                    range = 0.8f..3.5f,
                    onValueChange = onConduitThicknessChange
                )
                SettingSliderRow(
                    label = "Grosor de muros/líneas",
                    valueText = String.format(Locale.US, "%.1f", settings.lineThickness),
                    value = settings.lineThickness,
                    range = 0.8f..3.5f,
                    onValueChange = onLineThicknessChange
                )
                SettingSliderRow(
                    label = "Paso de cuadrícula",
                    valueText = "${settings.gridSize.toInt()} px",
                    value = settings.gridSize,
                    range = 20f..80f,
                    onValueChange = onGridSizeChange
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onReset) { Text("Restablecer") }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                Text("Guardar")
            }
        }
    )
}

@Composable
private fun SettingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(valueText, style = TechnicalTagStyle, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
fun ExportPlanDialog(
    project: Project?,
    elements: List<CadElement>,
    layerSettings: Map<String, LayerState>,
    isDarkMode: Boolean,
    settings: AppSettings,
    onSavePdfStyle: (com.example.ui.pdf.PdfStyle, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFormat by remember { mutableStateOf("PDF") }
    var useDarkBackground by remember { mutableStateOf(false) }
    var showPdfCustomizer by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val bpColors = LocalBlueprintColors.current

    if (showPdfCustomizer && project != null) {
        val initialStyle = remember(project.pdfStyleJson, settings.defaultPdfStyle, settings.creatorProfile) {
            com.example.ui.pdf.PdfStyle
                .fromJson(project.pdfStyleJson, settings.defaultPdfStyle)
                .withCreatorFallback(settings.creatorProfile)
        }
        com.example.ui.pdf.PdfCustomizationDialog(
            initialStyle = initialStyle,
            documentTitle = project.name,
            documentSubtitle = "Plano eléctrico · Escala ${project.scale}",
            documentTypeLabel = "PLANO ELÉCTRICO",
            confirmLabel = "Generar y compartir PDF",
            onDismiss = {
                showPdfCustomizer = false
                onDismiss()
            },
            onConfirm = { chosenStyle, saveAsDefault ->
                onSavePdfStyle(chosenStyle, saveAsDefault)
                CadExporter.exportPlan(
                    context = context,
                    project = project,
                    elements = elements,
                    layerSettings = layerSettings,
                    isDarkMode = useDarkBackground,
                    format = "PDF",
                    settings = settings,
                    pdfStyle = chosenStyle
                )
                showPdfCustomizer = false
                onDismiss()
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exportar plano eléctrico", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Incluye carátula profesional, cuadro de simbología automático con los símbolos usados y notación activa (${settings.switchNotationMode.title}).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("PDF", "PNG", "SVG").forEach { fmt ->
                        val selected = selectedFormat == fmt
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (selectedFormat != "PDF") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, bpColors.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Fondo Blueprint oscuro", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "Desactivado = fondo blanco ideal para impresión",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = useDarkBackground, onCheckedChange = { useDarkBackground = it })
                        }
                    }
                } else {
                    Text(
                        "En el siguiente paso podrás elegir plantilla, paleta, márgenes, tamaño de papel y datos de autor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (project != null) {
                        if (selectedFormat == "PDF") {
                            showPdfCustomizer = true
                        } else {
                            CadExporter.exportPlan(
                                context = context,
                                project = project,
                                elements = elements,
                                layerSettings = layerSettings,
                                isDarkMode = useDarkBackground,
                                format = selectedFormat,
                                settings = settings
                            )
                            onDismiss()
                        }
                    } else {
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("dialog_confirm_export")
            ) {
                Text(if (selectedFormat == "PDF") "Personalizar PDF" else "Exportar y compartir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
