package com.example.ui.cad

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.data.AppSettings

/**
 * Compatibility wrapper delegating all symbol drawing to the unified [ElectricalSymbols] engine.
 */
object CadSymbolDrawer {

    fun drawSymbol(
        drawScope: DrawScope,
        symbolType: String,
        center: Offset,
        size: Float,
        color: Color,
        rotation: Float = 0f,
        isSelected: Boolean = false,
        switchPositions: String = "EMPTY,EMPTY,EMPTY",
        settings: AppSettings = AppSettings(),
        controlLetters: String = "",
        powerWatts: Float = 0f,
        mountingHeight: String = "",
        circuitNumber: String = "",
        customLabel: String = "",
        cache: SymbolRenderCache = SymbolRenderCache()
    ) {
        val radius = size / 2f
        if (isSelected) {
            drawScope.drawCircle(
                color = color.copy(alpha = 0.22f),
                radius = radius * 1.48f,
                center = center
            )
        }
        ElectricalSymbols.drawToCompose(
            drawScope = drawScope,
            symbolType = symbolType,
            center = center,
            radius = radius,
            color = color,
            rotationDeg = rotation,
            settings = settings,
            controlLetters = controlLetters,
            powerWatts = powerWatts,
            mountingHeight = mountingHeight,
            circuitNumber = circuitNumber,
            customLabel = customLabel,
            legacySwitchPositions = switchPositions,
            cache = cache
        )
    }
}
