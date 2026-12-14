package com.example.ui.cad

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.CadElement
import com.example.data.LoadCircuit
import com.example.ui.theme.LocalBlueprintColors
import com.example.ui.theme.TechnicalTagStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadPropertiesSheet(
    element: CadElement,
    circuits: List<LoadCircuit>,
    settings: AppSettings,
    hasClipboard: Boolean,
    suggestedNextLetter: String,
    onUpdate: (CadElement) -> Unit,
    onStartMove: () -> Unit,
    onRotate: (Float) -> Unit,
    onScale: (Float) -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onDuplicate: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onToggleLock: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val bpColors = LocalBlueprintColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(element.id) { mutableStateOf(element.name) }
    var controlLetters by remember(element.id) { mutableStateOf(element.controlLetters) }
    var wattsText by remember(element.id) {
        mutableStateOf(if (element.powerWatts > 0f) element.powerWatts.toInt().toString() else "")
    }
    var heightText by remember(element.id) { mutableStateOf(element.mountingHeight) }
    var circuitNumber by remember(element.id) { mutableStateOf(element.circuitNumber) }
    var notes by remember(element.id) { mutableStateOf(element.notes) }

    val isSymbol = element.type == "SYMBOL"
    val isConduit = element.type == "CONDUIT"
    val spec = if (isSymbol) ElectricalSymbols.getSpec(element.symbolType, element.switchPositions) else null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = spec?.name ?: when (element.type) {
                            "CONDUIT" -> "Canalización / Tubería"
                            "WALL" -> "Muro arquitectónico"
                            "DOOR" -> "Puerta"
                            "WINDOW" -> "Ventana"
                            "DIMENSION" -> "Cota de medida"
                            "ROOM_LABEL" -> "Etiqueta de ambiente"
                            "TEXT" -> "Texto técnico"
                            else -> element.type
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Capa: ${element.layer} · Pos (${element.x1.toInt()}, ${element.y1.toInt()}) · Rot ${element.rotation.toInt()}°",
                        style = TechnicalTagStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar propiedades")
                }
            }

            // Quick Actions Strip (Move, Rotate, Scale, Flip, Duplicate, Copy, Paste, Lock, Delete)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionChip(Icons.Default.OpenWith, "Mover", enabled = !element.isLocked) {
                    onDismiss()
                    onStartMove()
                }
                QuickActionChip(Icons.AutoMirrored.Filled.RotateRight, "+45°", enabled = !element.isLocked) {
                    onRotate(45f)
                }
                QuickActionChip(Icons.Default.ZoomIn, "+Esc", enabled = !element.isLocked) {
                    onScale(1.15f)
                }
                QuickActionChip(Icons.Default.ZoomOut, "-Esc", enabled = !element.isLocked) {
                    onScale(0.87f)
                }
                QuickActionChip(Icons.Default.Flip, "Voltear H", enabled = !element.isLocked) {
                    onFlipH()
                }
                QuickActionChip(Icons.Default.SwapVert, "Voltear V", enabled = !element.isLocked) {
                    onFlipV()
                }
                QuickActionChip(Icons.Default.ContentCopy, "Duplicar") { onDuplicate() }
                QuickActionChip(Icons.Default.CopyAll, "Copiar") { onCopy() }
                if (hasClipboard) {
                    QuickActionChip(Icons.Default.ContentPaste, "Pegar") { onPaste() }
                }
                QuickActionChip(
                    if (element.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    if (element.isLocked) "Bloq." else "Libre"
                ) { onToggleLock() }
            }

            HorizontalDivider(color = bpColors.border)

            // --- SWITCH TYPE & CONTROL LETTERS ---
            if (isSymbol && spec != null) {
                if (ElectricalSymbols.isSwitchType(spec.type)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Tipo de interruptor (${settings.switchNotationMode.title})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val switchTypes = ElectricalSymbols.allSymbols.filter { it.category == SymbolCategory.SWITCHES }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            switchTypes.forEach { sw ->
                                val active = ElectricalSymbols.normalizeSymbolType(element.symbolType, element.switchPositions) == sw.type
                                val code = ElectricalSymbols.getSwitchCode(sw.type, settings.switchNotationMode)
                                FilterChip(
                                    selected = active,
                                    onClick = { onUpdate(element.copy(symbolType = sw.type)) },
                                    label = { Text(code, style = TechnicalTagStyle) }
                                )
                            }
                        }
                    }
                }

                if (spec.supportsControlLetter) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Controla (letras minúsculas)", style = MaterialTheme.typography.titleSmall)
                            AssistChip(
                                onClick = {
                                    val next = if (controlLetters.isBlank()) suggestedNextLetter else "$controlLetters,$suggestedNextLetter"
                                    controlLetters = next
                                    onUpdate(element.copy(controlLetters = next))
                                },
                                label = { Text("Sugerir '$suggestedNextLetter'", style = TechnicalTagStyle) },
                                leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                        OutlinedTextField(
                            value = controlLetters,
                            onValueChange = { raw ->
                                val cleaned = raw.lowercase(Locale.ROOT)
                                controlLetters = cleaned
                                onUpdate(element.copy(controlLetters = cleaned))
                            },
                            placeholder = { Text("Ej. a  o  a,b") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prop_control_letters_input")
                        )
                    }
                }

                // Power Watts & Mounting Height
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = wattsText,
                        onValueChange = { raw ->
                            wattsText = raw
                            val parsed = raw.toFloatOrNull() ?: 0f
                            onUpdate(element.copy(powerWatts = parsed))
                        },
                        label = { Text("Potencia (W/VA)") },
                        placeholder = { Text("${spec.defaultWatts.toInt()}") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { raw ->
                            heightText = raw
                            onUpdate(element.copy(mountingHeight = raw))
                        },
                        label = { Text("Altura h (m)") },
                        placeholder = { Text(spec.defaultMountingHeight.ifEmpty { "0.30" }) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Circuit Assignment (integrates with Load Schedule)
                CircuitAssignmentRow(
                    currentCircuit = circuitNumber,
                    circuits = circuits,
                    onCircuitChange = { cNum ->
                        circuitNumber = cNum
                        onUpdate(element.copy(circuitNumber = cNum))
                    }
                )
            }

            // --- CONDUIT PROPERTIES ---
            if (isConduit) {
                ConduitPropertiesSection(
                    element = element,
                    circuits = circuits,
                    onUpdate = onUpdate
                )
            }

            // Name / Label (panels, rooms, texts)
            if (element.type in listOf("ROOM_LABEL", "TEXT") || (isSymbol && spec?.type in listOf("MAIN_PANEL", "SUB_PANEL"))) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onUpdate(element.copy(name = it))
                    },
                    label = { Text(if (isSymbol) "Nombre de tablero" else "Texto / Etiqueta") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Color Quick Swatches
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Color personalizado", style = MaterialTheme.typography.titleSmall)
                val swatches = listOf(
                    "" to "Auto",
                    "#F59E0B" to "Ámbar",
                    "#34D399" to "Verde",
                    "#A78BFA" to "Violeta",
                    "#22D3EE" to "Cian",
                    "#F87171" to "Rojo",
                    "#E6EDF7" to "Blanco"
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    swatches.forEach { (hex, label) ->
                        val selected = element.color.equals(hex, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdate(element.copy(color = hex)) },
                            leadingIcon = if (hex.isNotEmpty()) {
                                {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color(android.graphics.Color.parseColor(hex)))
                                    )
                                }
                            } else null,
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Notes
            OutlinedTextField(
                value = notes,
                onValueChange = {
                    notes = it
                    onUpdate(element.copy(notes = it))
                },
                label = { Text("Notas de instalación") },
                maxLines = 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Delete Button
            Button(
                onClick = {
                    onDelete()
                    onDismiss()
                },
                enabled = !element.isLocked,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prop_delete_btn")
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (element.isLocked) "Elemento bloqueado" else "Eliminar elemento")
            }
        }
    }
}

@Composable
private fun CircuitAssignmentRow(
    currentCircuit: String,
    circuits: List<LoadCircuit>,
    onCircuitChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Circuito asignado (Cuadro de Cargas)", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = currentCircuit,
                onValueChange = onCircuitChange,
                placeholder = { Text("Ej. C-1") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            if (circuits.isNotEmpty()) {
                Box {
                    OutlinedButton(
                        onClick = { expanded = true },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Elegir")
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Sin circuito") },
                            onClick = {
                                onCircuitChange("")
                                expanded = false
                            }
                        )
                        circuits.forEach { c ->
                            DropdownMenuItem(
                                text = { Text("C-${c.circuitNumber} · ${c.description}") },
                                onClick = {
                                    onCircuitChange("C-${c.circuitNumber}")
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConduitPropertiesSection(
    element: CadElement,
    circuits: List<LoadCircuit>,
    onUpdate: (CadElement) -> Unit
) {
    val bpColors = LocalBlueprintColors.current
    val isFloor = element.conduitMount.equals("FLOOR", ignoreCase = true)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Mount type: Ceiling (solid) vs Floor (dashed)
        Text("Trazado de tubería", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !isFloor,
                onClick = { onUpdate(element.copy(conduitMount = "CEILING")) },
                label = { Text("Techo / Losa (───)") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = isFloor,
                onClick = { onUpdate(element.copy(conduitMount = "FLOOR")) },
                label = { Text("Piso (- - -)") },
                modifier = Modifier.weight(1f)
            )
        }

        // Home run toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Retorno al tablero (Home Run)", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Agrega flecha terminal con número de circuito",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = element.isHomeRun,
                onCheckedChange = { onUpdate(element.copy(isHomeRun = it)) }
            )
        }

        CircuitAssignmentRow(
            currentCircuit = element.circuitNumber,
            circuits = circuits,
            onCircuitChange = { onUpdate(element.copy(circuitNumber = it)) }
        )

        // Duct Type & Diameter
        val ductTypes = listOf("PVC", "EMT", "Poliducto", "Tecnoducto")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ductTypes.forEach { t ->
                FilterChip(
                    selected = element.tag.equals(t, ignoreCase = true),
                    onClick = { onUpdate(element.copy(tag = t)) },
                    label = { Text(t) }
                )
            }
        }

        val diameters = listOf("1/2\"", "3/4\"", "1\"", "1 1/4\"", "1 1/2\"", "2\"")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            diameters.forEach { d ->
                FilterChip(
                    selected = element.description == d,
                    onClick = { onUpdate(element.copy(description = d)) },
                    label = { Text(d, style = TechnicalTagStyle) }
                )
            }
        }

        // Conductors list & Quick Add buttons
        val cables = element.conduitCables.split(";").filter { it.isNotBlank() }
        val ticks = ElectricalSymbols.parseConductorTicks(element.conduitCables)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, bpColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Conductores (${ticks.size} marcas oblicuas en plano)",
                    style = MaterialTheme.typography.titleSmall
                )
                if (cables.isEmpty()) {
                    Text("Sin conductores definidos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    cables.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.replace("|", " · "),
                                style = TechnicalTagStyle,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val updated = cables.filterIndexed { i, _ -> i != idx }.joinToString(";")
                                    onUpdate(element.copy(conduitCables = updated))
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Quitar conductor", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Quick add Phase / Neutral / Ground / Return
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val quickOptions = listOf(
                        "+ Fase" to "THHN|12|Negro|Fase|Cobre",
                        "+ Neutro" to "THHN|12|Blanco|Neutro|Cobre",
                        "+ Tierra" to "THHN|12|Verde|Tierra|Cobre",
                        "+ Retorno" to "THHN|14|Rojo|Retorno|Cobre"
                    )
                    quickOptions.forEach { (label, specStr) ->
                        OutlinedButton(
                            onClick = {
                                val next = if (element.conduitCables.isBlank()) specStr else "${element.conduitCables};$specStr"
                                onUpdate(element.copy(conduitCables = next))
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(label, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val bpColors = LocalBlueprintColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, bpColors.border),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                modifier = Modifier.size(16.dp),
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
    }
}
