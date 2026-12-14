package com.example.ui.calculator

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ThemeMode
import com.example.domain.*
import com.example.ui.theme.ElectroCADTheme
import com.example.ui.theme.ElectroCard
import com.example.ui.theme.ElectroTheme
import com.example.ui.theme.ElectroTitle
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun CalculatorToolScreen(
    tool: CalculatorTool,
    viewModel: CalculatorViewModel,
    onBack: () -> Unit
) {
    var activeTool by remember(tool) { mutableStateOf(tool) }
    CalculatorToolContent(
        tool = activeTool,
        onSelectTool = { activeTool = it },
        onSaveHistory = { inputs, result, formula ->
            viewModel.saveRecord(activeTool.id, activeTool.title, inputs, result, formula)
        },
        onBack = onBack
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorToolContent(
    tool: CalculatorTool,
    onSelectTool: (CalculatorTool) -> Unit = {},
    onSaveHistory: (inputs: String, result: String, formula: String) -> Unit = { _, _, _ -> },
    onBack: () -> Unit,
    initialV: String = "",
    initialI: String = "",
    initialR: String = ""
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val style = ElectroTheme.style
    val electroColors = ElectroTheme.colors

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    // Generic input fields
    var f1 by remember(tool) { mutableStateOf(initialV) }
    var f2 by remember(tool) { mutableStateOf(initialI) }
    var f3 by remember(tool) { mutableStateOf(initialR) }
    var f4 by remember(tool) { mutableStateOf("") }
    var f5 by remember(tool) { mutableStateOf("") }

    // Units & switches
    var vUnit by remember(tool) { mutableStateOf(VoltageUnit.V) }
    var iUnit by remember(tool) { mutableStateOf(CurrentUnit.A) }
    var rUnit by remember(tool) { mutableStateOf(ResistanceUnit.OHM) }
    var pUnit by remember(tool) { mutableStateOf(PowerUnit.W) }
    var boolToggle by remember(tool) { mutableStateOf(false) }
    var modeChoice by remember(tool) {
        mutableStateOf(
            when (tool) {
                CalculatorTool.HP_WATTS -> "HP"
                CalculatorTool.POWER_FACTOR -> "PS"
                CalculatorTool.KW_KVA_AMPS -> "KW"
                CalculatorTool.VOLTAGE_DROP -> "12 AWG"
                else -> "A"
            }
        )
    }
    var resistorsList by remember(tool) { mutableStateOf(listOf("100", "220")) }
    var outcome by remember(tool) {
        mutableStateOf<FormulaOutcome?>(
            if (tool == CalculatorTool.OHM && (initialV.isNotEmpty() || initialI.isNotEmpty() || initialR.isNotEmpty())) {
                ElectricalFormulas.calculateOhm(
                    initialV.toDoubleOrNull(),
                    initialI.toDoubleOrNull(),
                    initialR.toDoubleOrNull()
                )
            } else {
                null
            }
        )
    }

    // Set sensible defaults for specific tools on first entry
    LaunchedEffect(tool) {
        when (tool) {
            CalculatorTool.OHM -> {
                if (initialV.isNotEmpty() || initialI.isNotEmpty() || initialR.isNotEmpty()) {
                    val v = initialV.toDoubleOrNull()?.let { it * vUnit.toBaseVolts }
                    val i = initialI.toDoubleOrNull()?.let { it * iUnit.toBaseAmps }
                    val r = initialR.toDoubleOrNull()?.let { it * rUnit.toBaseOhms }
                    outcome = ElectricalFormulas.calculateOhm(v, i, r)
                }
            }
            CalculatorTool.AC_SINGLE, CalculatorTool.AC_THREE -> {
                f1 = if (tool == CalculatorTool.AC_SINGLE) "120" else "208"
                f3 = "0.90"
            }
            CalculatorTool.HP_WATTS -> {
                f1 = "1"
                f2 = "0.85"
            }
            CalculatorTool.MOTOR_CURRENT -> {
                f1 = "2"
                f2 = "240"
                f3 = "0.85"
                f4 = "0.85"
            }
            CalculatorTool.PF_CORRECTION -> {
                f1 = "10"
                f2 = "0.75"
                f3 = "0.95"
                f4 = "240"
                f5 = "60"
            }
            CalculatorTool.KW_KVA_AMPS -> {
                f2 = "240"
                f3 = "0.90"
            }
            CalculatorTool.VOLTAGE_DROP -> {
                f1 = "25"
                f2 = "15"
                f3 = "120"
            }
            CalculatorTool.WIRE_GAUGE, CalculatorTool.BREAKER_SIZE -> {
                boolToggle = true
            }
            CalculatorTool.ENERGY_COST -> {
                f2 = "8"
                f3 = "0.18"
            }
            CalculatorTool.LIGHTING_LUMENS -> {
                f1 = "300"
                f2 = "20"
                f3 = "1800"
                f4 = "0.70"
                f5 = "0.80"
            }
            else -> Unit
        }
    }

    fun executeCalculation() {
        val result: FormulaOutcome = when (tool) {
            CalculatorTool.OHM -> ElectricalFormulas.calculateOhm(
                voltageV = f1.toDoubleOrNull()?.let { it * vUnit.toBaseVolts },
                currentA = f2.toDoubleOrNull()?.let { it * iUnit.toBaseAmps },
                resistanceOhm = f3.toDoubleOrNull()?.let { it * rUnit.toBaseOhms }
            )
            CalculatorTool.DC_POWER -> ElectricalFormulas.calculateDcPower(
                powerW = f1.toDoubleOrNull()?.let { it * pUnit.toBaseWatts },
                voltageV = f2.toDoubleOrNull()?.let { it * vUnit.toBaseVolts },
                currentA = f3.toDoubleOrNull()?.let { it * iUnit.toBaseAmps },
                resistanceOhm = f4.toDoubleOrNull()?.let { it * rUnit.toBaseOhms }
            )
            CalculatorTool.AC_SINGLE -> ElectricalFormulas.calculateAcSinglePhase(
                voltageV = (f1.toDoubleOrNull() ?: -1.0) * vUnit.toBaseVolts,
                currentA = (f2.toDoubleOrNull() ?: -1.0) * iUnit.toBaseAmps,
                powerFactor = f3.toDoubleOrNull() ?: -1.0
            )
            CalculatorTool.AC_THREE -> ElectricalFormulas.calculateAcThreePhase(
                lineVoltageV = (f1.toDoubleOrNull() ?: -1.0) * vUnit.toBaseVolts,
                currentA = (f2.toDoubleOrNull() ?: -1.0) * iUnit.toBaseAmps,
                powerFactor = f3.toDoubleOrNull() ?: -1.0
            )
            CalculatorTool.HP_WATTS -> ElectricalFormulas.calculateHpWatts(
                value = f1.toDoubleOrNull() ?: -1.0,
                inputMode = modeChoice,
                motorMode = boolToggle,
                efficiency = f2.toDoubleOrNull() ?: 0.85
            )
            CalculatorTool.MOTOR_CURRENT -> ElectricalFormulas.calculateMotorCurrent(
                hp = f1.toDoubleOrNull() ?: -1.0,
                voltageV = (f2.toDoubleOrNull() ?: -1.0) * vUnit.toBaseVolts,
                efficiency = f3.toDoubleOrNull() ?: -1.0,
                powerFactor = f4.toDoubleOrNull() ?: -1.0,
                threePhase = boolToggle
            )
            CalculatorTool.POWER_FACTOR -> ElectricalFormulas.calculatePowerFactor(
                mode = modeChoice,
                pWatts = (f1.toDoubleOrNull() ?: -1.0) * pUnit.toBaseWatts,
                sVa = if (modeChoice == "PS") f2.toDoubleOrNull()?.let { it * pUnit.toBaseWatts } else null,
                qVar = if (modeChoice == "PQ") f2.toDoubleOrNull()?.let { it * pUnit.toBaseWatts } else null,
                voltageV = if (modeChoice == "VIP") f2.toDoubleOrNull()?.let { it * vUnit.toBaseVolts } else null,
                currentA = if (modeChoice == "VIP") f3.toDoubleOrNull()?.let { it * iUnit.toBaseAmps } else null
            )
            CalculatorTool.PF_CORRECTION -> ElectricalFormulas.calculatePowerFactorCorrection(
                powerKw = f1.toDoubleOrNull() ?: -1.0,
                currentFp = f2.toDoubleOrNull() ?: -1.0,
                targetFp = f3.toDoubleOrNull() ?: -1.0,
                voltageV = f4.toDoubleOrNull() ?: -1.0,
                frequencyHz = f5.toDoubleOrNull() ?: 60.0
            )
            CalculatorTool.KW_KVA_AMPS -> ElectricalFormulas.calculateKwKvaAmps(
                inputMode = modeChoice,
                value = f1.toDoubleOrNull() ?: -1.0,
                voltageV = f2.toDoubleOrNull() ?: -1.0,
                powerFactor = f3.toDoubleOrNull() ?: -1.0,
                threePhase = boolToggle
            )
            CalculatorTool.VOLTAGE_DROP -> ElectricalFormulas.calculateVoltageDrop(
                lengthMeters = f1.toDoubleOrNull() ?: -1.0,
                currentA = (f2.toDoubleOrNull() ?: -1.0) * iUnit.toBaseAmps,
                voltageV = (f3.toDoubleOrNull() ?: -1.0) * vUnit.toBaseVolts,
                awg = modeChoice,
                threePhase = boolToggle
            )
            CalculatorTool.WIRE_GAUGE -> ElectricalFormulas.calculateWireGauge(
                loadCurrentA = (f1.toDoubleOrNull() ?: -1.0) * iUnit.toBaseAmps,
                continuousLoad = boolToggle
            )
            CalculatorTool.BREAKER_SIZE -> ElectricalFormulas.calculateBreakerSize(
                loadCurrentA = (f1.toDoubleOrNull() ?: -1.0) * iUnit.toBaseAmps,
                continuousLoad = boolToggle
            )
            CalculatorTool.ENERGY_COST -> ElectricalFormulas.calculateEnergyCost(
                powerWatts = (f1.toDoubleOrNull() ?: -1.0) * pUnit.toBaseWatts,
                hoursPerDay = f2.toDoubleOrNull() ?: -1.0,
                ratePerKwh = f3.toDoubleOrNull() ?: -1.0
            )
            CalculatorTool.RESISTORS -> ElectricalFormulas.calculateResistors(
                valuesOhms = resistorsList.mapNotNull { it.toDoubleOrNull()?.times(rUnit.toBaseOhms) },
                inParallel = boolToggle
            )
            CalculatorTool.LIGHTING_LUMENS -> ElectricalFormulas.calculateLightingLumens(
                targetLux = f1.toDoubleOrNull() ?: -1.0,
                areaM2 = f2.toDoubleOrNull() ?: -1.0,
                lumensPerFixture = f3.toDoubleOrNull() ?: -1.0,
                utilizationFactor = f4.toDoubleOrNull() ?: 0.70,
                maintenanceFactor = f5.toDoubleOrNull() ?: 0.80
            )
        }
        outcome = result
        if (result is FormulaOutcome.Success) {
            val inputsDesc = listOf(f1, f2, f3, f4, f5).filter { it.isNotBlank() }.joinToString(", ")
            onSaveHistory(inputsDesc.ifBlank { modeChoice }, result.copyText, result.formula)
        }
    }

    val otherTools = remember(tool, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        CalculatorTool.entries
            .filter { it != tool }
            .filter {
                q.isEmpty() ||
                    it.title.lowercase(Locale.ROOT).contains(q) ||
                    it.formulaBadge.lowercase(Locale.ROOT).contains(q)
            }
            .take(6)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    ElectroTitle(
                        text = "Calculadora",
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("calc_tool_back_btn")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Regresar",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showSearch = !showSearch; if (!showSearch) searchQuery = "" },
                        modifier = Modifier.testTag("calc_tool_search_btn")
                    ) {
                        Icon(
                            if (showSearch) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Buscar fórmula",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Optional inline search bar
            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar fórmula...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(style.fieldRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("calc_tool_search_field")
                )
            }

            // Horizontal scrollable chip tabs of calculators
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val quickTabs = listOf(
                    CalculatorTool.OHM to "Ley de Ohm",
                    CalculatorTool.DC_POWER to "Potencia",
                    CalculatorTool.HP_WATTS to "HP ↔ W",
                    CalculatorTool.POWER_FACTOR to "F. potencia",
                    CalculatorTool.AC_SINGLE to "AC 1Φ",
                    CalculatorTool.AC_THREE to "AC 3Φ",
                    CalculatorTool.VOLTAGE_DROP to "Caída ΔV",
                    CalculatorTool.WIRE_GAUGE to "Calibre",
                    CalculatorTool.BREAKER_SIZE to "Breaker",
                    CalculatorTool.MOTOR_CURRENT to "Motores",
                    CalculatorTool.KW_KVA_AMPS to "kW ↔ kVA",
                    CalculatorTool.PF_CORRECTION to "Corrección FP",
                    CalculatorTool.ENERGY_COST to "Consumo",
                    CalculatorTool.RESISTORS to "Resistencias",
                    CalculatorTool.LIGHTING_LUMENS to "Lúmenes"
                )
                quickTabs.forEach { (tabTool, shortLabel) ->
                    val selected = tabTool == tool
                    Surface(
                        shape = RoundedCornerShape(style.chipRadius),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(style.chipRadius))
                            .clickable { onSelectTool(tabTool) }
                            .testTag("calc_chip_${tabTool.id}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            // Main Calculator Card
            ElectroCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                topAccentColor = electroColors.sections.calculator
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header row: tool title + mono badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ElectroTitle(
                                text = tool.title,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = tool.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(style.iconBoxRadius),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = tool.formulaBadge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Visual Triangle Diagram for Ohm's Law & DC Power
                    if (tool == CalculatorTool.OHM) {
                        FormulaTriangleDiagram(
                            topSymbol = "V",
                            bottomLeftSymbol = "I",
                            bottomRightSymbol = "R",
                            caption = "Ingresa 2 valores para calcular el tercero",
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (tool == CalculatorTool.DC_POWER) {
                        FormulaTriangleDiagram(
                            topSymbol = "P",
                            bottomLeftSymbol = "V",
                            bottomRightSymbol = "I",
                            caption = "Ingresa 2 valores cualesquiera (P, V, I o R)",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Dynamic tool input fields
                    when (tool) {
                        CalculatorTool.OHM -> {
                            UnitNumberField(
                                label = "Tensión",
                                value = f1,
                                onValueChange = { f1 = it },
                                unitLabel = vUnit.symbol,
                                onCycleUnit = { vUnit = if (vUnit == VoltageUnit.V) VoltageUnit.KV else VoltageUnit.V },
                                tag = "ohm_v_input"
                            )
                            UnitNumberField(
                                label = "Corriente",
                                value = f2,
                                onValueChange = { f2 = it },
                                unitLabel = iUnit.symbol,
                                onCycleUnit = { iUnit = if (iUnit == CurrentUnit.A) CurrentUnit.MA else CurrentUnit.A },
                                tag = "ohm_i_input"
                            )
                            UnitNumberField(
                                label = "Resistencia",
                                value = f3,
                                onValueChange = { f3 = it },
                                unitLabel = rUnit.symbol,
                                onCycleUnit = { rUnit = if (rUnit == ResistanceUnit.OHM) ResistanceUnit.KOHM else ResistanceUnit.OHM },
                                tag = "ohm_r_input"
                            )
                        }
                        CalculatorTool.DC_POWER -> {
                            UnitNumberField("Potencia (P)", f1, { f1 = it }, pUnit.symbol,
                                onCycleUnit = { pUnit = if (pUnit == PowerUnit.W) PowerUnit.KW else PowerUnit.W })
                            UnitNumberField("Tensión (V)", f2, { f2 = it }, vUnit.symbol,
                                onCycleUnit = { vUnit = if (vUnit == VoltageUnit.V) VoltageUnit.KV else VoltageUnit.V })
                            UnitNumberField("Corriente (I)", f3, { f3 = it }, iUnit.symbol,
                                onCycleUnit = { iUnit = if (iUnit == CurrentUnit.A) CurrentUnit.MA else CurrentUnit.A })
                            UnitNumberField("Resistencia (R)", f4, { f4 = it }, rUnit.symbol,
                                onCycleUnit = { rUnit = if (rUnit == ResistanceUnit.OHM) ResistanceUnit.KOHM else ResistanceUnit.OHM })
                        }
                        CalculatorTool.AC_SINGLE, CalculatorTool.AC_THREE -> {
                            UnitNumberField(
                                if (tool == CalculatorTool.AC_THREE) "Tensión de línea (VL)" else "Tensión (V)",
                                f1, { f1 = it }, vUnit.symbol,
                                onCycleUnit = { vUnit = if (vUnit == VoltageUnit.V) VoltageUnit.KV else VoltageUnit.V }
                            )
                            UnitNumberField("Corriente (I)", f2, { f2 = it }, iUnit.symbol,
                                onCycleUnit = { iUnit = if (iUnit == CurrentUnit.A) CurrentUnit.MA else CurrentUnit.A })
                            SimpleNumberField("Factor de potencia (0.01 – 1.0)", f3, { f3 = it }, unitSuffix = "cos φ")
                        }
                        CalculatorTool.HP_WATTS -> {
                            ChipSelectorRow(listOf("HP", "W", "kW", "CV"), modeChoice) { modeChoice = it }
                            SimpleNumberField("Valor a convertir", f1, { f1 = it }, unitSuffix = modeChoice)
                            SwitchOptionRow("Modo motor (calcular entrada eléctrica / η)", boolToggle) { boolToggle = it }
                            if (boolToggle) {
                                SimpleNumberField("Eficiencia η (ej. 0.85)", f2, { f2 = it }, unitSuffix = "η")
                            }
                        }
                        CalculatorTool.MOTOR_CURRENT -> {
                            SwitchOptionRow("Sistema trifásico (√3)", boolToggle) { boolToggle = it }
                            SimpleNumberField("Potencia del motor", f1, { f1 = it }, unitSuffix = "HP")
                            UnitNumberField("Tensión (V)", f2, { f2 = it }, vUnit.symbol,
                                onCycleUnit = { vUnit = if (vUnit == VoltageUnit.V) VoltageUnit.KV else VoltageUnit.V })
                            SimpleNumberField("Eficiencia η (ej. 0.85)", f3, { f3 = it }, unitSuffix = "η")
                            SimpleNumberField("Factor de potencia (ej. 0.85)", f4, { f4 = it }, unitSuffix = "FP")
                        }
                        CalculatorTool.POWER_FACTOR -> {
                            ChipSelectorRow(listOf("PS" to "P y S", "PQ" to "P y Q", "VIP" to "V, I y P"), modeChoice) { modeChoice = it }
                            UnitNumberField("Potencia Activa (P)", f1, { f1 = it }, pUnit.symbol,
                                onCycleUnit = { pUnit = if (pUnit == PowerUnit.W) PowerUnit.KW else PowerUnit.W })
                            when (modeChoice) {
                                "PS" -> SimpleNumberField("Potencia Aparente S", f2, { f2 = it }, unitSuffix = if (pUnit == PowerUnit.KW) "kVA" else "VA")
                                "PQ" -> SimpleNumberField("Potencia Reactiva Q", f2, { f2 = it }, unitSuffix = if (pUnit == PowerUnit.KW) "kVAR" else "VAR")
                                else -> {
                                    UnitNumberField("Tensión (V)", f2, { f2 = it }, vUnit.symbol,
                                        onCycleUnit = { vUnit = if (vUnit == VoltageUnit.V) VoltageUnit.KV else VoltageUnit.V })
                                    UnitNumberField("Corriente (I)", f3, { f3 = it }, iUnit.symbol,
                                        onCycleUnit = { iUnit = if (iUnit == CurrentUnit.A) CurrentUnit.MA else CurrentUnit.A })
                                }
                            }
                        }
                        CalculatorTool.PF_CORRECTION -> {
                            SimpleNumberField("Potencia Activa P", f1, { f1 = it }, unitSuffix = "kW")
                            SimpleNumberField("FP actual (ej. 0.75)", f2, { f2 = it }, unitSuffix = "FP₁")
                            SimpleNumberField("FP objetivo (ej. 0.95)", f3, { f3 = it }, unitSuffix = "FP₂")
                            SimpleNumberField("Tensión", f4, { f4 = it }, unitSuffix = "V")
                            SimpleNumberField("Frecuencia", f5, { f5 = it }, unitSuffix = "Hz")
                        }
                        CalculatorTool.KW_KVA_AMPS -> {
                            SwitchOptionRow("Sistema trifásico (√3)", boolToggle) { boolToggle = it }
                            ChipSelectorRow(listOf("KW" to "Desde kW", "KVA" to "Desde kVA", "AMPS" to "Desde A"), modeChoice) { modeChoice = it }
                            SimpleNumberField("Valor conocido", f1, { f1 = it }, unitSuffix = modeChoice)
                            SimpleNumberField("Tensión", f2, { f2 = it }, unitSuffix = "V")
                            SimpleNumberField("Factor de potencia (0.01 – 1.0)", f3, { f3 = it }, unitSuffix = "FP")
                        }
                        CalculatorTool.VOLTAGE_DROP -> {
                            SwitchOptionRow("Circuito trifásico (√3)", boolToggle) { boolToggle = it }
                            SimpleNumberField("Longitud unidireccional L", f1, { f1 = it }, unitSuffix = "m")
                            UnitNumberField("Corriente (I)", f2, { f2 = it }, iUnit.symbol,
                                onCycleUnit = { iUnit = if (iUnit == CurrentUnit.A) CurrentUnit.MA else CurrentUnit.A })
                            UnitNumberField("Tensión nominal (V)", f3, { f3 = it }, vUnit.symbol,
                                onCycleUnit = { vUnit = if (vUnit == VoltageUnit.V) VoltageUnit.KV else VoltageUnit.V })
                            Text("Calibre cobre THHN:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AwgDropdownSelector(selectedAwg = modeChoice, onSelect = { modeChoice = it })
                        }
                        CalculatorTool.WIRE_GAUGE, CalculatorTool.BREAKER_SIZE -> {
                            UnitNumberField("Corriente de carga (I)", f1, { f1 = it }, iUnit.symbol,
                                onCycleUnit = { iUnit = if (iUnit == CurrentUnit.A) CurrentUnit.MA else CurrentUnit.A })
                            SwitchOptionRow("Aplicar factor 125 % (carga continua)", boolToggle) { boolToggle = it }
                        }
                        CalculatorTool.ENERGY_COST -> {
                            UnitNumberField("Potencia del equipo", f1, { f1 = it }, pUnit.symbol,
                                onCycleUnit = { pUnit = if (pUnit == PowerUnit.W) PowerUnit.KW else PowerUnit.W })
                            SimpleNumberField("Horas de uso por día (0 – 24)", f2, { f2 = it }, unitSuffix = "h/día")
                            SimpleNumberField("Tarifa eléctrica", f3, { f3 = it }, unitSuffix = "$/kWh")
                        }
                        CalculatorTool.RESISTORS -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SwitchOptionRow("Conexión en paralelo", boolToggle, Modifier.weight(1f)) { boolToggle = it }
                                TextButton(onClick = { rUnit = if (rUnit == ResistanceUnit.OHM) ResistanceUnit.KOHM else ResistanceUnit.OHM }) {
                                    Text("Unidad: ${rUnit.symbol}", fontFamily = JetBrainsMonoFontFamily)
                                }
                            }
                            resistorsList.forEachIndexed { idx, value ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = value,
                                        onValueChange = { updated ->
                                            resistorsList = resistorsList.toMutableList().also { it[idx] = updated }
                                        },
                                        label = { Text("R${idx + 1}") },
                                        trailingIcon = {
                                            Text(
                                                text = rUnit.symbol,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(end = 12.dp)
                                            )
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(style.fieldRadius),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (resistorsList.size > 1) {
                                        IconButton(onClick = {
                                            resistorsList = resistorsList.toMutableList().also { it.removeAt(idx) }
                                        }) {
                                            Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Quitar", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { resistorsList = resistorsList + "" },
                                shape = RoundedCornerShape(style.buttonRadius)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Agregar resistencia")
                            }
                        }
                        CalculatorTool.LIGHTING_LUMENS -> {
                            SimpleNumberField("Iluminancia requerida E", f1, { f1 = it }, unitSuffix = "lux")
                            SimpleNumberField("Área del local A", f2, { f2 = it }, unitSuffix = "m²")
                            SimpleNumberField("Flujo por luminaria Φ", f3, { f3 = it }, unitSuffix = "lm")
                            SimpleNumberField("Coeficiente de utilización CU", f4, { f4 = it }, unitSuffix = "CU")
                            SimpleNumberField("Factor de mantenimiento FM", f5, { f5 = it }, unitSuffix = "FM")
                        }
                    }

                    // Action buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                f1 = ""; f2 = ""; f3 = ""; f4 = ""; f5 = ""; outcome = null
                            },
                            shape = RoundedCornerShape(style.buttonRadius),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(0.36f)
                                .height(48.dp)
                        ) {
                            Text("Limpiar", color = MaterialTheme.colorScheme.onSurface)
                        }
                        Button(
                            onClick = ::executeCalculation,
                            shape = RoundedCornerShape(style.buttonRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(0.64f)
                                .height(48.dp)
                                .testTag("calc_compute_btn")
                        ) {
                            Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Calcular",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // Outcome Section inside main card (Highlighted Result Box + Dashed Formula Box)
                    when (val res = outcome) {
                        is FormulaOutcome.Error -> {
                            Surface(
                                shape = RoundedCornerShape(style.fieldRadius),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = res.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                        is FormulaOutcome.Success -> {
                            val primaryItem = res.results.firstOrNull { it.highlight } ?: res.results.firstOrNull()
                            val secondaryItems = res.results.filter { it != primaryItem }

                            // Highlighted Result Box: 2 dp primary border + primaryContainer fill + JetBrains Mono primary value
                            Surface(
                                shape = RoundedCornerShape(style.fieldRadius),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("calc_result_box")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = (primaryItem?.label ?: "RESULTADO").uppercase(Locale.ROOT),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        TextButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(res.copyText))
                                                Toast.makeText(context, "Resultado copiado", Toast.LENGTH_SHORT).show()
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .height(32.dp)
                                                .testTag("calc_copy_btn")
                                        ) {
                                            Icon(
                                                Icons.Default.ContentCopy,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                "Copiar",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    if (primaryItem != null) {
                                        Text(
                                            text = primaryItem.value,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    if (secondaryItems.isNotEmpty()) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                                        secondaryItems.forEach { item ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = item.label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = item.value,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            res.statusNote?.let { note ->
                                val statusColor = if (res.isWarning) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    electroColors.success
                                }
                                Surface(
                                    shape = RoundedCornerShape(style.fieldRadius),
                                    color = statusColor.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = statusColor,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            // Formula Box with Dashed Border & JetBrains Mono
                            DashedFormulaBox(
                                formula = res.formula,
                                steps = res.steps,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        null -> Unit
                    }
                }
            }

            // 2-Column Quick Access Grid of Other Formulas
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "OTRAS FÓRMULAS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val rows = otherTools.chunked(2)
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { quickTool ->
                            ElectroCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectTool(quickTool) }
                                    .testTag("calc_quick_${quickTool.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = quickTool.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = quickTool.formulaBadge,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean geometric Ohm / Power Law triangle drawn in primary color.
 */
@Composable
private fun FormulaTriangleDiagram(
    topSymbol: String,
    bottomLeftSymbol: String,
    bottomRightSymbol: String,
    caption: String,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    val outline = MaterialTheme.colorScheme.outline

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(ElectroTheme.style.fieldRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, outline, RoundedCornerShape(ElectroTheme.style.fieldRadius))
            .padding(vertical = 12.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(126.dp)
                .height(98.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val strokePx = 2.2.dp.toPx()

                val apex = Offset(w / 2f, 4.dp.toPx())
                val bottomLeft = Offset(6.dp.toPx(), h - 4.dp.toPx())
                val bottomRight = Offset(w - 6.dp.toPx(), h - 4.dp.toPx())

                val trianglePath = Path().apply {
                    moveTo(apex.x, apex.y)
                    lineTo(bottomRight.x, bottomRight.y)
                    lineTo(bottomLeft.x, bottomLeft.y)
                    close()
                }
                drawPath(path = trianglePath, color = container)
                drawPath(
                    path = trianglePath,
                    color = primary,
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Horizontal divider at 54% height
                val midY = apex.y + (bottomLeft.y - apex.y) * 0.54f
                val t = 0.54f
                val leftX = apex.x + (bottomLeft.x - apex.x) * t
                val rightX = apex.x + (bottomRight.x - apex.x) * t
                drawLine(
                    color = primary,
                    start = Offset(leftX, midY),
                    end = Offset(rightX, midY),
                    strokeWidth = strokePx * 0.85f
                )

                // Vertical divider in bottom half
                drawLine(
                    color = primary,
                    start = Offset(w / 2f, midY),
                    end = Offset(w / 2f, bottomLeft.y),
                    strokeWidth = strokePx * 0.85f
                )
            }

            // V (Top)
            Text(
                text = topSymbol,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = primary,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
            )
            // I (Bottom-Left)
            Text(
                text = bottomLeftSymbol,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = primary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 32.dp, bottom = 14.dp)
            )
            // R (Bottom-Right)
            Text(
                text = bottomRightSymbol,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = primary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 32.dp, bottom = 14.dp)
            )
        }
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DashedFormulaBox(
    formula: String,
    steps: List<String>,
    modifier: Modifier = Modifier
) {
    val dashColor = MaterialTheme.colorScheme.outline
    val cornerRadius = ElectroTheme.style.fieldRadius

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .drawBehind {
                val stroke = 1.4.dp.toPx()
                val inset = stroke / 2f
                val r = (cornerRadius.toPx() - inset).coerceAtLeast(0f)
                drawRoundRect(
                    color = dashColor,
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(
                        size.width - stroke,
                        size.height - stroke
                    ),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                )
            }
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "FÓRMULA Y DESARROLLO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formula,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            steps.forEachIndexed { idx, step ->
                Text(
                    text = "${idx + 1}. $step",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun UnitNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    unitLabel: String,
    onCycleUnit: () -> Unit,
    tag: String = ""
) {
    val fieldRadius = ElectroTheme.style.fieldRadius
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        trailingIcon = {
            Surface(
                shape = RoundedCornerShape(ElectroTheme.style.iconBoxRadius),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(ElectroTheme.style.iconBoxRadius))
                    .clickable(onClick = onCycleUnit)
            ) {
                Text(
                    text = unitLabel,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        },
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(fieldRadius),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier)
    )
}

@Composable
private fun SimpleNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    unitSuffix: String = ""
) {
    val fieldRadius = ElectroTheme.style.fieldRadius
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        trailingIcon = if (unitSuffix.isNotEmpty()) {
            {
                Text(
                    text = unitSuffix,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 14.dp)
                )
            }
        } else {
            null
        },
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(fieldRadius),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SwitchOptionRow(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ChipSelectorRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { opt ->
            FilterChip(
                selected = selected.equals(opt, ignoreCase = true),
                onClick = { onSelect(opt) },
                shape = RoundedCornerShape(ElectroTheme.style.chipRadius),
                label = { Text(opt) }
            )
        }
    }
}

@JvmName("ChipSelectorPairsRow")
@Composable
private fun ChipSelectorRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (key, label) ->
            FilterChip(
                selected = selected == key,
                onClick = { onSelect(key) },
                shape = RoundedCornerShape(ElectroTheme.style.chipRadius),
                label = { Text(label) }
            )
        }
    }
}

@Composable
private fun AwgDropdownSelector(selectedAwg: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(ElectroTheme.style.fieldRadius),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                selectedAwg,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ElectricalFormulas.copperThhn75C.forEach { spec ->
                DropdownMenuItem(
                    text = {
                        Text(
                            "${spec.awg} (${spec.ampacity75C.toInt()} A · ${spec.resistanceOhmPerKm} Ω/km)",
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    },
                    onClick = {
                        onSelect(spec.awg)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Preview(name = "Calculadora - Claro Profesional", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CalculatorToolPreviewLight() {
    ElectroCADTheme(themeMode = ThemeMode.LIGHT) {
        CalculatorToolContent(
            tool = CalculatorTool.OHM,
            onBack = {},
            initialV = "120",
            initialI = "10"
        )
    }
}

@Preview(name = "Calculadora - Industrial Voltaje", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CalculatorToolPreviewDark() {
    ElectroCADTheme(themeMode = ThemeMode.DARK) {
        CalculatorToolContent(
            tool = CalculatorTool.OHM,
            onBack = {},
            initialV = "120",
            initialI = "10"
        )
    }
}
