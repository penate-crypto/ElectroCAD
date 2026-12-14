package com.example

import com.example.data.AppSettings
import com.example.data.CadElement
import com.example.data.SwitchNotationMode
import com.example.ui.cad.ConductorKind
import com.example.ui.cad.ElectricalSymbols
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ElectricalSymbolsTest {

    @Test
    fun allSymbolsHaveValidDefinitionsAndPrimitives() {
        assertTrue("Catalog should contain at least 35 unified electrical symbols", ElectricalSymbols.allSymbols.size >= 35)

        val uniqueTypes = mutableSetOf<String>()
        val configurations = listOf(
            AppSettings(switchNotationMode = SwitchNotationMode.COUNT_BASED, switchWithCircle = false),
            AppSettings(switchNotationMode = SwitchNotationMode.COUNT_BASED, switchWithCircle = true),
            AppSettings(switchNotationMode = SwitchNotationMode.WAYS_BASED, switchWithCircle = false),
            AppSettings(switchNotationMode = SwitchNotationMode.WAYS_BASED, switchWithCircle = true)
        )

        ElectricalSymbols.allSymbols.forEach { spec ->
            assertTrue("Duplicate symbol type: ${spec.type}", uniqueTypes.add(spec.type))
            assertTrue("Symbol name must not be blank for ${spec.type}", spec.name.isNotBlank())
            assertTrue("Symbol description must not be blank for ${spec.type}", spec.description.isNotBlank())

            configurations.forEach { settings ->
                val shortCode = ElectricalSymbols.getShortCode(spec.type, settings.switchNotationMode)
                assertTrue("Short code must not be blank for ${spec.type}", shortCode.isNotBlank())

                val primitives = ElectricalSymbols.buildPrimitives(
                    symbolType = spec.type,
                    settings = settings,
                    controlLetters = if (spec.supportsControlLetter) "a" else "",
                    powerWatts = spec.defaultWatts,
                    mountingHeight = spec.defaultMountingHeight,
                    circuitNumber = "C-1"
                )
                assertTrue(
                    "Symbol ${spec.type} must emit at least one primitive for settings $settings",
                    primitives.isNotEmpty()
                )

                val svg = ElectricalSymbols.toSvgElements(
                    symbolType = spec.type,
                    cx = 100f,
                    cy = 100f,
                    radius = 20f,
                    hexColor = "#22D3EE",
                    rotationDeg = 0f,
                    settings = settings,
                    controlLetters = if (spec.supportsControlLetter) "a" else ""
                )
                assertTrue("SVG output must not be blank for ${spec.type}", svg.isNotBlank())
            }
        }
    }

    @Test
    fun switchNotationModesMatchExpectedStandards() {
        // Mode A: COUNT_BASED (S, S2, S3, S3V, S4V, SD, SP, S WP)
        assertEquals("S", ElectricalSymbols.getSwitchCode("SWITCH_SIMPLE", SwitchNotationMode.COUNT_BASED))
        assertEquals("S2", ElectricalSymbols.getSwitchCode("SWITCH_DOUBLE", SwitchNotationMode.COUNT_BASED))
        assertEquals("S3", ElectricalSymbols.getSwitchCode("SWITCH_TRIPLE", SwitchNotationMode.COUNT_BASED))
        assertEquals("S3V", ElectricalSymbols.getSwitchCode("SWITCH_3WAY", SwitchNotationMode.COUNT_BASED))
        assertEquals("S4V", ElectricalSymbols.getSwitchCode("SWITCH_4WAY", SwitchNotationMode.COUNT_BASED))
        assertEquals("SD", ElectricalSymbols.getSwitchCode("SWITCH_DIMMER", SwitchNotationMode.COUNT_BASED))
        assertEquals("SP", ElectricalSymbols.getSwitchCode("SWITCH_PILOT", SwitchNotationMode.COUNT_BASED))
        assertEquals("S WP", ElectricalSymbols.getSwitchCode("SWITCH_WP", SwitchNotationMode.COUNT_BASED))

        // Mode B: WAYS_BASED (S, 2S, 3S, S3, S4, SD, SP, S WP)
        assertEquals("S", ElectricalSymbols.getSwitchCode("SWITCH_SIMPLE", SwitchNotationMode.WAYS_BASED))
        assertEquals("2S", ElectricalSymbols.getSwitchCode("SWITCH_DOUBLE", SwitchNotationMode.WAYS_BASED))
        assertEquals("3S", ElectricalSymbols.getSwitchCode("SWITCH_TRIPLE", SwitchNotationMode.WAYS_BASED))
        assertEquals("S3", ElectricalSymbols.getSwitchCode("SWITCH_3WAY", SwitchNotationMode.WAYS_BASED))
        assertEquals("S4", ElectricalSymbols.getSwitchCode("SWITCH_4WAY", SwitchNotationMode.WAYS_BASED))
        assertEquals("SD", ElectricalSymbols.getSwitchCode("SWITCH_DIMMER", SwitchNotationMode.WAYS_BASED))
        assertEquals("SP", ElectricalSymbols.getSwitchCode("SWITCH_PILOT", SwitchNotationMode.WAYS_BASED))
        assertEquals("S WP", ElectricalSymbols.getSwitchCode("SWITCH_WP", SwitchNotationMode.WAYS_BASED))
    }

    @Test
    fun parseConductorTicksClassifiesPhaseNeutralGroundAndReturn() {
        val cables = listOf(
            "THHN|12 AWG|Negro|Fase|Cobre",
            "THHN|12 AWG|Rojo|Fase|Cobre",
            "THHN|12 AWG|Blanco|Neutro|Cobre",
            "THHN|12 AWG|Verde|Tierra|Cobre",
            "THHN|14 AWG|Amarillo|Retorno|Cobre"
        ).joinToString(";")

        val ticks = ElectricalSymbols.parseConductorTicks(cables)
        assertEquals(5, ticks.size)
        assertEquals(2, ticks.count { it.kind == ConductorKind.PHASE })
        assertEquals(1, ticks.count { it.kind == ConductorKind.NEUTRAL })
        assertEquals(1, ticks.count { it.kind == ConductorKind.GROUND })
        assertEquals(1, ticks.count { it.kind == ConductorKind.RETURN })

        assertTrue(ElectricalSymbols.parseConductorTicks("").isEmpty())
        assertTrue(ElectricalSymbols.parseConductorTicks("   ").isEmpty())
    }

    @Test
    fun suggestNextControlLetterSkipsUsedLetters() {
        val existing = listOf(
            CadElement(projectId = 1, layer = "Lighting", type = "SYMBOL", x1 = 0f, y1 = 0f, symbolType = "LAMP", controlLetters = "a"),
            CadElement(projectId = 1, layer = "Switches", type = "SYMBOL", x1 = 10f, y1 = 0f, symbolType = "SWITCH_DOUBLE", controlLetters = "a,b")
        )
        assertEquals("c", ElectricalSymbols.suggestNextControlLetter(existing))
        assertEquals("a", ElectricalSymbols.suggestNextControlLetter(emptyList()))
        assertFalse(ElectricalSymbols.isSwitchType("LAMP"))
        assertTrue(ElectricalSymbols.isSwitchType("SWITCH_3WAY"))
    }
}
