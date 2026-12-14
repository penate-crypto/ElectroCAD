package com.example.ui.cad

import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint as NativePaint
import android.graphics.Path as NativePath
import android.graphics.RectF as NativeRectF
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.CadElement
import com.example.data.SwitchNotationMode
import com.example.ui.theme.DarkElectroColors
import com.example.ui.theme.LightElectroColors
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class SymbolCategory(
    val displayName: String,
    val defaultLayer: String,
    val darkColor: Color,
    val lightColor: Color
) {
    LIGHTING(
        displayName = "Iluminación",
        defaultLayer = "Lighting",
        darkColor = DarkElectroColors.plan.lamps,
        lightColor = LightElectroColors.plan.lamps
    ),
    SWITCHES(
        displayName = "Interruptores",
        defaultLayer = "Switches",
        darkColor = DarkElectroColors.plan.switches,
        lightColor = LightElectroColors.plan.switches
    ),
    OUTLETS(
        displayName = "Tomacorrientes",
        defaultLayer = "Outlets",
        darkColor = DarkElectroColors.plan.outlets,
        lightColor = LightElectroColors.plan.outlets
    ),
    DISTRIBUTION(
        displayName = "Tableros y Distribución",
        defaultLayer = "Distribution",
        darkColor = DarkElectroColors.plan.panel,
        lightColor = LightElectroColors.plan.panel
    ),
    CONDUIT_BOXES(
        displayName = "Cajas y Tubería",
        defaultLayer = "Conduit",
        darkColor = DarkElectroColors.plan.conduit,
        lightColor = LightElectroColors.plan.conduit
    ),
    SPECIALS(
        displayName = "Seguridad y Control",
        defaultLayer = "Lighting",
        darkColor = DarkElectroColors.sections.calculator,
        lightColor = LightElectroColors.sections.calculator
    );

    fun colorForTheme(isDark: Boolean): Color = if (isDark) darkColor else lightColor
}

data class SymbolSpec(
    val type: String,
    val name: String,
    val description: String,
    val category: SymbolCategory,
    val defaultWatts: Float = 0f,
    val defaultMountingHeight: String = "",
    val supportsControlLetter: Boolean = false
)

enum class TextAnchor { CENTER, LEFT, RIGHT }

/**
 * Normalized geometric primitives in local symbol coordinates [-1f .. 1f],
 * rendered identically by Compose DrawScope, Android Native Canvas, and SVG export.
 */
sealed class SymbolPrimitive {
    data class Line(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val strokeScale: Float = 1f
    ) : SymbolPrimitive()

    data class Circle(
        val cx: Float,
        val cy: Float,
        val r: Float,
        val filled: Boolean = false,
        val strokeScale: Float = 1f
    ) : SymbolPrimitive()

    data class Arc(
        val cx: Float,
        val cy: Float,
        val r: Float,
        val startAngleDeg: Float,
        val sweepAngleDeg: Float,
        val filled: Boolean = false,
        val strokeScale: Float = 1f
    ) : SymbolPrimitive()

    data class Rect(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val filled: Boolean = false,
        val strokeScale: Float = 1f
    ) : SymbolPrimitive()

    data class Polygon(
        val points: List<Pair<Float, Float>>,
        val filled: Boolean = false,
        val closed: Boolean = true,
        val strokeScale: Float = 1f
    ) : SymbolPrimitive()

    data class Text(
        val text: String,
        val x: Float,
        val y: Float,
        val sizeFactor: Float = 0.72f,
        val bold: Boolean = true,
        val anchor: TextAnchor = TextAnchor.CENTER,
        val keepUpright: Boolean = true,
        val isSubtle: Boolean = false
    ) : SymbolPrimitive()
}

enum class ConductorKind {
    PHASE,
    NEUTRAL,
    GROUND,
    RETURN
}

data class ConductorTick(
    val kind: ConductorKind,
    val label: String
)

/**
 * Reusable paint/path cache to avoid per-frame allocations inside Compose Canvas and exports.
 */
class SymbolRenderCache {
    val composePath = Path()
    val nativePath = NativePath()
    val nativeRect = NativeRectF()
    val nativeStrokePaint = NativePaint().apply {
        isAntiAlias = true
        style = NativePaint.Style.STROKE
        strokeCap = NativePaint.Cap.ROUND
        strokeJoin = NativePaint.Join.ROUND
    }
    val nativeFillPaint = NativePaint().apply {
        isAntiAlias = true
        style = NativePaint.Style.FILL
    }
    val nativeTextPaint = NativePaint().apply {
        isAntiAlias = true
        style = NativePaint.Style.FILL
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val nativeMonoPaint = NativePaint().apply {
        isAntiAlias = true
        style = NativePaint.Style.FILL
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
}

object ElectricalSymbols {

    val allSymbols: List<SymbolSpec> = listOf(
        // --- INTERRUPTORES (NOTACIÓN "S") ---
        SymbolSpec("SWITCH_SIMPLE", "Interruptor Simple", "Controla un grupo de luminarias desde un punto.", SymbolCategory.SWITCHES, defaultMountingHeight = "1.20", supportsControlLetter = true),
        SymbolSpec("SWITCH_DOUBLE", "Interruptor Doble", "Dos interruptores independientes en una misma caja.", SymbolCategory.SWITCHES, defaultMountingHeight = "1.20", supportsControlLetter = true),
        SymbolSpec("SWITCH_TRIPLE", "Interruptor Triple", "Tres interruptores independientes en una misma caja.", SymbolCategory.SWITCHES, defaultMountingHeight = "1.20", supportsControlLetter = true),
        SymbolSpec("SWITCH_3WAY", "Interruptor 3 Vías", "Conmutable para controlar una luminaria desde dos puntos (escalera/pasillo).", SymbolCategory.SWITCHES, defaultMountingHeight = "1.20", supportsControlLetter = true),
        SymbolSpec("SWITCH_4WAY", "Interruptor 4 Vías", "Interruptor intermedio para control desde tres o más puntos.", SymbolCategory.SWITCHES, defaultMountingHeight = "1.20", supportsControlLetter = true),
        SymbolSpec("SWITCH_DIMMER", "Interruptor Dimmer", "Atenuador regulable de intensidad luminosa.", SymbolCategory.SWITCHES, defaultMountingHeight = "1.20", supportsControlLetter = true),
        SymbolSpec("SWITCH_PILOT", "Interruptor con Piloto", "Interruptor con luz indicadora de circuito energizado.", SymbolCategory.SWITCHES, defaultMountingHeight = "1.20", supportsControlLetter = true),
        SymbolSpec("SWITCH_WP", "Interruptor Intemperie (WP)", "Interruptor hermético con cubierta resistente al agua.", SymbolCategory.SWITCHES, defaultMountingHeight = "1.20", supportsControlLetter = true),

        // --- ILUMINACIÓN ---
        SymbolSpec("LAMP", "Luminaria de Techo", "Salida de techo incandescente o roseta general.", SymbolCategory.LIGHTING, defaultWatts = 60f, supportsControlLetter = true),
        SymbolSpec("LED_LAMP", "Luminaria LED", "Plafón o downlight LED empotrado de bajo consumo.", SymbolCategory.LIGHTING, defaultWatts = 18f, supportsControlLetter = true),
        SymbolSpec("WALL_LAMP", "Aplique de Pared", "Luminaria montada sobre muro o fachada interior.", SymbolCategory.LIGHTING, defaultWatts = 24f, defaultMountingHeight = "2.10", supportsControlLetter = true),
        SymbolSpec("FLUORESCENT", "Luminaria Fluorescente / Tubo", "Luminaria lineal fluorescente o tubo LED.", SymbolCategory.LIGHTING, defaultWatts = 36f, supportsControlLetter = true),
        SymbolSpec("REFLECTOR", "Reflector / Proyector", "Proyector direccional LED para exteriores o patio.", SymbolCategory.LIGHTING, defaultWatts = 50f, supportsControlLetter = true),
        SymbolSpec("EMERGENCY_LAMP", "Lámpara de Emergencia", "Luminaria autónoma con batería de respaldo.", SymbolCategory.LIGHTING, defaultWatts = 12f, supportsControlLetter = false),
        SymbolSpec("CEILING_FAN", "Ventilador de Techo", "Ventilador de techo con luminaria integrada.", SymbolCategory.LIGHTING, defaultWatts = 100f, supportsControlLetter = true),
        SymbolSpec("WALL_FAN", "Ventilador de Pared", "Ventilador oscilante montado en muro.", SymbolCategory.LIGHTING, defaultWatts = 75f, defaultMountingHeight = "2.20", supportsControlLetter = true),
        SymbolSpec("EXTRACTOR", "Extractor de Aire", "Extractor mecánico para baño o cocina.", SymbolCategory.LIGHTING, defaultWatts = 50f, supportsControlLetter = true),

        // --- TOMACORRIENTES ---
        SymbolSpec("OUTLET_SIMPLE", "Toma Sencillo 120V", "Tomacorriente monofásico polarizado sencillo.", SymbolCategory.OUTLETS, defaultWatts = 180f, defaultMountingHeight = "0.30"),
        SymbolSpec("OUTLET_DOUBLE", "Toma Doble (Dúplex)", "Tomacorriente doble polarizado con puesta a tierra.", SymbolCategory.OUTLETS, defaultWatts = 180f, defaultMountingHeight = "0.30"),
        SymbolSpec("OUTLET_GFCI", "Toma GFCI", "Tomacorriente con protección contra falla a tierra (zonas húmedas).", SymbolCategory.OUTLETS, defaultWatts = 180f, defaultMountingHeight = "1.10"),
        SymbolSpec("OUTLET_240V", "Toma Especial 240V", "Salida bifásica de potencia para equipo 240V.", SymbolCategory.OUTLETS, defaultWatts = 2400f, defaultMountingHeight = "0.40"),
        SymbolSpec("OUTLET_EXTERIOR", "Toma Exterior (WP)", "Tomacorriente doble con tapa impermeable para intemperie.", SymbolCategory.OUTLETS, defaultWatts = 180f, defaultMountingHeight = "0.45"),
        SymbolSpec("OUTLET_FLOOR", "Toma de Piso", "Tomacorriente empotrado en losa de piso con tapa metálica.", SymbolCategory.OUTLETS, defaultWatts = 180f, defaultMountingHeight = "0.00"),
        SymbolSpec("OUTLET_KITCHEN", "Toma Cocina (C)", "Salida dedicada sobre encimera de cocina.", SymbolCategory.OUTLETS, defaultWatts = 1500f, defaultMountingHeight = "1.15"),
        SymbolSpec("OUTLET_LAUNDRY", "Toma Lavandería (L)", "Salida dedicada para lavadora o centro de lavado.", SymbolCategory.OUTLETS, defaultWatts = 1500f, defaultMountingHeight = "1.10"),
        SymbolSpec("OUTLET_AC", "Toma Aire Acondicionado (AC)", "Salida dedicada para unidad de aire acondicionado.", SymbolCategory.OUTLETS, defaultWatts = 1800f, defaultMountingHeight = "2.20"),
        SymbolSpec("OUTLET_REFRIGERATOR", "Toma Refrigerador (R)", "Salida dedicada para refrigerador residencial.", SymbolCategory.OUTLETS, defaultWatts = 800f, defaultMountingHeight = "0.40"),
        SymbolSpec("OUTLET_OVEN", "Toma Horno Eléctrico (H)", "Salida dedicada para horno empotrado.", SymbolCategory.OUTLETS, defaultWatts = 2500f, defaultMountingHeight = "0.40"),

        // --- TABLEROS Y DISTRIBUCIÓN ---
        SymbolSpec("MAIN_PANEL", "Tablero Principal (TP)", "Centro de carga principal con interruptor termomagnético general.", SymbolCategory.DISTRIBUTION, defaultMountingHeight = "1.60"),
        SymbolSpec("SUB_PANEL", "Subtablero (ST)", "Tablero secundario de distribución de circuitos derivados.", SymbolCategory.DISTRIBUTION, defaultMountingHeight = "1.60"),
        SymbolSpec("METER", "Medidor de Energía (M)", "Contador de energía eléctrica de acometida.", SymbolCategory.DISTRIBUTION, defaultMountingHeight = "1.70"),
        SymbolSpec("SERVICE_ENTRANCE", "Acometida Eléctrica", "Punto de ingreso de la alimentación desde la red pública.", SymbolCategory.DISTRIBUTION),

        // --- CAJAS Y TUBERÍAS ---
        SymbolSpec("CONDUIT_UP", "Tubería Sube", "Montante de canalización hacia nivel superior.", SymbolCategory.CONDUIT_BOXES),
        SymbolSpec("CONDUIT_DOWN", "Tubería Baja", "Bajada de canalización hacia nivel inferior.", SymbolCategory.CONDUIT_BOXES),
        SymbolSpec("CONDUIT_CROSS", "Cruce de Tubería", "Cruce sin conexión eléctrica entre dos canalizaciones.", SymbolCategory.CONDUIT_BOXES),
        SymbolSpec("BOX_OCT", "Caja Octagonal", "Caja de empalme o salida de techo 4\" octagonal.", SymbolCategory.CONDUIT_BOXES),
        SymbolSpec("BOX_SQ", "Caja Cuadrada 4×4", "Caja metálica o PVC cuadrada de derivación.", SymbolCategory.CONDUIT_BOXES),
        SymbolSpec("BOX_RECT", "Caja Rectangular 2×4", "Caja de pared para interruptores o tomacorrientes.", SymbolCategory.CONDUIT_BOXES),
        SymbolSpec("BOX_REG", "Caja de Registro / Paso", "Caja de inspección para halado de conductores.", SymbolCategory.CONDUIT_BOXES),

        // --- SEGURIDAD Y CONTROL ---
        SymbolSpec("SMOKE_DETECTOR", "Detector de Humo (H)", "Sensor fotoeléctrico o ionizado de humo.", SymbolCategory.SPECIALS, defaultWatts = 5f),
        SymbolSpec("GAS_DETECTOR", "Detector de Gas (G)", "Sensor de fugas de gas LP o natural.", SymbolCategory.SPECIALS, defaultWatts = 5f),
        SymbolSpec("MOTION_SENSOR", "Sensor de Movimiento (PIR)", "Detector infrarrojo pasivo para automatización de iluminación.", SymbolCategory.SPECIALS, defaultWatts = 5f, supportsControlLetter = true),
        SymbolSpec("PHOTOCELL", "Fotocelda (FC)", "Control fotoeléctrico crepuscular para luminarias exteriores.", SymbolCategory.SPECIALS, defaultWatts = 5f, supportsControlLetter = true),
        SymbolSpec("TIMER", "Temporizador (T)", "Interruptor horario o temporizado para circuitos.", SymbolCategory.SPECIALS, defaultWatts = 5f, supportsControlLetter = true),
        SymbolSpec("BELL", "Timbre Residencial", "Zumbador o campana de llamada en acceso.", SymbolCategory.SPECIALS, defaultWatts = 15f)
    )

    private val specByType: Map<String, SymbolSpec> = allSymbols.associateBy { it.type }

    fun normalizeSymbolType(rawType: String, legacySwitchPositions: String = ""): String {
        val clean = rawType.trim().uppercase(Locale.ROOT)
        return when (clean) {
            "SWITCH_BOX" -> AppDatabase.resolveLegacySwitchType(legacySwitchPositions)
            "LIGHT" -> "LAMP"
            "OUTLET" -> "OUTLET_DOUBLE"
            "PANEL" -> "MAIN_PANEL"
            else -> if (specByType.containsKey(clean)) clean else "LAMP"
        }
    }

    fun getSpec(symbolType: String, legacySwitchPositions: String = ""): SymbolSpec {
        val norm = normalizeSymbolType(symbolType, legacySwitchPositions)
        return specByType[norm] ?: allSymbols.first()
    }

    fun isSwitchType(symbolType: String): Boolean =
        normalizeSymbolType(symbolType).startsWith("SWITCH_")

    fun isLightType(symbolType: String): Boolean =
        getSpec(symbolType).category == SymbolCategory.LIGHTING

    fun isOutletType(symbolType: String): Boolean =
        normalizeSymbolType(symbolType).startsWith("OUTLET_")

    /**
     * Returns the display code for a switch symbol under the active symbology standard:
     * - COUNT_BASED: S, S2, S3, S3V, S4V, SD, SP, S WP
     * - WAYS_BASED:  S, 2S, 3S, S3, S4, SD, SP, S WP
     */
    fun getSwitchCode(symbolType: String, mode: SwitchNotationMode): String {
        return when (normalizeSymbolType(symbolType)) {
            "SWITCH_SIMPLE" -> "S"
            "SWITCH_DOUBLE" -> if (mode == SwitchNotationMode.COUNT_BASED) "S2" else "2S"
            "SWITCH_TRIPLE" -> if (mode == SwitchNotationMode.COUNT_BASED) "S3" else "3S"
            "SWITCH_3WAY" -> if (mode == SwitchNotationMode.COUNT_BASED) "S3V" else "S3"
            "SWITCH_4WAY" -> if (mode == SwitchNotationMode.COUNT_BASED) "S4V" else "S4"
            "SWITCH_DIMMER" -> "SD"
            "SWITCH_PILOT" -> "SP"
            "SWITCH_WP" -> "S WP"
            else -> "S"
        }
    }

    /**
     * Returns the short code shown in the Symbol Library and Plan Legend for any symbol.
     */
    fun getShortCode(symbolType: String, mode: SwitchNotationMode): String {
        val norm = normalizeSymbolType(symbolType)
        if (norm.startsWith("SWITCH_")) return getSwitchCode(norm, mode)
        return when (norm) {
            "LAMP" -> "LUM"
            "LED_LAMP" -> "LED"
            "WALL_LAMP" -> "APL"
            "FLUORESCENT" -> "FLU"
            "REFLECTOR" -> "REF"
            "EMERGENCY_LAMP" -> "E"
            "CEILING_FAN" -> "VT"
            "WALL_FAN" -> "VP"
            "EXTRACTOR" -> "EX"
            "OUTLET_SIMPLE" -> "T1"
            "OUTLET_DOUBLE" -> "T2"
            "OUTLET_GFCI" -> "GFCI"
            "OUTLET_240V" -> "240V"
            "OUTLET_EXTERIOR" -> "WP"
            "OUTLET_FLOOR" -> "TPi"
            "OUTLET_KITCHEN" -> "C"
            "OUTLET_LAUNDRY" -> "L"
            "OUTLET_AC" -> "AC"
            "OUTLET_REFRIGERATOR" -> "R"
            "OUTLET_OVEN" -> "H"
            "MAIN_PANEL" -> "TP"
            "SUB_PANEL" -> "ST"
            "METER" -> "M"
            "SERVICE_ENTRANCE" -> "ACOM"
            "CONDUIT_UP" -> "SUBE"
            "CONDUIT_DOWN" -> "BAJA"
            "CONDUIT_CROSS" -> "CRU"
            "BOX_OCT" -> "OCT"
            "BOX_SQ" -> "4x4"
            "BOX_RECT" -> "2x4"
            "BOX_REG" -> "R"
            "SMOKE_DETECTOR" -> "H"
            "GAS_DETECTOR" -> "G"
            "MOTION_SENSOR" -> "PIR"
            "PHOTOCELL" -> "FC"
            "TIMER" -> "T"
            "BELL" -> "TIM"
            else -> norm.take(4)
        }
    }

    fun getCategoryColor(symbolType: String, isDark: Boolean): Color {
        return getSpec(symbolType).category.colorForTheme(isDark)
    }

    /**
     * Suggests the next unused lowercase control letter ('a'..'z', then 'a1'..) for a project.
     */
    fun suggestNextControlLetter(existingElements: List<CadElement>): String {
        val used = mutableSetOf<String>()
        existingElements.forEach { el ->
            el.controlLetters.split(",", ";", " ")
                .map { it.trim().lowercase(Locale.ROOT) }
                .filter { it.isNotEmpty() }
                .forEach { used.add(it) }
        }
        for (c in 'a'..'z') {
            val candidate = c.toString()
            if (candidate !in used) return candidate
        }
        var idx = 1
        while (true) {
            val candidate = "a$idx"
            if (candidate !in used) return candidate
            idx++
        }
    }

    /**
     * Parses conduitCables string into individual conductor ticks for unifilar slash rendering.
     * Supports both 5-part ("type|size|color|use|material") and 3-part ("type|color|use") formats.
     */
    fun parseConductorTicks(conduitCables: String): List<ConductorTick> {
        if (conduitCables.isBlank()) return emptyList()
        val result = mutableListOf<ConductorTick>()
        conduitCables.split(";").forEach { rawEntry ->
            val entry = rawEntry.trim()
            if (entry.isEmpty()) return@forEach
            val parts = entry.split("|").map { it.trim() }
            val useText = when {
                parts.size >= 4 -> parts[3]
                parts.size >= 3 -> parts[2]
                else -> parts.lastOrNull().orEmpty()
            }.lowercase(Locale.ROOT)
            val colorText = when {
                parts.size >= 3 -> parts[2]
                parts.size >= 2 -> parts[1]
                else -> ""
            }.lowercase(Locale.ROOT)

            val kind = when {
                useText.contains("tierra") || useText.contains("gnd") || useText.contains("ground") || colorText.contains("verde") || colorText.contains("desnudo") ->
                    ConductorKind.GROUND
                useText.contains("neutro") || useText.contains("neutral") || colorText.contains("blanco") ->
                    ConductorKind.NEUTRAL
                useText.contains("retorno") || useText.contains("control") || useText.contains("viajer") ->
                    ConductorKind.RETURN
                else -> ConductorKind.PHASE
            }
            val sizeLabel = if (parts.size >= 2) parts[1] else ""
            result.add(ConductorTick(kind = kind, label = sizeLabel))
        }
        return result
    }

    /**
     * Builds the unified geometric primitives for any symbol type in normalized [-1..1] coordinates.
     */
    fun buildPrimitives(
        symbolType: String,
        settings: AppSettings = AppSettings(),
        controlLetters: String = "",
        powerWatts: Float = 0f,
        mountingHeight: String = "",
        circuitNumber: String = "",
        customLabel: String = "",
        legacySwitchPositions: String = ""
    ): List<SymbolPrimitive> {
        val norm = normalizeSymbolType(symbolType, legacySwitchPositions)
        val out = mutableListOf<SymbolPrimitive>()

        when (norm) {
            // ================= INTERRUPTORES =================
            "SWITCH_SIMPLE", "SWITCH_DOUBLE", "SWITCH_TRIPLE",
            "SWITCH_3WAY", "SWITCH_4WAY", "SWITCH_DIMMER",
            "SWITCH_PILOT", "SWITCH_WP" -> {
                if (settings.switchWithCircle) {
                    out += SymbolPrimitive.Circle(0f, 0f, 0.90f, filled = false, strokeScale = 1.05f)
                }
                val code = getSwitchCode(norm, settings.switchNotationMode)
                if (norm == "SWITCH_WP") {
                    out += SymbolPrimitive.Text("S", 0f, 0f, sizeFactor = if (settings.switchWithCircle) 1.0f else 1.25f, bold = true)
                    out += SymbolPrimitive.Text("WP", 1.15f, -0.78f, sizeFactor = 0.56f, bold = true, anchor = TextAnchor.LEFT)
                } else if (code.startsWith("S") && code.length > 1 && code[1].isDigit()) {
                    // Bold S with numeric subscript (e.g., S₂, S₃, S₃ᵥ, S₄ᵥ)
                    val suffix = code.substring(1)
                    val sSize = if (settings.switchWithCircle) 0.96f else 1.22f
                    val subSize = if (suffix.length >= 2) {
                        if (settings.switchWithCircle) 0.50f else 0.62f
                    } else {
                        if (settings.switchWithCircle) 0.60f else 0.72f
                    }
                    out += SymbolPrimitive.Text("S", -0.22f, -0.04f, sizeFactor = sSize, bold = true)
                    out += SymbolPrimitive.Text(suffix, 0.24f, 0.34f, sizeFactor = subSize, bold = true, anchor = TextAnchor.LEFT)
                } else {
                    val size = when {
                        code.length >= 3 -> if (settings.switchWithCircle) 0.72f else 0.92f
                        code.length == 2 -> if (settings.switchWithCircle) 0.85f else 1.08f
                        else -> if (settings.switchWithCircle) 1.05f else 1.30f
                    }
                    out += SymbolPrimitive.Text(code, 0f, 0f, sizeFactor = size, bold = true)
                }
                if (norm == "SWITCH_PILOT") {
                    out += SymbolPrimitive.Circle(0.75f, -0.75f, 0.22f, filled = true)
                }
            }

            // ================= ILUMINACIÓN =================
            "LAMP" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.92f, filled = false, strokeScale = 1.05f)
                val d = 0.65f
                out += SymbolPrimitive.Line(-d, -d, d, d, strokeScale = 0.95f)
                out += SymbolPrimitive.Line(-d, d, d, -d, strokeScale = 0.95f)
            }

            "LED_LAMP" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.92f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Circle(0f, 0f, 0.34f, filled = true)
            }

            "WALL_LAMP" -> {
                // Mounting line on left/wall + semicircle projecting outward
                out += SymbolPrimitive.Line(-0.85f, -0.90f, -0.85f, 0.90f, strokeScale = 1.3f)
                out += SymbolPrimitive.Arc(-0.85f, 0f, 0.82f, startAngleDeg = -90f, sweepAngleDeg = 180f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(-0.85f, 0f, -0.05f, 0f, strokeScale = 0.85f)
                out += SymbolPrimitive.Line(-0.62f, -0.42f, -0.25f, 0.42f, strokeScale = 0.85f)
                out += SymbolPrimitive.Line(-0.62f, 0.42f, -0.25f, -0.42f, strokeScale = 0.85f)
            }

            "FLUORESCENT" -> {
                out += SymbolPrimitive.Rect(-1.35f, -0.42f, 1.35f, 0.42f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(-1.35f, 0f, 1.35f, 0f, strokeScale = 0.9f)
                out += SymbolPrimitive.Line(-0.90f, -0.42f, -0.90f, 0.42f, strokeScale = 0.8f)
                out += SymbolPrimitive.Line(0.90f, -0.42f, 0.90f, 0.42f, strokeScale = 0.8f)
            }

            "REFLECTOR" -> {
                out += SymbolPrimitive.Circle(-0.25f, 0f, 0.56f, filled = false, strokeScale = 1.05f)
                // Directional light fan / triangle
                out += SymbolPrimitive.Polygon(
                    points = listOf(
                        Pair(0.28f, -0.22f),
                        Pair(1.15f, -0.78f),
                        Pair(1.15f, 0.78f),
                        Pair(0.28f, 0.22f)
                    ),
                    filled = false,
                    closed = true,
                    strokeScale = 1.0f
                )
                out += SymbolPrimitive.Line(0.32f, 0f, 1.10f, 0f, strokeScale = 0.8f)
            }

            "EMERGENCY_LAMP" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.92f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Arc(0f, 0f, 0.90f, startAngleDeg = -90f, sweepAngleDeg = 90f, filled = true)
                val d = 0.64f
                out += SymbolPrimitive.Line(-d, -d, d, d, strokeScale = 0.9f)
                out += SymbolPrimitive.Line(-d, d, d, -d, strokeScale = 0.9f)
                out += SymbolPrimitive.Text("E", 1.10f, -0.78f, sizeFactor = 0.62f, bold = true, anchor = TextAnchor.LEFT)
            }

            "CEILING_FAN" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.34f, filled = false, strokeScale = 1.0f)
                out += SymbolPrimitive.Circle(0f, 0f, 0.14f, filled = true)
                for (i in 0 until 3) {
                    val angleRad = (i * 120.0 - 90.0) * PI / 180.0
                    val a1 = angleRad - 0.26
                    val a2 = angleRad + 0.26
                    out += SymbolPrimitive.Polygon(
                        points = listOf(
                            Pair((cos(a1) * 0.35).toFloat(), (sin(a1) * 0.35).toFloat()),
                            Pair((cos(a1) * 1.10).toFloat(), (sin(a1) * 1.10).toFloat()),
                            Pair((cos(angleRad) * 1.22).toFloat(), (sin(angleRad) * 1.22).toFloat()),
                            Pair((cos(a2) * 1.10).toFloat(), (sin(a2) * 1.10).toFloat()),
                            Pair((cos(a2) * 0.35).toFloat(), (sin(a2) * 0.35).toFloat())
                        ),
                        filled = false,
                        closed = true,
                        strokeScale = 0.95f
                    )
                }
            }

            "WALL_FAN" -> {
                out += SymbolPrimitive.Line(-0.95f, -0.75f, -0.95f, 0.75f, strokeScale = 1.3f)
                out += SymbolPrimitive.Circle(0.15f, 0f, 0.72f, filled = false, strokeScale = 1.0f)
                out += SymbolPrimitive.Line(-0.95f, 0f, -0.57f, 0f, strokeScale = 1.0f)
                out += SymbolPrimitive.Line(-0.22f, -0.37f, 0.52f, 0.37f, strokeScale = 0.9f)
                out += SymbolPrimitive.Line(-0.22f, 0.37f, 0.52f, -0.37f, strokeScale = 0.9f)
            }

            "EXTRACTOR" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.92f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(-0.78f, -0.30f, 0.78f, 0.30f, strokeScale = 0.9f)
                out += SymbolPrimitive.Line(-0.78f, 0.30f, 0.78f, -0.30f, strokeScale = 0.9f)
                out += SymbolPrimitive.Line(0f, -0.82f, 0f, 0.82f, strokeScale = 0.85f)
                out += SymbolPrimitive.Text("EX", 1.08f, -0.78f, sizeFactor = 0.58f, bold = true, anchor = TextAnchor.LEFT)
            }

            // ================= TOMACORRIENTES =================
            "OUTLET_SIMPLE" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.76f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(-1.05f, 0f, 1.05f, 0f, strokeScale = 1.15f)
            }

            "OUTLET_DOUBLE" -> {
                addDuplexOutlet(out)
            }

            "OUTLET_GFCI" -> {
                addDuplexOutlet(out)
                out += SymbolPrimitive.Text("GFCI", 1.12f, -0.72f, sizeFactor = 0.52f, bold = true, anchor = TextAnchor.LEFT)
            }

            "OUTLET_240V" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.78f, filled = false, strokeScale = 1.1f)
                out += SymbolPrimitive.Line(-1.08f, -0.34f, 1.08f, -0.34f, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(-1.08f, 0f, 1.08f, 0f, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(-1.08f, 0.34f, 1.08f, 0.34f, strokeScale = 1.05f)
                out += SymbolPrimitive.Text("240V", 1.14f, -0.72f, sizeFactor = 0.50f, bold = true, anchor = TextAnchor.LEFT)
            }

            "OUTLET_EXTERIOR" -> {
                addDuplexOutlet(out)
                out += SymbolPrimitive.Text("WP", 1.12f, -0.72f, sizeFactor = 0.56f, bold = true, anchor = TextAnchor.LEFT)
            }

            "OUTLET_FLOOR" -> {
                out += SymbolPrimitive.Rect(-0.98f, -0.98f, 0.98f, 0.98f, filled = false, strokeScale = 1.0f)
                out += SymbolPrimitive.Circle(0f, 0f, 0.62f, filled = false, strokeScale = 1.0f)
                out += SymbolPrimitive.Line(-0.84f, -0.22f, 0.84f, -0.22f, strokeScale = 0.95f)
                out += SymbolPrimitive.Line(-0.84f, 0.22f, 0.84f, 0.22f, strokeScale = 0.95f)
            }

            "OUTLET_KITCHEN" -> addSpecialOutlet(out, "C")
            "OUTLET_LAUNDRY" -> addSpecialOutlet(out, "L")
            "OUTLET_AC" -> addSpecialOutlet(out, "AC")
            "OUTLET_REFRIGERATOR" -> addSpecialOutlet(out, "R")
            "OUTLET_OVEN" -> addSpecialOutlet(out, "H")

            // ================= TABLEROS Y DISTRIBUCIÓN =================
            "MAIN_PANEL" -> {
                out += SymbolPrimitive.Rect(-1.25f, -0.68f, 1.25f, 0.68f, filled = false, strokeScale = 1.25f)
                // Half-filled diagonally
                out += SymbolPrimitive.Polygon(
                    points = listOf(
                        Pair(-1.25f, -0.68f),
                        Pair(1.25f, -0.68f),
                        Pair(-1.25f, 0.68f)
                    ),
                    filled = true,
                    closed = true
                )
                val panelTag = customLabel.trim().take(8).ifEmpty { "TP" }
                out += SymbolPrimitive.Text(panelTag, 0f, 1.28f, sizeFactor = 0.64f, bold = true)
            }

            "SUB_PANEL" -> {
                out += SymbolPrimitive.Rect(-1.20f, -0.64f, 1.20f, 0.64f, filled = false, strokeScale = 1.2f)
                // Hatched diagonal lines
                out += SymbolPrimitive.Line(-1.20f, 0.15f, -0.40f, -0.64f, strokeScale = 0.85f)
                out += SymbolPrimitive.Line(-0.85f, 0.64f, 0.45f, -0.64f, strokeScale = 0.85f)
                out += SymbolPrimitive.Line(0.05f, 0.64f, 1.20f, -0.50f, strokeScale = 0.85f)
                out += SymbolPrimitive.Line(0.75f, 0.64f, 1.20f, 0.20f, strokeScale = 0.85f)
                val subTag = customLabel.trim().take(8).ifEmpty { "ST" }
                out += SymbolPrimitive.Text(subTag, 0f, 1.24f, sizeFactor = 0.64f, bold = true)
            }

            "METER" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.96f, filled = false, strokeScale = 1.2f)
                out += SymbolPrimitive.Text("M", 0f, 0f, sizeFactor = 0.96f, bold = true)
            }

            "SERVICE_ENTRANCE" -> {
                out += SymbolPrimitive.Circle(0.25f, 0f, 0.66f, filled = false, strokeScale = 1.15f)
                // Incoming arrow entering circle
                out += SymbolPrimitive.Line(-1.35f, 0f, 0.25f, 0f, strokeScale = 1.2f)
                out += SymbolPrimitive.Polygon(
                    points = listOf(
                        Pair(0.25f, 0f),
                        Pair(-0.28f, -0.32f),
                        Pair(-0.28f, 0.32f)
                    ),
                    filled = true,
                    closed = true
                )
            }

            // ================= CAJAS Y TUBERÍAS =================
            "CONDUIT_UP" -> {
                out += SymbolPrimitive.Circle(0f, 0.28f, 0.56f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(0f, 0.28f, 0f, -1.05f, strokeScale = 1.15f)
                out += SymbolPrimitive.Polygon(
                    points = listOf(Pair(0f, -1.12f), Pair(-0.32f, -0.64f), Pair(0.32f, -0.64f)),
                    filled = true,
                    closed = true
                )
            }

            "CONDUIT_DOWN" -> {
                out += SymbolPrimitive.Circle(0f, -0.28f, 0.56f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(0f, -0.28f, 0f, 1.05f, strokeScale = 1.15f)
                out += SymbolPrimitive.Polygon(
                    points = listOf(Pair(0f, 1.12f), Pair(-0.32f, 0.64f), Pair(0.32f, 0.64f)),
                    filled = true,
                    closed = true
                )
            }

            "CONDUIT_CROSS" -> {
                out += SymbolPrimitive.Line(-1.05f, 0f, 1.05f, 0f, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(0f, -1.05f, 0f, -0.40f, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(0f, 0.40f, 0f, 1.05f, strokeScale = 1.05f)
                out += SymbolPrimitive.Arc(0f, 0f, 0.40f, startAngleDeg = -90f, sweepAngleDeg = 180f, filled = false, strokeScale = 1.05f)
            }

            "BOX_OCT" -> {
                val pts = (0 until 8).map { i ->
                    val a = (i * 45.0 + 22.5) * PI / 180.0
                    Pair((cos(a) * 0.92).toFloat(), (sin(a) * 0.92).toFloat())
                }
                out += SymbolPrimitive.Polygon(pts, filled = false, closed = true, strokeScale = 1.05f)
                out += SymbolPrimitive.Circle(0f, 0f, 0.14f, filled = true)
            }

            "BOX_SQ" -> {
                out += SymbolPrimitive.Rect(-0.86f, -0.86f, 0.86f, 0.86f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(-0.86f, -0.86f, 0.86f, 0.86f, strokeScale = 0.85f)
            }

            "BOX_RECT" -> {
                out += SymbolPrimitive.Rect(-0.98f, -0.58f, 0.98f, 0.58f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Circle(-0.62f, 0f, 0.10f, filled = true)
                out += SymbolPrimitive.Circle(0.62f, 0f, 0.10f, filled = true)
            }

            "BOX_REG" -> {
                out += SymbolPrimitive.Rect(-0.88f, -0.88f, 0.88f, 0.88f, filled = false, strokeScale = 1.1f)
                out += SymbolPrimitive.Text("R", 0f, 0f, sizeFactor = 0.86f, bold = true)
            }

            // ================= SEGURIDAD Y CONTROL =================
            "SMOKE_DETECTOR" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.90f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Text("H", 0f, 0f, sizeFactor = 0.88f, bold = true)
            }

            "GAS_DETECTOR" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.90f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Text("G", 0f, 0f, sizeFactor = 0.88f, bold = true)
            }

            "MOTION_SENSOR" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.88f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Arc(0f, 0f, 1.18f, startAngleDeg = -45f, sweepAngleDeg = 90f, filled = false, strokeScale = 0.8f)
                out += SymbolPrimitive.Text("PIR", 0f, 0f, sizeFactor = 0.62f, bold = true)
            }

            "PHOTOCELL" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.84f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Line(-1.25f, -0.55f, -0.92f, -0.30f, strokeScale = 0.9f)
                out += SymbolPrimitive.Line(-1.25f, 0.05f, -0.92f, 0.25f, strokeScale = 0.9f)
                out += SymbolPrimitive.Text("FC", 0f, 0f, sizeFactor = 0.72f, bold = true)
            }

            "TIMER" -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.90f, filled = false, strokeScale = 1.05f)
                out += SymbolPrimitive.Text("T", 0f, 0f, sizeFactor = 0.88f, bold = true)
            }

            "BELL" -> {
                out += SymbolPrimitive.Arc(0f, 0.20f, 0.78f, startAngleDeg = 180f, sweepAngleDeg = 180f, filled = false, strokeScale = 1.1f)
                out += SymbolPrimitive.Line(-0.88f, 0.20f, 0.88f, 0.20f, strokeScale = 1.15f)
                out += SymbolPrimitive.Circle(0f, 0.50f, 0.20f, filled = true)
            }

            else -> {
                out += SymbolPrimitive.Circle(0f, 0f, 0.85f, filled = false)
                out += SymbolPrimitive.Text(norm.take(2), 0f, 0f, sizeFactor = 0.70f, bold = true)
            }
        }

        // --- Dynamic Unifilar Annotations (control letters, watts, height, circuit) ---
        val cleanControl = controlLetters.trim().lowercase(Locale.ROOT)
        if (cleanControl.isNotEmpty()) {
            out += SymbolPrimitive.Text(
                text = cleanControl,
                x = 1.15f,
                y = 0.72f,
                sizeFactor = 0.64f,
                bold = true,
                anchor = TextAnchor.LEFT
            )
        }

        val cleanCircuit = circuitNumber.trim()
        if (cleanCircuit.isNotEmpty() && norm != "MAIN_PANEL" && norm != "SUB_PANEL") {
            val formattedCircuit = if (cleanCircuit.startsWith("C", ignoreCase = true)) cleanCircuit.uppercase(Locale.ROOT) else "C-$cleanCircuit"
            out += SymbolPrimitive.Text(
                text = formattedCircuit,
                x = 0f,
                y = -1.36f,
                sizeFactor = 0.54f,
                bold = true,
                anchor = TextAnchor.CENTER,
                isSubtle = true
            )
        }

        if (powerWatts > 0f && isLightType(norm)) {
            val wattsText = "${powerWatts.toInt()}W"
            out += SymbolPrimitive.Text(
                text = wattsText,
                x = 0f,
                y = 1.38f,
                sizeFactor = 0.50f,
                bold = false,
                anchor = TextAnchor.CENTER,
                isSubtle = true
            )
        }

        val cleanHeight = mountingHeight.trim()
        if (cleanHeight.isNotEmpty() && isOutletType(norm)) {
            val hText = if (cleanHeight.startsWith("h", ignoreCase = true)) cleanHeight else "h=$cleanHeight"
            out += SymbolPrimitive.Text(
                text = hText,
                x = 0f,
                y = 1.38f,
                sizeFactor = 0.48f,
                bold = false,
                anchor = TextAnchor.CENTER,
                isSubtle = true
            )
        }

        return out
    }

    private fun addDuplexOutlet(out: MutableList<SymbolPrimitive>) {
        out += SymbolPrimitive.Circle(0f, 0f, 0.78f, filled = false, strokeScale = 1.05f)
        out += SymbolPrimitive.Line(-1.08f, -0.25f, 1.08f, -0.25f, strokeScale = 1.1f)
        out += SymbolPrimitive.Line(-1.08f, 0.25f, 1.08f, 0.25f, strokeScale = 1.1f)
    }

    private fun addSpecialOutlet(out: MutableList<SymbolPrimitive>, sigla: String) {
        addDuplexOutlet(out)
        out += SymbolPrimitive.Circle(0f, 0f, 0.20f, filled = true)
        out += SymbolPrimitive.Text(sigla, 1.14f, -0.72f, sizeFactor = 0.58f, bold = true, anchor = TextAnchor.LEFT)
    }

    // ==================== COORDINATE TRANSFORM HELPERS ====================

    private fun transformPoint(
        lx: Float,
        ly: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        cosR: Float,
        sinR: Float
    ): Pair<Float, Float> {
        val sx = lx * radius
        val sy = ly * radius
        val rx = sx * cosR - sy * sinR
        val ry = sx * sinR + sy * cosR
        return Pair(cx + rx, cy + ry)
    }

    // ==================== 1. COMPOSE DRAWSCOPE RENDERER ====================

    fun drawToCompose(
        drawScope: DrawScope,
        symbolType: String,
        center: Offset,
        radius: Float,
        color: Color,
        rotationDeg: Float = 0f,
        settings: AppSettings = AppSettings(),
        controlLetters: String = "",
        powerWatts: Float = 0f,
        mountingHeight: String = "",
        circuitNumber: String = "",
        customLabel: String = "",
        legacySwitchPositions: String = "",
        cache: SymbolRenderCache = SymbolRenderCache()
    ) {
        val primitives = buildPrimitives(
            symbolType = symbolType,
            settings = settings,
            controlLetters = controlLetters,
            powerWatts = powerWatts,
            mountingHeight = mountingHeight,
            circuitNumber = circuitNumber,
            customLabel = customLabel,
            legacySwitchPositions = legacySwitchPositions
        )
        val rad = rotationDeg * PI.toFloat() / 180f
        val cosR = cos(rad)
        val sinR = sin(rad)
        val baseStroke = (radius * 0.115f).coerceIn(1.2f, 6.0f)

        primitives.forEach { p ->
            when (p) {
                is SymbolPrimitive.Line -> {
                    val (x1, y1) = transformPoint(p.x1, p.y1, center.x, center.y, radius, cosR, sinR)
                    val (x2, y2) = transformPoint(p.x2, p.y2, center.x, center.y, radius, cosR, sinR)
                    drawScope.drawLine(
                        color = color,
                        start = Offset(x1, y1),
                        end = Offset(x2, y2),
                        strokeWidth = baseStroke * p.strokeScale,
                        cap = StrokeCap.Round
                    )
                }

                is SymbolPrimitive.Circle -> {
                    val (cx, cy) = transformPoint(p.cx, p.cy, center.x, center.y, radius, cosR, sinR)
                    val r = p.r * radius
                    drawScope.drawCircle(
                        color = color,
                        radius = r,
                        center = Offset(cx, cy),
                        style = if (p.filled) Fill else Stroke(width = baseStroke * p.strokeScale)
                    )
                }

                is SymbolPrimitive.Arc -> {
                    val (cx, cy) = transformPoint(p.cx, p.cy, center.x, center.y, radius, cosR, sinR)
                    val r = p.r * radius
                    drawScope.drawArc(
                        color = color,
                        startAngle = p.startAngleDeg + rotationDeg,
                        sweepAngle = p.sweepAngleDeg,
                        useCenter = p.filled,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2f, r * 2f),
                        style = if (p.filled) Fill else Stroke(width = baseStroke * p.strokeScale, cap = StrokeCap.Round)
                    )
                }

                is SymbolPrimitive.Rect -> {
                    val corners = listOf(
                        transformPoint(p.left, p.top, center.x, center.y, radius, cosR, sinR),
                        transformPoint(p.right, p.top, center.x, center.y, radius, cosR, sinR),
                        transformPoint(p.right, p.bottom, center.x, center.y, radius, cosR, sinR),
                        transformPoint(p.left, p.bottom, center.x, center.y, radius, cosR, sinR)
                    )
                    cache.composePath.reset()
                    cache.composePath.moveTo(corners[0].first, corners[0].second)
                    for (i in 1 until corners.size) {
                        cache.composePath.lineTo(corners[i].first, corners[i].second)
                    }
                    cache.composePath.close()
                    drawScope.drawPath(
                        path = cache.composePath,
                        color = color,
                        style = if (p.filled) Fill else Stroke(
                            width = baseStroke * p.strokeScale,
                            join = StrokeJoin.Round
                        )
                    )
                }

                is SymbolPrimitive.Polygon -> {
                    if (p.points.size >= 2) {
                        cache.composePath.reset()
                        val first = transformPoint(p.points[0].first, p.points[0].second, center.x, center.y, radius, cosR, sinR)
                        cache.composePath.moveTo(first.first, first.second)
                        for (i in 1 until p.points.size) {
                            val pt = transformPoint(p.points[i].first, p.points[i].second, center.x, center.y, radius, cosR, sinR)
                            cache.composePath.lineTo(pt.first, pt.second)
                        }
                        if (p.closed) cache.composePath.close()
                        drawScope.drawPath(
                            path = cache.composePath,
                            color = color,
                            style = if (p.filled) Fill else Stroke(
                                width = baseStroke * p.strokeScale,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                is SymbolPrimitive.Text -> {
                    val (tx, ty) = if (p.keepUpright) {
                        // Keep text upright even if symbol is rotated
                        if (p.x == 0f && p.y == 0f) {
                            Pair(center.x, center.y)
                        } else {
                            transformPoint(p.x, p.y, center.x, center.y, radius, cosR, sinR)
                        }
                    } else {
                        transformPoint(p.x, p.y, center.x, center.y, radius, cosR, sinR)
                    }
                    val textColor = if (p.isSubtle) color.copy(alpha = 0.85f) else color
                    val paint = cache.nativeTextPaint
                    paint.color = textColor.toArgb()
                    paint.textSize = (radius * p.sizeFactor).coerceAtLeast(6f)
                    paint.typeface = Typeface.create(
                        Typeface.SANS_SERIF,
                        if (p.bold) Typeface.BOLD else Typeface.NORMAL
                    )
                    paint.textAlign = when (p.anchor) {
                        TextAnchor.CENTER -> NativePaint.Align.CENTER
                        TextAnchor.LEFT -> NativePaint.Align.LEFT
                        TextAnchor.RIGHT -> NativePaint.Align.RIGHT
                    }
                    val fm = paint.fontMetrics
                    val baselineY = ty - (fm.ascent + fm.descent) / 2f
                    drawScope.drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawText(p.text, tx, baselineY, paint)
                    }
                }
            }
        }
    }

    // ==================== 2. ANDROID NATIVE CANVAS RENDERER (PNG / PDF) ====================

    fun drawToNativeCanvas(
        canvas: NativeCanvas,
        symbolType: String,
        cx: Float,
        cy: Float,
        radius: Float,
        colorArgb: Int,
        rotationDeg: Float = 0f,
        settings: AppSettings = AppSettings(),
        controlLetters: String = "",
        powerWatts: Float = 0f,
        mountingHeight: String = "",
        circuitNumber: String = "",
        customLabel: String = "",
        legacySwitchPositions: String = "",
        cache: SymbolRenderCache = SymbolRenderCache()
    ) {
        val primitives = buildPrimitives(
            symbolType = symbolType,
            settings = settings,
            controlLetters = controlLetters,
            powerWatts = powerWatts,
            mountingHeight = mountingHeight,
            circuitNumber = circuitNumber,
            customLabel = customLabel,
            legacySwitchPositions = legacySwitchPositions
        )
        val rad = rotationDeg * PI.toFloat() / 180f
        val cosR = cos(rad)
        val sinR = sin(rad)
        val baseStroke = (radius * 0.115f).coerceIn(1.0f, 5.5f)

        val strokePaint = cache.nativeStrokePaint
        val fillPaint = cache.nativeFillPaint
        val textPaint = cache.nativeTextPaint
        strokePaint.color = colorArgb
        fillPaint.color = colorArgb

        primitives.forEach { p ->
            when (p) {
                is SymbolPrimitive.Line -> {
                    val (x1, y1) = transformPoint(p.x1, p.y1, cx, cy, radius, cosR, sinR)
                    val (x2, y2) = transformPoint(p.x2, p.y2, cx, cy, radius, cosR, sinR)
                    strokePaint.strokeWidth = baseStroke * p.strokeScale
                    canvas.drawLine(x1, y1, x2, y2, strokePaint)
                }

                is SymbolPrimitive.Circle -> {
                    val (px, py) = transformPoint(p.cx, p.cy, cx, cy, radius, cosR, sinR)
                    val r = p.r * radius
                    if (p.filled) {
                        canvas.drawCircle(px, py, r, fillPaint)
                    } else {
                        strokePaint.strokeWidth = baseStroke * p.strokeScale
                        canvas.drawCircle(px, py, r, strokePaint)
                    }
                }

                is SymbolPrimitive.Arc -> {
                    val (px, py) = transformPoint(p.cx, p.cy, cx, cy, radius, cosR, sinR)
                    val r = p.r * radius
                    cache.nativeRect.set(px - r, py - r, px + r, py + r)
                    if (p.filled) {
                        canvas.drawArc(cache.nativeRect, p.startAngleDeg + rotationDeg, p.sweepAngleDeg, true, fillPaint)
                    } else {
                        strokePaint.strokeWidth = baseStroke * p.strokeScale
                        canvas.drawArc(cache.nativeRect, p.startAngleDeg + rotationDeg, p.sweepAngleDeg, false, strokePaint)
                    }
                }

                is SymbolPrimitive.Rect -> {
                    val corners = listOf(
                        transformPoint(p.left, p.top, cx, cy, radius, cosR, sinR),
                        transformPoint(p.right, p.top, cx, cy, radius, cosR, sinR),
                        transformPoint(p.right, p.bottom, cx, cy, radius, cosR, sinR),
                        transformPoint(p.left, p.bottom, cx, cy, radius, cosR, sinR)
                    )
                    cache.nativePath.reset()
                    cache.nativePath.moveTo(corners[0].first, corners[0].second)
                    for (i in 1 until corners.size) {
                        cache.nativePath.lineTo(corners[i].first, corners[i].second)
                    }
                    cache.nativePath.close()
                    if (p.filled) {
                        canvas.drawPath(cache.nativePath, fillPaint)
                    } else {
                        strokePaint.strokeWidth = baseStroke * p.strokeScale
                        canvas.drawPath(cache.nativePath, strokePaint)
                    }
                }

                is SymbolPrimitive.Polygon -> {
                    if (p.points.size >= 2) {
                        cache.nativePath.reset()
                        val first = transformPoint(p.points[0].first, p.points[0].second, cx, cy, radius, cosR, sinR)
                        cache.nativePath.moveTo(first.first, first.second)
                        for (i in 1 until p.points.size) {
                            val pt = transformPoint(p.points[i].first, p.points[i].second, cx, cy, radius, cosR, sinR)
                            cache.nativePath.lineTo(pt.first, pt.second)
                        }
                        if (p.closed) cache.nativePath.close()
                        if (p.filled) {
                            canvas.drawPath(cache.nativePath, fillPaint)
                        } else {
                            strokePaint.strokeWidth = baseStroke * p.strokeScale
                            canvas.drawPath(cache.nativePath, strokePaint)
                        }
                    }
                }

                is SymbolPrimitive.Text -> {
                    val (tx, ty) = if (p.x == 0f && p.y == 0f) {
                        Pair(cx, cy)
                    } else {
                        transformPoint(p.x, p.y, cx, cy, radius, cosR, sinR)
                    }
                    textPaint.color = colorArgb
                    textPaint.alpha = if (p.isSubtle) 215 else 255
                    textPaint.textSize = (radius * p.sizeFactor).coerceAtLeast(5.5f)
                    textPaint.typeface = Typeface.create(
                        Typeface.SANS_SERIF,
                        if (p.bold) Typeface.BOLD else Typeface.NORMAL
                    )
                    textPaint.textAlign = when (p.anchor) {
                        TextAnchor.CENTER -> NativePaint.Align.CENTER
                        TextAnchor.LEFT -> NativePaint.Align.LEFT
                        TextAnchor.RIGHT -> NativePaint.Align.RIGHT
                    }
                    val fm = textPaint.fontMetrics
                    val baselineY = ty - (fm.ascent + fm.descent) / 2f
                    canvas.drawText(p.text, tx, baselineY, textPaint)
                }
            }
        }
    }

    // ==================== 3. SVG STRING RENDERER ====================

    fun toSvgElements(
        symbolType: String,
        cx: Float,
        cy: Float,
        radius: Float,
        hexColor: String,
        rotationDeg: Float = 0f,
        settings: AppSettings = AppSettings(),
        controlLetters: String = "",
        powerWatts: Float = 0f,
        mountingHeight: String = "",
        circuitNumber: String = "",
        customLabel: String = "",
        legacySwitchPositions: String = ""
    ): String {
        val primitives = buildPrimitives(
            symbolType = symbolType,
            settings = settings,
            controlLetters = controlLetters,
            powerWatts = powerWatts,
            mountingHeight = mountingHeight,
            circuitNumber = circuitNumber,
            customLabel = customLabel,
            legacySwitchPositions = legacySwitchPositions
        )
        val rad = rotationDeg * PI.toFloat() / 180f
        val cosR = cos(rad)
        val sinR = sin(rad)
        val baseStroke = (radius * 0.115f).coerceIn(1.0f, 5.5f)
        val sb = StringBuilder()

        fun fmt(v: Float): String = String.format(Locale.US, "%.2f", v)
        fun esc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

        primitives.forEach { p ->
            when (p) {
                is SymbolPrimitive.Line -> {
                    val (x1, y1) = transformPoint(p.x1, p.y1, cx, cy, radius, cosR, sinR)
                    val (x2, y2) = transformPoint(p.x2, p.y2, cx, cy, radius, cosR, sinR)
                    sb.append(
                        """<line x1="${fmt(x1)}" y1="${fmt(y1)}" x2="${fmt(x2)}" y2="${fmt(y2)}" stroke="$hexColor" stroke-width="${fmt(baseStroke * p.strokeScale)}" stroke-linecap="round"/>"""
                    ).append('\n')
                }

                is SymbolPrimitive.Circle -> {
                    val (px, py) = transformPoint(p.cx, p.cy, cx, cy, radius, cosR, sinR)
                    val r = p.r * radius
                    if (p.filled) {
                        sb.append("""<circle cx="${fmt(px)}" cy="${fmt(py)}" r="${fmt(r)}" fill="$hexColor"/>""").append('\n')
                    } else {
                        sb.append("""<circle cx="${fmt(px)}" cy="${fmt(py)}" r="${fmt(r)}" fill="none" stroke="$hexColor" stroke-width="${fmt(baseStroke * p.strokeScale)}"/>""").append('\n')
                    }
                }

                is SymbolPrimitive.Arc -> {
                    val (px, py) = transformPoint(p.cx, p.cy, cx, cy, radius, cosR, sinR)
                    val r = p.r * radius
                    val startRad = (p.startAngleDeg + rotationDeg) * PI / 180.0
                    val endRad = (p.startAngleDeg + p.sweepAngleDeg + rotationDeg) * PI / 180.0
                    val sx = px + (cos(startRad) * r).toFloat()
                    val sy = py + (sin(startRad) * r).toFloat()
                    val ex = px + (cos(endRad) * r).toFloat()
                    val ey = py + (sin(endRad) * r).toFloat()
                    val largeArc = if (kotlin.math.abs(p.sweepAngleDeg) > 180f) 1 else 0
                    val sweepFlag = if (p.sweepAngleDeg >= 0f) 1 else 0
                    if (p.filled) {
                        val d = "M ${fmt(px)} ${fmt(py)} L ${fmt(sx)} ${fmt(sy)} A ${fmt(r)} ${fmt(r)} 0 $largeArc $sweepFlag ${fmt(ex)} ${fmt(ey)} Z"
                        sb.append("""<path d="$d" fill="$hexColor"/>""").append('\n')
                    } else {
                        val d = "M ${fmt(sx)} ${fmt(sy)} A ${fmt(r)} ${fmt(r)} 0 $largeArc $sweepFlag ${fmt(ex)} ${fmt(ey)}"
                        sb.append("""<path d="$d" fill="none" stroke="$hexColor" stroke-width="${fmt(baseStroke * p.strokeScale)}" stroke-linecap="round"/>""").append('\n')
                    }
                }

                is SymbolPrimitive.Rect -> {
                    val pts = listOf(
                        transformPoint(p.left, p.top, cx, cy, radius, cosR, sinR),
                        transformPoint(p.right, p.top, cx, cy, radius, cosR, sinR),
                        transformPoint(p.right, p.bottom, cx, cy, radius, cosR, sinR),
                        transformPoint(p.left, p.bottom, cx, cy, radius, cosR, sinR)
                    ).joinToString(" ") { "${fmt(it.first)},${fmt(it.second)}" }
                    if (p.filled) {
                        sb.append("""<polygon points="$pts" fill="$hexColor"/>""").append('\n')
                    } else {
                        sb.append("""<polygon points="$pts" fill="none" stroke="$hexColor" stroke-width="${fmt(baseStroke * p.strokeScale)}" stroke-linejoin="round"/>""").append('\n')
                    }
                }

                is SymbolPrimitive.Polygon -> {
                    if (p.points.size >= 2) {
                        val pts = p.points.map {
                            transformPoint(it.first, it.second, cx, cy, radius, cosR, sinR)
                        }.joinToString(" ") { "${fmt(it.first)},${fmt(it.second)}" }
                        val tag = if (p.closed) "polygon" else "polyline"
                        if (p.filled && p.closed) {
                            sb.append("""<$tag points="$pts" fill="$hexColor"/>""").append('\n')
                        } else {
                            sb.append("""<$tag points="$pts" fill="none" stroke="$hexColor" stroke-width="${fmt(baseStroke * p.strokeScale)}" stroke-linecap="round" stroke-linejoin="round"/>""").append('\n')
                        }
                    }
                }

                is SymbolPrimitive.Text -> {
                    val (tx, ty) = if (p.x == 0f && p.y == 0f) {
                        Pair(cx, cy)
                    } else {
                        transformPoint(p.x, p.y, cx, cy, radius, cosR, sinR)
                    }
                    val fontSize = (radius * p.sizeFactor).coerceAtLeast(5.5f)
                    val anchor = when (p.anchor) {
                        TextAnchor.CENTER -> "middle"
                        TextAnchor.LEFT -> "start"
                        TextAnchor.RIGHT -> "end"
                    }
                    val weight = if (p.bold) "bold" else "normal"
                    val opacity = if (p.isSubtle) "0.85" else "1"
                    sb.append(
                        """<text x="${fmt(tx)}" y="${fmt(ty)}" fill="$hexColor" fill-opacity="$opacity" font-family="sans-serif" font-size="${fmt(fontSize)}" font-weight="$weight" text-anchor="$anchor" dominant-baseline="central">${esc(p.text)}</text>"""
                    ).append('\n')
                }
            }
        }
        return sb.toString()
    }
}
