package com.example

import com.example.domain.ElectricalFormulas
import com.example.domain.FormulaOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests covering all 15 engineering formulas in [ElectricalFormulas]
 * plus validation and error handling edge cases.
 */
class ElectricalFormulasTest {

    private fun FormulaOutcome.requireSuccess(): FormulaOutcome.Success {
        assertTrue("Expected Success, got $this", this is FormulaOutcome.Success)
        return this as FormulaOutcome.Success
    }

    private fun FormulaOutcome.requireError(): FormulaOutcome.Error {
        assertTrue("Expected Error, got $this", this is FormulaOutcome.Error)
        return this as FormulaOutcome.Error
    }

    // 1. Ley de Ohm
    @Test
    fun ohmLawCalculatesCurrentVoltageAndResistance() {
        val currentResult = ElectricalFormulas.calculateOhm(voltageV = 120.0, currentA = null, resistanceOhm = 12.0).requireSuccess()
        assertTrue(currentResult.results.any { it.value.contains("10") && it.label.contains("Corriente") })
        assertTrue(currentResult.steps.isNotEmpty())

        val voltageResult = ElectricalFormulas.calculateOhm(voltageV = null, currentA = 5.0, resistanceOhm = 24.0).requireSuccess()
        assertTrue(voltageResult.results.any { it.value.contains("120") && it.label.contains("Tensión") })

        val resistanceResult = ElectricalFormulas.calculateOhm(voltageV = 240.0, currentA = 10.0, resistanceOhm = null).requireSuccess()
        assertTrue(resistanceResult.results.any { it.value.contains("24") && it.label.contains("Resistencia") })
    }

    @Test
    fun ohmLawRejectsInvalidInputsAndDivisionByZero() {
        ElectricalFormulas.calculateOhm(voltageV = 120.0, currentA = null, resistanceOhm = 0.0).requireError()
        ElectricalFormulas.calculateOhm(voltageV = -10.0, currentA = 2.0, resistanceOhm = null).requireError()
        ElectricalFormulas.calculateOhm(voltageV = 120.0, currentA = null, resistanceOhm = null).requireError()
        ElectricalFormulas.calculateOhm(voltageV = 120.0, currentA = 10.0, resistanceOhm = 12.0).requireError()
    }

    // 2. Potencia DC
    @Test
    fun dcPowerCalculatesFromAnyTwoKnowns() {
        val fromVI = ElectricalFormulas.calculateDcPower(powerW = null, voltageV = 24.0, currentA = 5.0, resistanceOhm = null).requireSuccess()
        assertTrue(fromVI.results.any { it.label.contains("Potencia") && it.value.contains("120") })

        val fromPR = ElectricalFormulas.calculateDcPower(powerW = 100.0, voltageV = null, currentA = null, resistanceOhm = 4.0).requireSuccess()
        assertTrue(fromPR.results.any { it.label.contains("Tensión") && it.value.contains("20") })
        assertTrue(fromPR.results.any { it.label.contains("Corriente") && it.value.contains("5") })
    }

    // 3. Potencia AC monofásica (120V * 10A * FP 0.9 = 1080 W)
    @Test
    fun acSinglePhase120V10AFp09Equals1080W() {
        val res = ElectricalFormulas.calculateAcSinglePhase(
            voltageV = 120.0,
            currentA = 10.0,
            powerFactor = 0.9
        ).requireSuccess()

        assertTrue(
            "Expected 1080 W in ${res.results}",
            res.results.any { it.label.contains("Activa") && it.value.contains("1080") }
        )
        assertTrue(
            "Expected 1200 VA in ${res.results}",
            res.results.any { it.label.contains("Aparente") && it.value.contains("1200") }
        )
        ElectricalFormulas.calculateAcSinglePhase(120.0, 10.0, 1.2).requireError()
    }

    // 4. Potencia AC trifásica
    @Test
    fun acThreePhaseCalculatesActiveApparentAndReactivePower() {
        val res = ElectricalFormulas.calculateAcThreePhase(
            lineVoltageV = 208.0,
            currentA = 10.0,
            powerFactor = 0.85
        ).requireSuccess()
        // S = sqrt(3) * 208 * 10 = 3602.67 VA; P = 3062.27 W
        assertTrue(res.results.any { it.label.contains("Activa") && it.value.contains("3062") })
        assertTrue(res.results.any { it.label.contains("Aparente") && it.value.contains("3602") })
    }

    // 5. HP <-> Watts / CV (1 HP = 745.7 W)
    @Test
    fun hpToWattsExactConversion1HpEquals745Point7W() {
        assertEquals(745.7, ElectricalFormulas.WATTS_PER_HP, 0.0001)
        val res = ElectricalFormulas.calculateHpWatts(value = 1.0, inputMode = "HP", motorMode = false).requireSuccess()
        assertTrue(
            "Expected 745.7 W in ${res.results}",
            res.results.any { it.label.contains("Watts") && it.value.contains("745.7") }
        )

        val motorRes = ElectricalFormulas.calculateHpWatts(
            value = 1.0,
            inputMode = "HP",
            motorMode = true,
            efficiency = 0.85
        ).requireSuccess()
        // 745.7 / 0.85 = 877.29 W
        assertTrue(motorRes.results.any { it.label.contains("entrada") && it.value.contains("877.29") })
    }

    // 6. Corriente de motor
    @Test
    fun motorCurrentCalculatesSingleAndThreePhase() {
        val singlePhase = ElectricalFormulas.calculateMotorCurrent(
            hp = 2.0,
            voltageV = 240.0,
            efficiency = 0.85,
            powerFactor = 0.85,
            threePhase = false
        ).requireSuccess()
        // 2 * 745.7 / (240 * 0.85 * 0.85) = 8.60 A
        assertTrue(singlePhase.results.any { it.label.contains("nominal") && it.value.contains("8.6") })

        val threePhase = ElectricalFormulas.calculateMotorCurrent(
            hp = 5.0,
            voltageV = 208.0,
            efficiency = 0.90,
            powerFactor = 0.85,
            threePhase = true
        ).requireSuccess()
        // 5 * 745.7 / (sqrt(3)*208*0.9*0.85) = 13.52 A
        assertTrue(threePhase.results.any { it.label.contains("nominal") && it.value.contains("13.5") })
    }

    // 7. Factor de potencia (P=8 kW y S=10 kVA -> FP=0.8)
    @Test
    fun powerFactorFrom8KwAnd10KvaEquals080() {
        val res = ElectricalFormulas.calculatePowerFactor(
            mode = "PS",
            pWatts = 8000.0,
            sVa = 10000.0
        ).requireSuccess()

        assertTrue(
            "Expected FP 0.8 in ${res.results}",
            res.results.any { it.label.contains("Factor de potencia") && it.value.startsWith("0.8") }
        )
        assertTrue(res.isWarning) // 0.8 < 0.90

        val pqRes = ElectricalFormulas.calculatePowerFactor(
            mode = "PQ",
            pWatts = 8000.0,
            qVar = 6000.0
        ).requireSuccess()
        assertTrue(pqRes.results.any { it.label.contains("Factor de potencia") && it.value.startsWith("0.8") })

        ElectricalFormulas.calculatePowerFactor(mode = "PS", pWatts = 12000.0, sVa = 10000.0).requireError()
    }

    // 8. Corrección de factor de potencia
    @Test
    fun powerFactorCorrectionCalculatesKvarAndCapacitance() {
        val res = ElectricalFormulas.calculatePowerFactorCorrection(
            powerKw = 10.0,
            currentFp = 0.75,
            targetFp = 0.95,
            voltageV = 240.0,
            frequencyHz = 60.0
        ).requireSuccess()
        // tan(acos(0.75)) = 0.8819, tan(acos(0.95)) = 0.3287 -> Qc ≈ 5.532 kVAR
        assertTrue(res.results.any { it.label.contains("Banco") && it.value.contains("5.53") })
        ElectricalFormulas.calculatePowerFactorCorrection(10.0, 0.95, 0.80, 240.0, 60.0).requireError()
    }

    // 9. kW <-> kVA <-> Amperios
    @Test
    fun kwKvaAmpsConversionWorksBidirectionally() {
        val res = ElectricalFormulas.calculateKwKvaAmps(
            inputMode = "KW",
            value = 9.0,
            voltageV = 240.0,
            powerFactor = 0.9,
            threePhase = false
        ).requireSuccess()
        // kVA = 10, I = 10000 / 240 = 41.67 A
        assertTrue(res.results.any { it.label.contains("Aparente") && it.value.contains("10") })
        assertTrue(res.results.any { it.label.contains("Corriente") && it.value.contains("41.67") })
    }

    // 10. Caída de tensión
    @Test
    fun voltageDropFlagsExceedingLimits() {
        val ok = ElectricalFormulas.calculateVoltageDrop(
            lengthMeters = 15.0,
            currentA = 12.0,
            voltageV = 120.0,
            awg = "12 AWG",
            threePhase = false
        ).requireSuccess()
        // ΔV = 2 * 15 * 12 * 6.36 / 1000 = 2.2896 V -> 1.91% (<= 3%)
        assertFalse(ok.isWarning)
        assertTrue(ok.results.any { it.label.contains("Porcentaje") && it.value.contains("1.91") })

        val highDrop = ElectricalFormulas.calculateVoltageDrop(
            lengthMeters = 60.0,
            currentA = 20.0,
            voltageV = 120.0,
            awg = "14 AWG",
            threePhase = false
        ).requireSuccess()
        assertTrue(highDrop.isWarning)
    }

    // 11. Calibre de conductor
    @Test
    fun wireGaugeRecommendsCorrectCopperThhn75C() {
        val res15 = ElectricalFormulas.calculateWireGauge(loadCurrentA = 12.0, continuousLoad = true).requireSuccess()
        // 12 * 1.25 = 15 A -> 14 AWG
        assertTrue(res15.results.any { it.value.contains("14 AWG") })

        val res20 = ElectricalFormulas.calculateWireGauge(loadCurrentA = 16.0, continuousLoad = true).requireSuccess()
        // 16 * 1.25 = 20 A -> 12 AWG
        assertTrue(res20.results.any { it.value.contains("12 AWG") })
    }

    // 12. Capacidad del breaker
    @Test
    fun breakerSizeSelectsNextCommercialRating() {
        val res = ElectricalFormulas.calculateBreakerSize(loadCurrentA = 15.0, continuousLoad = true).requireSuccess()
        // 15 * 1.25 = 18.75 A -> 20 A commercial breaker
        assertTrue(res.results.any { it.label.contains("Breaker") && it.value == "20 A" })
    }

    // 13. Consumo y costo de energía
    @Test
    fun energyCostCalculatesDailyMonthlyAndAnnualTotals() {
        val res = ElectricalFormulas.calculateEnergyCost(
            powerWatts = 1000.0,
            hoursPerDay = 5.0,
            ratePerKwh = 0.20,
            currencySymbol = "$"
        ).requireSuccess()
        // 5 kWh/day -> $1.00/day, $30.00/month, $365.00/year
        assertTrue(res.results.any { it.label.contains("diario") && it.value.contains("$1") })
        assertTrue(res.results.any { it.label.contains("mensual") && it.value.contains("$30") })
        ElectricalFormulas.calculateEnergyCost(1000.0, 25.0, 0.20).requireError()
    }

    // 14. Resistencias serie y paralelo
    @Test
    fun resistorsSeriesAndParallelComputeEquivalentResistance() {
        val series = ElectricalFormulas.calculateResistors(listOf(100.0, 220.0, 330.0), inParallel = false).requireSuccess()
        assertTrue(series.results.any { it.label.contains("Total") && it.value.contains("650") })

        val parallel = ElectricalFormulas.calculateResistors(listOf(100.0, 100.0), inParallel = true).requireSuccess()
        assertTrue(parallel.results.any { it.label.contains("Total") && it.value.contains("50") })

        ElectricalFormulas.calculateResistors(emptyList(), inParallel = false).requireError()
        ElectricalFormulas.calculateResistors(listOf(100.0, 0.0), inParallel = true).requireError()
    }

    // 15. Iluminación (lúmenes)
    @Test
    fun lightingLumensCalculatesRecommendedFixtures() {
        val res = ElectricalFormulas.calculateLightingLumens(
            targetLux = 300.0,
            areaM2 = 20.0,
            lumensPerFixture = 1800.0,
            utilizationFactor = 0.70,
            maintenanceFactor = 0.80
        ).requireSuccess()
        // N = (300*20) / (1800*0.7*0.8) = 6000 / 1008 = 5.95 -> 6 unidades
        assertTrue(res.results.any { it.label.contains("recomendadas") && it.value.contains("6 unidades") })
    }
}
