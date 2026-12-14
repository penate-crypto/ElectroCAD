package com.example.domain

import java.util.Locale
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tan

enum class VoltageUnit(val symbol: String, val toBaseVolts: Double) {
    V("V", 1.0),
    KV("kV", 1000.0)
}

enum class CurrentUnit(val symbol: String, val toBaseAmps: Double) {
    MA("mA", 0.001),
    A("A", 1.0)
}

enum class ResistanceUnit(val symbol: String, val toBaseOhms: Double) {
    OHM("Ω", 1.0),
    KOHM("kΩ", 1000.0)
}

enum class PowerUnit(val symbol: String, val toBaseWatts: Double) {
    W("W", 1.0),
    KW("kW", 1000.0)
}

enum class CalculatorTool(
    val id: String,
    val title: String,
    val subtitle: String,
    val formulaBadge: String
) {
    OHM("ohm", "Ley de Ohm", "Calcula tensión, corriente o resistencia con 2 datos", "V = I · R"),
    DC_POWER("dc_power", "Potencia DC", "Calcula P, V, I y R en corriente continua", "P = V · I"),
    AC_SINGLE("ac_single", "Potencia AC Monofásica", "Potencia activa (W), aparente (VA) y reactiva (VAR)", "P = V·I·FP"),
    AC_THREE("ac_three", "Potencia AC Trifásica", "Potencia trifásica con factor √3", "P = √3·VL·I·FP"),
    HP_WATTS("hp_watts", "HP ↔ Watts / CV", "Convierte HP, CV, W y kW con opción de eficiencia", "1 HP = 745.7 W"),
    MOTOR_CURRENT("motor_current", "Corriente de Motor", "Corriente nominal monofásica o trifásica", "I = HP·745.7/(V·η·FP)"),
    POWER_FACTOR("power_factor", "Factor de Potencia", "Calcula FP y ángulo φ desde P/S, P/Q o V/I/P", "FP = P / S"),
    PF_CORRECTION("pf_correction", "Corrección del FP", "Banco de capacitores en kVAR y capacitancia (µF)", "Qc = P·(tanφ₁−tanφ₂)"),
    KW_KVA_AMPS("kw_kva_amps", "kW ↔ kVA ↔ Amperios", "Conversión rápida entre kW, kVA y corriente", "kVA = kW / FP"),
    VOLTAGE_DROP("voltage_drop", "Caída de Tensión", "Caída ΔV y porcentaje según calibre y longitud", "ΔV = k·L·I·R/1000"),
    WIRE_GAUGE("wire_gauge", "Calibre de Conductor", "Ampacidad cobre THHN 75 °C con factor 125 %", "THHN Cu 75 °C"),
    BREAKER_SIZE("breaker_size", "Capacidad del Breaker", "Protección comercial recomendada (× 1.25)", "Ibrk ≥ 1.25·I"),
    ENERGY_COST("energy_cost", "Consumo y Costo", "Energía en kWh y costo diario, mensual y anual", "kWh = W·h / 1000"),
    RESISTORS("resistors", "Resistencias Serie / Paralelo", "Resistencia equivalente de una lista dinámica", "RT = ΣR | 1/Σ(1/R)"),
    LIGHTING_LUMENS("lighting_lumens", "Iluminación (Lúmenes)", "Número de luminarias según lux y área", "N = E·A / (Φ·CU·FM)");

    companion object {
        fun fromId(id: String?): CalculatorTool = entries.firstOrNull { it.id == id } ?: OHM
    }
}

data class FormulaValue(
    val label: String,
    val value: String,
    val highlight: Boolean = false
)

sealed class FormulaOutcome {
    data class Success(
        val formula: String,
        val steps: List<String>,
        val results: List<FormulaValue>,
        val statusNote: String? = null,
        val isWarning: Boolean = false,
        val copyText: String
    ) : FormulaOutcome()

    data class Error(val message: String) : FormulaOutcome()
}

data class ConductorSpec(
    val awg: String,
    val ampacity75C: Double,
    val maxBreakerAmps: Int?, // NEC 240.4(D) small conductor limit (14->15A, 12->20A, 10->30A)
    val resistanceOhmPerKm: Double // Copper at 75°C approximate AC/DC ohm/km
)

/**
 * Pure Kotlin electrical engineering formulas engine with zero Android dependencies.
 */
object ElectricalFormulas {
    const val WATTS_PER_HP = 745.7
    const val WATTS_PER_CV = 735.5
    val SQRT_3: Double = sqrt(3.0)

    val copperThhn75C: List<ConductorSpec> = listOf(
        ConductorSpec("14 AWG", 20.0, 15, 10.1),
        ConductorSpec("12 AWG", 25.0, 20, 6.36),
        ConductorSpec("10 AWG", 35.0, 30, 4.00),
        ConductorSpec("8 AWG", 50.0, null, 2.52),
        ConductorSpec("6 AWG", 65.0, null, 1.59),
        ConductorSpec("4 AWG", 85.0, null, 1.00),
        ConductorSpec("3 AWG", 100.0, null, 0.793),
        ConductorSpec("2 AWG", 115.0, null, 0.629),
        ConductorSpec("1 AWG", 130.0, null, 0.499),
        ConductorSpec("1/0 AWG", 150.0, null, 0.396),
        ConductorSpec("2/0 AWG", 175.0, null, 0.314),
        ConductorSpec("3/0 AWG", 200.0, null, 0.249),
        ConductorSpec("4/0 AWG", 230.0, null, 0.197)
    )

    val standardBreakerSizes: List<Int> = listOf(
        15, 20, 25, 30, 35, 40, 45, 50, 60, 70, 80, 90, 100,
        110, 125, 150, 175, 200, 225, 250, 300, 350, 400
    )

    fun fmt(value: Double, decimals: Int = 2): String =
        String.format(Locale.US, "%.${decimals}f", value)

    // 1. Ley de Ohm
    fun calculateOhm(
        voltageV: Double?,
        currentA: Double?,
        resistanceOhm: Double?
    ): FormulaOutcome {
        val provided = listOf(voltageV, currentA, resistanceOhm).count { it != null }
        if (provided < 2) return FormulaOutcome.Error("Ingresa exactamente 2 valores para calcular el tercero.")
        if (provided > 2) return FormulaOutcome.Error("Deja vacío el campo que deseas calcular (solo 2 datos).")

        if ((voltageV != null && voltageV < 0) || (currentA != null && currentA < 0) || (resistanceOhm != null && resistanceOhm < 0)) {
            return FormulaOutcome.Error("Los valores no pueden ser negativos.")
        }

        return when {
            voltageV == null -> {
                val i = currentA!!
                val r = resistanceOhm!!
                val v = i * r
                val copy = "Ley de Ohm: V = ${fmt(v)} V (I = ${fmt(i, 3)} A, R = ${fmt(r, 3)} Ω)"
                FormulaOutcome.Success(
                    formula = "V = I · R",
                    steps = listOf(
                        "V = ${fmt(i, 3)} A × ${fmt(r, 3)} Ω",
                        "V = ${fmt(v, 3)} V"
                    ),
                    results = listOf(
                        FormulaValue("Tensión (V)", "${fmt(v, 3)} V", highlight = true),
                        FormulaValue("En kilovoltios", "${fmt(v / 1000.0, 4)} kV"),
                        FormulaValue("Potencia asociada", "${fmt(v * i, 2)} W")
                    ),
                    copyText = copy
                )
            }
            currentA == null -> {
                val v = voltageV
                val r = resistanceOhm!!
                if (r == 0.0) return FormulaOutcome.Error("La resistencia no puede ser cero (división entre cero).")
                val i = v / r
                val copy = "Ley de Ohm: I = ${fmt(i, 3)} A (V = ${fmt(v)} V, R = ${fmt(r)} Ω)"
                FormulaOutcome.Success(
                    formula = "I = V / R",
                    steps = listOf(
                        "I = ${fmt(v, 3)} V / ${fmt(r, 3)} Ω",
                        "I = ${fmt(i, 4)} A"
                    ),
                    results = listOf(
                        FormulaValue("Corriente (I)", "${fmt(i, 3)} A", highlight = true),
                        FormulaValue("En miliamperios", "${fmt(i * 1000.0, 1)} mA"),
                        FormulaValue("Potencia asociada", "${fmt(v * i, 2)} W")
                    ),
                    copyText = copy
                )
            }
            else -> {
                val v = voltageV
                val i = currentA
                if (i == 0.0) return FormulaOutcome.Error("La corriente no puede ser cero (división entre cero).")
                val r = v / i
                val copy = "Ley de Ohm: R = ${fmt(r, 3)} Ω (V = ${fmt(v)} V, I = ${fmt(i, 3)} A)"
                FormulaOutcome.Success(
                    formula = "R = V / I",
                    steps = listOf(
                        "R = ${fmt(v, 3)} V / ${fmt(i, 3)} A",
                        "R = ${fmt(r, 3)} Ω"
                    ),
                    results = listOf(
                        FormulaValue("Resistencia (R)", "${fmt(r, 3)} Ω", highlight = true),
                        FormulaValue("En kilo-ohmios", "${fmt(r / 1000.0, 4)} kΩ"),
                        FormulaValue("Potencia asociada", "${fmt(v * i, 2)} W")
                    ),
                    copyText = copy
                )
            }
        }
    }

    // 2. Potencia DC
    fun calculateDcPower(
        powerW: Double?,
        voltageV: Double?,
        currentA: Double?,
        resistanceOhm: Double?
    ): FormulaOutcome {
        val list = listOf(powerW, voltageV, currentA, resistanceOhm)
        if (list.count { it != null } != 2) {
            return FormulaOutcome.Error("Ingresa exactamente 2 magnitudes para calcular las otras 2.")
        }
        if (list.any { it != null && it < 0 }) {
            return FormulaOutcome.Error("Los valores no pueden ser negativos.")
        }

        val p: Double
        val v: Double
        val i: Double
        val r: Double
        val formula: String
        val steps: List<String>

        when {
            voltageV != null && currentA != null -> {
                v = voltageV; i = currentA
                if (i == 0.0) return FormulaOutcome.Error("La corriente debe ser mayor que cero para hallar R.")
                p = v * i
                r = v / i
                formula = "P = V · I  |  R = V / I"
                steps = listOf(
                    "P = ${fmt(v)} V × ${fmt(i, 3)} A = ${fmt(p)} W",
                    "R = ${fmt(v)} V / ${fmt(i, 3)} A = ${fmt(r, 3)} Ω"
                )
            }
            currentA != null && resistanceOhm != null -> {
                i = currentA; r = resistanceOhm
                v = i * r
                p = i * i * r
                formula = "P = I² · R  |  V = I · R"
                steps = listOf(
                    "P = (${fmt(i, 3)} A)² × ${fmt(r, 3)} Ω = ${fmt(p)} W",
                    "V = ${fmt(i, 3)} A × ${fmt(r, 3)} Ω = ${fmt(v)} V"
                )
            }
            voltageV != null && resistanceOhm != null -> {
                v = voltageV; r = resistanceOhm
                if (r == 0.0) return FormulaOutcome.Error("La resistencia no puede ser cero.")
                p = (v * v) / r
                i = v / r
                formula = "P = V² / R  |  I = V / R"
                steps = listOf(
                    "P = (${fmt(v)} V)² / ${fmt(r, 3)} Ω = ${fmt(p)} W",
                    "I = ${fmt(v)} V / ${fmt(r, 3)} Ω = ${fmt(i, 3)} A"
                )
            }
            powerW != null && voltageV != null -> {
                p = powerW; v = voltageV
                if (v == 0.0) return FormulaOutcome.Error("La tensión no puede ser cero.")
                i = p / v
                if (i == 0.0) return FormulaOutcome.Error("La potencia debe ser mayor que cero para calcular R.")
                r = (v * v) / p
                formula = "I = P / V  |  R = V² / P"
                steps = listOf(
                    "I = ${fmt(p)} W / ${fmt(v)} V = ${fmt(i, 3)} A",
                    "R = (${fmt(v)} V)² / ${fmt(p)} W = ${fmt(r, 3)} Ω"
                )
            }
            powerW != null && currentA != null -> {
                p = powerW; i = currentA
                if (i == 0.0) return FormulaOutcome.Error("La corriente no puede ser cero.")
                v = p / i
                r = p / (i * i)
                formula = "V = P / I  |  R = P / I²"
                steps = listOf(
                    "V = ${fmt(p)} W / ${fmt(i, 3)} A = ${fmt(v)} V",
                    "R = ${fmt(p)} W / (${fmt(i, 3)} A)² = ${fmt(r, 3)} Ω"
                )
            }
            else -> {
                p = powerW!!; r = resistanceOhm!!
                if (r == 0.0) return FormulaOutcome.Error("La resistencia no puede ser cero.")
                v = sqrt(p * r)
                i = sqrt(p / r)
                formula = "V = √(P · R)  |  I = √(P / R)"
                steps = listOf(
                    "V = √(${fmt(p)} W × ${fmt(r, 3)} Ω) = ${fmt(v)} V",
                    "I = √(${fmt(p)} W / ${fmt(r, 3)} Ω) = ${fmt(i, 3)} A"
                )
            }
        }

        return FormulaOutcome.Success(
            formula = formula,
            steps = steps,
            results = listOf(
                FormulaValue("Potencia (P)", "${fmt(p)} W (${fmt(p / 1000.0, 3)} kW)", highlight = true),
                FormulaValue("Tensión (V)", "${fmt(v)} V"),
                FormulaValue("Corriente (I)", "${fmt(i, 3)} A"),
                FormulaValue("Resistencia (R)", "${fmt(r, 3)} Ω")
            ),
            copyText = "Potencia DC: P=${fmt(p)} W, V=${fmt(v)} V, I=${fmt(i, 3)} A, R=${fmt(r, 3)} Ω"
        )
    }

    // 3. Potencia AC monofásica
    fun calculateAcSinglePhase(voltageV: Double, currentA: Double, powerFactor: Double): FormulaOutcome {
        if (voltageV <= 0 || currentA < 0) return FormulaOutcome.Error("Tensión debe ser > 0 y corriente ≥ 0.")
        if (powerFactor <= 0 || powerFactor > 1.0) return FormulaOutcome.Error("El factor de potencia debe estar entre 0.01 y 1.0.")
        val s = voltageV * currentA
        val p = s * powerFactor
        val q = sqrt(max(0.0, s * s - p * p))
        return FormulaOutcome.Success(
            formula = "P = V·I·FP  |  S = V·I  |  Q = √(S² − P²)",
            steps = listOf(
                "S = ${fmt(voltageV)} V × ${fmt(currentA, 3)} A = ${fmt(s)} VA",
                "P = ${fmt(voltageV)} V × ${fmt(currentA, 3)} A × ${fmt(powerFactor, 2)} = ${fmt(p)} W",
                "Q = √(${fmt(s)}² − ${fmt(p)}²) = ${fmt(q)} VAR"
            ),
            results = listOf(
                FormulaValue("Potencia Activa (P)", "${fmt(p)} W (${fmt(p / 1000.0, 3)} kW)", highlight = true),
                FormulaValue("Potencia Aparente (S)", "${fmt(s)} VA (${fmt(s / 1000.0, 3)} kVA)"),
                FormulaValue("Potencia Reactiva (Q)", "${fmt(q)} VAR (${fmt(q / 1000.0, 3)} kVAR)")
            ),
            copyText = "Potencia AC 1Φ: P=${fmt(p)} W, S=${fmt(s)} VA, Q=${fmt(q)} VAR"
        )
    }

    // 4. Potencia AC trifásica
    fun calculateAcThreePhase(lineVoltageV: Double, currentA: Double, powerFactor: Double): FormulaOutcome {
        if (lineVoltageV <= 0 || currentA < 0) return FormulaOutcome.Error("Tensión de línea debe ser > 0 y corriente ≥ 0.")
        if (powerFactor <= 0 || powerFactor > 1.0) return FormulaOutcome.Error("El factor de potencia debe estar entre 0.01 y 1.0.")
        val s = SQRT_3 * lineVoltageV * currentA
        val p = s * powerFactor
        val q = sqrt(max(0.0, s * s - p * p))
        return FormulaOutcome.Success(
            formula = "P = √3·VL·I·FP  |  S = √3·VL·I  |  Q = √(S² − P²)",
            steps = listOf(
                "S = 1.732 × ${fmt(lineVoltageV)} V × ${fmt(currentA, 3)} A = ${fmt(s)} VA",
                "P = ${fmt(s)} VA × ${fmt(powerFactor, 2)} = ${fmt(p)} W",
                "Q = √(${fmt(s)}² − ${fmt(p)}²) = ${fmt(q)} VAR"
            ),
            results = listOf(
                FormulaValue("Potencia Activa (P)", "${fmt(p)} W (${fmt(p / 1000.0, 3)} kW)", highlight = true),
                FormulaValue("Potencia Aparente (S)", "${fmt(s)} VA (${fmt(s / 1000.0, 3)} kVA)"),
                FormulaValue("Potencia Reactiva (Q)", "${fmt(q)} VAR (${fmt(q / 1000.0, 3)} kVAR)")
            ),
            copyText = "Potencia AC 3Φ: P=${fmt(p)} W, S=${fmt(s)} VA, Q=${fmt(q)} VAR"
        )
    }

    // 5. HP <-> Watts / CV
    fun calculateHpWatts(
        value: Double,
        inputMode: String, // "HP", "W", "KW", "CV"
        motorMode: Boolean = false,
        efficiency: Double = 0.85
    ): FormulaOutcome {
        if (value < 0) return FormulaOutcome.Error("El valor de potencia no puede ser negativo.")
        if (motorMode && (efficiency <= 0 || efficiency > 1.0)) {
            return FormulaOutcome.Error("La eficiencia η debe estar entre 0.01 y 1.0 (ej. 0.85).")
        }

        val wattsMech = when (inputMode.uppercase()) {
            "HP" -> value * WATTS_PER_HP
            "KW" -> value * 1000.0
            "CV" -> value * WATTS_PER_CV
            else -> value
        }
        val hp = wattsMech / WATTS_PER_HP
        val kw = wattsMech / 1000.0
        val cv = wattsMech / WATTS_PER_CV
        val electricalInputW = if (motorMode) wattsMech / efficiency else wattsMech

        val steps = mutableListOf(
            "P(W) = ${fmt(hp, 3)} HP × 745.7 = ${fmt(wattsMech, 2)} W",
            "P(kW) = ${fmt(wattsMech, 2)} / 1000 = ${fmt(kw, 4)} kW",
            "P(CV) = ${fmt(wattsMech, 2)} / 735.5 = ${fmt(cv, 3)} CV"
        )
        val results = mutableListOf(
            FormulaValue("Watts (W)", "${fmt(wattsMech, 2)} W", highlight = !motorMode),
            FormulaValue("Kilowatts (kW)", "${fmt(kw, 4)} kW"),
            FormulaValue("Caballos de fuerza (HP)", "${fmt(hp, 3)} HP"),
            FormulaValue("Caballos de vapor (CV)", "${fmt(cv, 3)} CV")
        )
        if (motorMode) {
            steps += "P_entrada = ${fmt(wattsMech, 2)} W / ${fmt(efficiency, 2)} = ${fmt(electricalInputW, 2)} W"
            results.add(0, FormulaValue("Potencia eléctrica entrada", "${fmt(electricalInputW, 2)} W (${fmt(electricalInputW / 1000.0, 3)} kW)", highlight = true))
        }

        return FormulaOutcome.Success(
            formula = if (motorMode) "P_in = HP · 745.7 / η" else "1 HP = 745.7 W  |  1 CV = 735.5 W",
            steps = steps,
            results = results,
            copyText = "Conversión: ${fmt(hp, 3)} HP = ${fmt(wattsMech, 2)} W = ${fmt(kw, 3)} kW = ${fmt(cv, 3)} CV"
        )
    }

    // 6. Corriente de motor
    fun calculateMotorCurrent(
        hp: Double,
        voltageV: Double,
        efficiency: Double,
        powerFactor: Double,
        threePhase: Boolean
    ): FormulaOutcome {
        if (hp <= 0) return FormulaOutcome.Error("La potencia en HP debe ser mayor que cero.")
        if (voltageV <= 0) return FormulaOutcome.Error("La tensión debe ser mayor que cero.")
        if (efficiency <= 0 || efficiency > 1.0) return FormulaOutcome.Error("La eficiencia η debe estar entre 0.01 y 1.0.")
        if (powerFactor <= 0 || powerFactor > 1.0) return FormulaOutcome.Error("El factor de potencia debe estar entre 0.01 y 1.0.")

        val numerator = hp * WATTS_PER_HP
        val denom = (if (threePhase) SQRT_3 else 1.0) * voltageV * efficiency * powerFactor
        val currentA = numerator / denom
        val pInW = numerator / efficiency

        return FormulaOutcome.Success(
            formula = if (threePhase) "I = HP·745.7 / (√3·V·η·FP)" else "I = HP·745.7 / (V·η·FP)",
            steps = listOf(
                "Numerador = ${fmt(hp)} × 745.7 = ${fmt(numerator)} W",
                if (threePhase) {
                    "Denominador = 1.732 × ${fmt(voltageV)} × ${fmt(efficiency, 2)} × ${fmt(powerFactor, 2)} = ${fmt(denom)}"
                } else {
                    "Denominador = ${fmt(voltageV)} × ${fmt(efficiency, 2)} × ${fmt(powerFactor, 2)} = ${fmt(denom)}"
                },
                "I = ${fmt(numerator)} / ${fmt(denom)} = ${fmt(currentA, 2)} A"
            ),
            results = listOf(
                FormulaValue("Corriente nominal (I)", "${fmt(currentA, 2)} A", highlight = true),
                FormulaValue("Corriente diseño (125 %)", "${fmt(currentA * 1.25, 2)} A"),
                FormulaValue("Potencia eléctrica entrada", "${fmt(pInW, 1)} W")
            ),
            copyText = "Corriente motor (${if (threePhase) "3Φ" else "1Φ"}): I=${fmt(currentA, 2)} A"
        )
    }

    // 7. Factor de potencia
    fun calculatePowerFactor(
        mode: String, // "PS", "PQ", "VIP"
        pWatts: Double,
        sVa: Double? = null,
        qVar: Double? = null,
        voltageV: Double? = null,
        currentA: Double? = null
    ): FormulaOutcome {
        if (pWatts < 0) return FormulaOutcome.Error("La potencia activa P no puede ser negativa.")
        val fp: Double
        val sCalc: Double
        val formula: String
        val steps: List<String>

        when (mode.uppercase()) {
            "PS" -> {
                val s = sVa ?: return FormulaOutcome.Error("Ingresa la potencia aparente S.")
                if (s <= 0) return FormulaOutcome.Error("La potencia aparente S debe ser mayor que cero.")
                if (pWatts > s) return FormulaOutcome.Error("La potencia activa P no puede ser mayor que S.")
                sCalc = s
                fp = pWatts / s
                formula = "FP = P / S = cos φ"
                steps = listOf(
                    "FP = ${fmt(pWatts)} / ${fmt(s)} = ${fmt(fp, 4)}",
                    "φ = arccos(${fmt(fp, 4)}) = ${fmt(Math.toDegrees(acos(fp.coerceIn(-1.0, 1.0))), 2)}°"
                )
            }
            "PQ" -> {
                val q = qVar ?: return FormulaOutcome.Error("Ingresa la potencia reactiva Q.")
                sCalc = sqrt(pWatts * pWatts + q * q)
                if (sCalc <= 0) return FormulaOutcome.Error("P y Q no pueden ser ambos cero.")
                fp = pWatts / sCalc
                formula = "FP = P / √(P² + Q²)"
                steps = listOf(
                    "S = √(${fmt(pWatts)}² + ${fmt(q)}²) = ${fmt(sCalc, 2)}",
                    "FP = ${fmt(pWatts)} / ${fmt(sCalc, 2)} = ${fmt(fp, 4)}"
                )
            }
            else -> {
                val v = voltageV ?: return FormulaOutcome.Error("Ingresa la tensión V.")
                val i = currentA ?: return FormulaOutcome.Error("Ingresa la corriente I.")
                if (v <= 0 || i <= 0) return FormulaOutcome.Error("Tensión y corriente deben ser mayores que cero.")
                sCalc = v * i
                if (pWatts > sCalc) return FormulaOutcome.Error("P no puede superar V × I (${fmt(sCalc)} VA).")
                fp = pWatts / sCalc
                formula = "FP = P / (V · I)"
                steps = listOf(
                    "S = ${fmt(v)} V × ${fmt(i, 3)} A = ${fmt(sCalc, 2)} VA",
                    "FP = ${fmt(pWatts)} W / ${fmt(sCalc, 2)} VA = ${fmt(fp, 4)}"
                )
            }
        }

        val angleDeg = Math.toDegrees(acos(fp.coerceIn(-1.0, 1.0)))
        val isGood = fp >= 0.90
        return FormulaOutcome.Success(
            formula = formula,
            steps = steps,
            results = listOf(
                FormulaValue("Factor de potencia (FP)", fmt(fp, 3), highlight = true),
                FormulaValue("Ángulo de fase (φ)", "${fmt(angleDeg, 2)}°"),
                FormulaValue("Potencia aparente (S)", "${fmt(sCalc, 2)} VA")
            ),
            statusNote = if (isGood) "Factor de potencia BUENO (≥ 0.90)" else "Factor de potencia BAJO (< 0.90) — requiere corrección",
            isWarning = !isGood,
            copyText = "Factor de potencia: FP=${fmt(fp, 3)}, φ=${fmt(angleDeg, 2)}°"
        )
    }

    // 8. Corrección del factor de potencia
    fun calculatePowerFactorCorrection(
        powerKw: Double,
        currentFp: Double,
        targetFp: Double,
        voltageV: Double,
        frequencyHz: Double = 60.0
    ): FormulaOutcome {
        if (powerKw <= 0) return FormulaOutcome.Error("La potencia activa P (kW) debe ser mayor que cero.")
        if (currentFp <= 0 || currentFp > 1.0 || targetFp <= 0 || targetFp > 1.0) {
            return FormulaOutcome.Error("Los factores de potencia deben estar entre 0.01 y 1.0.")
        }
        if (targetFp <= currentFp) {
            return FormulaOutcome.Error("El FP objetivo debe ser mayor que el FP actual.")
        }
        if (voltageV <= 0 || frequencyHz <= 0) {
            return FormulaOutcome.Error("La tensión y la frecuencia deben ser mayores que cero.")
        }

        val phi1 = acos(currentFp)
        val phi2 = acos(targetFp)
        val tan1 = tan(phi1)
        val tan2 = tan(phi2)
        val qcKvar = powerKw * (tan1 - tan2)
        val qcVar = qcKvar * 1000.0
        val capacitanceFarads = qcVar / (2.0 * PI * frequencyHz * voltageV * voltageV)
        val capacitanceMicroF = capacitanceFarads * 1_000_000.0

        return FormulaOutcome.Success(
            formula = "Qc = P·(tan φ₁ − tan φ₂)  |  C = Qc / (2π·f·V²)",
            steps = listOf(
                "tan(φ₁) = ${fmt(tan1, 4)},  tan(φ₂) = ${fmt(tan2, 4)}",
                "Qc = ${fmt(powerKw)} kW × (${fmt(tan1, 4)} − ${fmt(tan2, 4)}) = ${fmt(qcKvar, 3)} kVAR",
                "C = ${fmt(qcVar, 1)} VAR / (2π × ${fmt(frequencyHz, 1)} Hz × ${fmt(voltageV)}²) = ${fmt(capacitanceMicroF, 2)} µF"
            ),
            results = listOf(
                FormulaValue("Banco requerido (Qc)", "${fmt(qcKvar, 3)} kVAR", highlight = true),
                FormulaValue("Capacitancia (C)", "${fmt(capacitanceMicroF, 2)} µF"),
                FormulaValue("Frecuencia", "${fmt(frequencyHz, 1)} Hz")
            ),
            copyText = "Corrección FP (${fmt(currentFp, 2)} → ${fmt(targetFp, 2)}): Qc=${fmt(qcKvar, 3)} kVAR, C=${fmt(capacitanceMicroF, 2)} µF"
        )
    }

    // 9. kW <-> kVA <-> Amperios
    fun calculateKwKvaAmps(
        inputMode: String, // "KW", "KVA", "AMPS"
        value: Double,
        voltageV: Double,
        powerFactor: Double,
        threePhase: Boolean
    ): FormulaOutcome {
        if (value < 0) return FormulaOutcome.Error("El valor ingresado no puede ser negativo.")
        if (voltageV <= 0) return FormulaOutcome.Error("La tensión debe ser mayor que cero.")
        if (powerFactor <= 0 || powerFactor > 1.0) return FormulaOutcome.Error("El factor de potencia debe estar entre 0.01 y 1.0.")

        val factor = if (threePhase) SQRT_3 else 1.0
        val kw: Double
        val kva: Double
        val amps: Double

        when (inputMode.uppercase()) {
            "KW" -> {
                kw = value
                kva = kw / powerFactor
                amps = (kva * 1000.0) / (factor * voltageV)
            }
            "KVA" -> {
                kva = value
                kw = kva * powerFactor
                amps = (kva * 1000.0) / (factor * voltageV)
            }
            else -> {
                amps = value
                kva = (factor * voltageV * amps) / 1000.0
                kw = kva * powerFactor
            }
        }

        return FormulaOutcome.Success(
            formula = if (threePhase) "kVA = kW / FP  |  I = kVA·1000 / (√3·V)" else "kVA = kW / FP  |  I = kVA·1000 / V",
            steps = listOf(
                "kVA = ${fmt(kw, 3)} / ${fmt(powerFactor, 2)} = ${fmt(kva, 3)} kVA",
                "I = ${fmt(kva, 3)} × 1000 / (${if (threePhase) "1.732 × " else ""}${fmt(voltageV)}) = ${fmt(amps, 2)} A"
            ),
            results = listOf(
                FormulaValue("Potencia Activa", "${fmt(kw, 3)} kW", highlight = inputMode != "KW"),
                FormulaValue("Potencia Aparente", "${fmt(kva, 3)} kVA", highlight = inputMode != "KVA"),
                FormulaValue("Corriente", "${fmt(amps, 2)} A", highlight = inputMode != "AMPS")
            ),
            copyText = "${if (threePhase) "3Φ" else "1Φ"}: ${fmt(kw, 3)} kW = ${fmt(kva, 3)} kVA = ${fmt(amps, 2)} A"
        )
    }

    // 10. Caída de tensión
    fun calculateVoltageDrop(
        lengthMeters: Double,
        currentA: Double,
        voltageV: Double,
        awg: String,
        threePhase: Boolean
    ): FormulaOutcome {
        if (lengthMeters <= 0) return FormulaOutcome.Error("La longitud debe ser mayor que cero.")
        if (currentA <= 0) return FormulaOutcome.Error("La corriente debe ser mayor que cero.")
        if (voltageV <= 0) return FormulaOutcome.Error("La tensión debe ser mayor que cero.")
        val conductor = copperThhn75C.firstOrNull { it.awg == awg }
            ?: return FormulaOutcome.Error("Calibre no reconocido: $awg")

        val k = if (threePhase) SQRT_3 else 2.0
        val deltaV = (k * lengthMeters * currentA * conductor.resistanceOhmPerKm) / 1000.0
        val dropPercent = (deltaV / voltageV) * 100.0
        val endVoltage = max(0.0, voltageV - deltaV)

        val (note, warn) = when {
            dropPercent > 5.0 -> "Supera el 5 % (límite total alimentador + derivado). Aumenta el calibre." to true
            dropPercent > 3.0 -> "Supera el 3 % (límite recomendado para circuito derivado)." to true
            else -> "Caída de tensión dentro de norma (≤ 3 %)." to false
        }

        return FormulaOutcome.Success(
            formula = if (threePhase) "ΔV = √3 · L · I · R / 1000" else "ΔV = 2 · L · I · R / 1000",
            steps = listOf(
                "Calibre $awg cobre: R = ${fmt(conductor.resistanceOhmPerKm, 3)} Ω/km",
                "ΔV = ${if (threePhase) "1.732" else "2"} × ${fmt(lengthMeters)} m × ${fmt(currentA, 2)} A × ${fmt(conductor.resistanceOhmPerKm, 3)} / 1000 = ${fmt(deltaV, 3)} V",
                "%ΔV = (${fmt(deltaV, 3)} / ${fmt(voltageV)}) × 100 = ${fmt(dropPercent, 2)} %"
            ),
            results = listOf(
                FormulaValue("Caída de tensión (ΔV)", "${fmt(deltaV, 2)} V", highlight = true),
                FormulaValue("Porcentaje (%ΔV)", "${fmt(dropPercent, 2)} %", highlight = true),
                FormulaValue("Tensión en carga", "${fmt(endVoltage, 2)} V")
            ),
            statusNote = note,
            isWarning = warn,
            copyText = "Caída de tensión ($awg, ${fmt(lengthMeters)}m): ΔV=${fmt(deltaV, 2)} V (${fmt(dropPercent, 2)}%)"
        )
    }

    // 11. Calibre de conductor
    fun calculateWireGauge(
        loadCurrentA: Double,
        continuousLoad: Boolean = true
    ): FormulaOutcome {
        if (loadCurrentA <= 0) return FormulaOutcome.Error("La corriente de carga debe ser mayor que cero.")
        val designCurrent = if (continuousLoad) loadCurrentA * 1.25 else loadCurrentA
        val selected = copperThhn75C.firstOrNull { spec ->
            val effectiveLimit = spec.maxBreakerAmps?.toDouble() ?: spec.ampacity75C
            spec.ampacity75C >= designCurrent && effectiveLimit >= designCurrent
        } ?: return FormulaOutcome.Error("La corriente (${fmt(designCurrent)} A) excede 4/0 AWG (230 A). Usa conductores en paralelo.")

        val protectionNote = selected.maxBreakerAmps?.let {
            "Ampacidad tabla 75 °C: ${fmt(selected.ampacity75C, 0)} A · Protección máx. normativa: ${it} A"
        } ?: "Ampacidad tabla cobre THHN 75 °C: ${fmt(selected.ampacity75C, 0)} A"

        return FormulaOutcome.Success(
            formula = if (continuousLoad) "I_diseño = 1.25 × I_carga  (THHN Cu 75 °C)" else "I_diseño = I_carga  (THHN Cu 75 °C)",
            steps = listOf(
                if (continuousLoad) "I_diseño = 1.25 × ${fmt(loadCurrentA, 2)} A = ${fmt(designCurrent, 2)} A"
                else "I_diseño = ${fmt(loadCurrentA, 2)} A",
                "Calibre seleccionado: ${selected.awg} ($protectionNote)"
            ),
            results = listOf(
                FormulaValue("Calibre recomendado", "${selected.awg} Cobre THHN", highlight = true),
                FormulaValue("Corriente de diseño", "${fmt(designCurrent, 2)} A"),
                FormulaValue("Ampacidad 75 °C", "${fmt(selected.ampacity75C, 0)} A"),
                FormulaValue("Resistencia", "${fmt(selected.resistanceOhmPerKm, 3)} Ω/km")
            ),
            statusNote = protectionNote,
            copyText = "Conductor recomendado para ${fmt(loadCurrentA, 2)} A: ${selected.awg} Cu THHN 75°C"
        )
    }

    // 12. Capacidad del breaker
    fun calculateBreakerSize(
        loadCurrentA: Double,
        continuousLoad: Boolean = true
    ): FormulaOutcome {
        if (loadCurrentA <= 0) return FormulaOutcome.Error("La corriente de carga debe ser mayor que cero.")
        val minBreaker = if (continuousLoad) loadCurrentA * 1.25 else loadCurrentA
        val commercial = standardBreakerSizes.firstOrNull { it >= minBreaker }
            ?: return FormulaOutcome.Error("Corriente requerida (${fmt(minBreaker)} A) supera los 400 A estándar.")

        return FormulaOutcome.Success(
            formula = if (continuousLoad) "I_breaker ≥ 1.25 × I_carga" else "I_breaker ≥ I_carga",
            steps = listOf(
                if (continuousLoad) "I_min = 1.25 × ${fmt(loadCurrentA, 2)} A = ${fmt(minBreaker, 2)} A"
                else "I_min = ${fmt(loadCurrentA, 2)} A",
                "Tamaño comercial inmediato superior = $commercial A"
            ),
            results = listOf(
                FormulaValue("Breaker recomendado", "$commercial A", highlight = true),
                FormulaValue("Corriente mínima calculada", "${fmt(minBreaker, 2)} A")
            ),
            copyText = "Breaker recomendado para ${fmt(loadCurrentA, 2)} A: $commercial A"
        )
    }

    // 13. Consumo y costo de energía
    fun calculateEnergyCost(
        powerWatts: Double,
        hoursPerDay: Double,
        ratePerKwh: Double,
        currencySymbol: String = "$"
    ): FormulaOutcome {
        if (powerWatts < 0 || hoursPerDay < 0 || ratePerKwh < 0) {
            return FormulaOutcome.Error("Los valores no pueden ser negativos.")
        }
        if (hoursPerDay > 24.0) return FormulaOutcome.Error("Las horas por día no pueden superar 24.")

        val kwhDay = (powerWatts * hoursPerDay) / 1000.0
        val kwhMonth = kwhDay * 30.0
        val kwhYear = kwhDay * 365.0
        val costDay = kwhDay * ratePerKwh
        val costMonth = kwhMonth * ratePerKwh
        val costYear = kwhYear * ratePerKwh

        return FormulaOutcome.Success(
            formula = "kWh = (W · horas) / 1000  |  Costo = kWh × tarifa",
            steps = listOf(
                "Consumo diario = (${fmt(powerWatts, 1)} W × ${fmt(hoursPerDay, 2)} h) / 1000 = ${fmt(kwhDay, 3)} kWh/día",
                "Costo diario = ${fmt(kwhDay, 3)} × $currencySymbol${fmt(ratePerKwh, 3)} = $currencySymbol${fmt(costDay, 2)}",
                "Costo mensual (30 d) = $currencySymbol${fmt(costMonth, 2)}  |  Anual (365 d) = $currencySymbol${fmt(costYear, 2)}"
            ),
            results = listOf(
                FormulaValue("Consumo / Costo diario", "${fmt(kwhDay, 2)} kWh · $currencySymbol${fmt(costDay, 2)}"),
                FormulaValue("Consumo / Costo mensual", "${fmt(kwhMonth, 2)} kWh · $currencySymbol${fmt(costMonth, 2)}", highlight = true),
                FormulaValue("Consumo / Costo anual", "${fmt(kwhYear, 2)} kWh · $currencySymbol${fmt(costYear, 2)}")
            ),
            copyText = "Energía: ${fmt(kwhMonth, 2)} kWh/mes ($currencySymbol${fmt(costMonth, 2)}/mes, $currencySymbol${fmt(costYear, 2)}/año)"
        )
    }

    // 14. Resistencias en serie y paralelo
    fun calculateResistors(valuesOhms: List<Double>, inParallel: Boolean): FormulaOutcome {
        if (valuesOhms.isEmpty()) return FormulaOutcome.Error("Agrega al menos una resistencia.")
        if (valuesOhms.any { it <= 0.0 }) return FormulaOutcome.Error("Todas las resistencias deben ser mayores que cero.")

        val total = if (inParallel) {
            1.0 / valuesOhms.sumOf { 1.0 / it }
        } else {
            valuesOhms.sum()
        }
        val listStr = valuesOhms.joinToString(if (inParallel) " || " else " + ") { "${fmt(it, 2)} Ω" }

        return FormulaOutcome.Success(
            formula = if (inParallel) "1/RT = 1/R₁ + 1/R₂ + … + 1/Rₙ" else "RT = R₁ + R₂ + … + Rₙ",
            steps = listOf(
                if (inParallel) "1/RT = " + valuesOhms.joinToString(" + ") { "1/${fmt(it, 2)}" }
                else "RT = $listStr",
                "RT = ${fmt(total, 4)} Ω"
            ),
            results = listOf(
                FormulaValue("Resistencia Total (RT)", "${fmt(total, 3)} Ω", highlight = true),
                FormulaValue("En kilo-ohmios", "${fmt(total / 1000.0, 4)} kΩ"),
                FormulaValue("Cantidad de resistencias", "${valuesOhms.size}")
            ),
            copyText = "Resistencias (${if (inParallel) "Paralelo" else "Serie"}): RT = ${fmt(total, 3)} Ω"
        )
    }

    // 15. Iluminación (método de lúmenes)
    fun calculateLightingLumens(
        targetLux: Double,
        areaM2: Double,
        lumensPerFixture: Double,
        utilizationFactor: Double = 0.70,
        maintenanceFactor: Double = 0.80
    ): FormulaOutcome {
        if (targetLux <= 0 || areaM2 <= 0 || lumensPerFixture <= 0) {
            return FormulaOutcome.Error("Lux, área y lúmenes por luminaria deben ser mayores que cero.")
        }
        if (utilizationFactor <= 0 || utilizationFactor > 1.0 || maintenanceFactor <= 0 || maintenanceFactor > 1.0) {
            return FormulaOutcome.Error("Los factores CU y FM deben estar entre 0.01 y 1.0.")
        }

        val exactN = (targetLux * areaM2) / (lumensPerFixture * utilizationFactor * maintenanceFactor)
        val recommendedN = ceil(exactN).toInt().coerceAtLeast(1)
        val actualLux = (recommendedN * lumensPerFixture * utilizationFactor * maintenanceFactor) / areaM2

        return FormulaOutcome.Success(
            formula = "N = (E · A) / (Φ · CU · FM)",
            steps = listOf(
                "N = (${fmt(targetLux, 0)} lx × ${fmt(areaM2, 2)} m²) / (${fmt(lumensPerFixture, 0)} lm × ${fmt(utilizationFactor, 2)} × ${fmt(maintenanceFactor, 2)})",
                "N = ${fmt(exactN, 2)} → Se redondea a $recommendedN luminarias"
            ),
            results = listOf(
                FormulaValue("Luminarias recomendadas", "$recommendedN unidades", highlight = true),
                FormulaValue("Valor exacto", fmt(exactN, 2)),
                FormulaValue("Iluminancia real estimada", "${fmt(actualLux, 1)} lux")
            ),
            copyText = "Iluminación (${fmt(areaM2, 1)} m², ${fmt(targetLux, 0)} lx): $recommendedN luminarias"
        )
    }
}
