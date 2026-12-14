package com.example.ui.cad

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object CadSymbolDrawer {

    fun drawSymbol(
        drawScope: DrawScope,
        symbolType: String,
        center: Offset,
        size: Float,
        rotation: Float,
        color: Color,
        switchPositions: String = "EMPTY,EMPTY,EMPTY",
        isDarkMode: Boolean = true
    ) {
        drawScope.withTransform({
            rotate(rotation, center)
        }) {
            val r = size / 2f
            
            // Draw background masking circle
            drawCircle(
                color = if (isDarkMode) Color(0xFF121316) else Color(0xFFECEFF1),
                radius = r,
                center = center
            )

            when (symbolType) {
                // ILUMINACIÓN
                "LAMP" -> {
                    // Circle with X
                    drawCircle(color, radius = r, center = center, style = Stroke(width = 2f))
                    drawLine(color, center - Offset(r * 0.707f, r * 0.707f), center + Offset(r * 0.707f, r * 0.707f), strokeWidth = 2f)
                    drawLine(color, center - Offset(-r * 0.707f, r * 0.707f), center + Offset(-r * 0.707f, r * 0.707f), strokeWidth = 2f)
                }
                "LED_LAMP" -> {
                    // Circle with L inside and X
                    drawCircle(color, radius = r, center = center, style = Stroke(width = 2f))
                    drawLine(color, center - Offset(r * 0.707f, r * 0.707f), center + Offset(r * 0.707f, r * 0.707f), strokeWidth = 1.5f)
                    drawLine(color, center - Offset(-r * 0.707f, r * 0.707f), center + Offset(-r * 0.707f, r * 0.707f), strokeWidth = 1.5f)
                    drawCircle(color, radius = r * 0.35f, center = center) // LED core
                }
                "REFLECTOR" -> {
                    // Triangular searchlight shape
                    val path = Path().apply {
                        moveTo(center.x - r, center.y + r)
                        lineTo(center.x + r, center.y + r)
                        lineTo(center.x, center.y - r)
                        close()
                    }
                    drawPath(path, color, style = Stroke(width = 2f))
                    drawLine(color, center, center + Offset(0f, r * 1.5f), strokeWidth = 2f) // direction indicator
                }
                "EMERGENCY_LAMP" -> {
                    // Double spotlight
                    drawCircle(color, radius = r * 0.3f, center = center, style = Stroke(width = 2f))
                    drawLine(color, center - Offset(r * 0.8f, 0f), center + Offset(r * 0.8f, 0f), strokeWidth = 2f)
                    drawRect(color, Offset(center.x - r * 0.9f, center.y - r * 0.4f), Size(r * 0.4f, r * 0.8f))
                    drawRect(color, Offset(center.x + r * 0.5f, center.y - r * 0.4f), Size(r * 0.4f, r * 0.8f))
                }
                "CEILING_FAN" -> {
                    // Circle with fan blades
                    drawCircle(color, radius = r * 0.25f, center = center)
                    for (i in 0..3) {
                        val angle = i * PI / 2
                        val end = Offset(
                            (center.x + r * cos(angle)).toFloat(),
                            (center.y + r * sin(angle)).toFloat()
                        )
                        drawLine(color, center, end, strokeWidth = 2f)
                    }
                }
                "WALL_FAN" -> {
                    drawRect(color, Offset(center.x - r, center.y - r * 0.2f), Size(r * 0.4f, r * 0.4f))
                    drawCircle(color, radius = r * 0.5f, center = center + Offset(r * 0.2f, 0f), style = Stroke(width = 2f))
                    // fan blade shape inside
                    drawLine(color, center + Offset(r * 0.2f, 0f), center + Offset(r * 0.2f, -r * 0.4f), strokeWidth = 2f)
                    drawLine(color, center + Offset(r * 0.2f, 0f), center + Offset(r * 0.2f, r * 0.4f), strokeWidth = 2f)
                }
                "EXTRACTOR" -> {
                    // Circle with spiral
                    drawCircle(color, radius = r, center = center, style = Stroke(width = 2f))
                    val path = Path().apply {
                        moveTo(center.x - r * 0.7f, center.y - r * 0.7f)
                        quadraticTo(center.x, center.y, center.x + r * 0.7f, center.y + r * 0.7f)
                        moveTo(center.x + r * 0.7f, center.y - r * 0.7f)
                        quadraticTo(center.x, center.y, center.x - r * 0.7f, center.y + r * 0.7f)
                    }
                    drawPath(path, color, style = Stroke(width = 1.5f))
                }

                // INTERRUPTORES (Caja con configuraciones configurables)
                "SWITCH_BOX", "SWITCH_SIMPLE", "SWITCH_DOUBLE", "SWITCH_TRIPLE", "SWITCH_3WAY", "SWITCH_4WAY" -> {
                    // Electrical Symbol for Switch: Circle with one or more slash marks
                    // We parse the 3 positions configuration
                    val positions = switchPositions.split(",")
                    val activeConfigs = positions.filter { it != "EMPTY" && it.isNotEmpty() }
                    
                    if (activeConfigs.isEmpty()) {
                        // Empty/Simple Switch circle
                        drawCircle(color, radius = r * 0.4f, center = center, style = Stroke(width = 2f))
                        drawLine(color, center + Offset(0f, -r * 0.4f), center + Offset(0f, -r * 1.2f), strokeWidth = 2f)
                        drawLine(color, center + Offset(0f, -r * 1.2f), center + Offset(r * 0.4f, -r * 1.4f), strokeWidth = 2f)
                    } else {
                        // Draw a composite symbol based on configs
                        drawCircle(color, radius = r * 0.4f, center = center, style = Stroke(width = 2f))
                        // Draw central mast
                        val mastEnd = center + Offset(0f, -r * 1.2f)
                        drawLine(color, center, mastEnd, strokeWidth = 2f)

                        // Draw ticks for each position
                        activeConfigs.forEachIndexed { index, type ->
                            val yOffset = -r * (0.6f + index * 0.3f)
                            val tickStart = center + Offset(0f, yOffset)
                            val tickEnd = tickStart + Offset(r * 0.4f, -r * 0.2f)
                            drawLine(color, tickStart, tickEnd, strokeWidth = 2f)

                            // Add label helper indicator
                            when (type) {
                                "THREE_WAY", "3_WAY" -> {
                                    // small "3"
                                    drawLine(color, tickEnd, tickEnd + Offset(r * 0.2f, 0f), strokeWidth = 1f)
                                }
                                "FOUR_WAY", "4_WAY" -> {
                                    // small "4"
                                    drawLine(color, tickEnd, tickEnd + Offset(r * 0.2f, 0f), strokeWidth = 1f)
                                    drawLine(color, tickEnd + Offset(r * 0.1f, -r * 0.1f), tickEnd + Offset(r * 0.1f, r * 0.1f), strokeWidth = 1f)
                                }
                            }
                        }
                    }
                }

                // TOMACORRIENTES
                "OUTLET_SIMPLE" -> {
                    // Circle with 2 parallel lines passing through it
                    drawCircle(color, radius = r * 0.5f, center = center, style = Stroke(width = 2f))
                    drawLine(color, center + Offset(-r * 0.8f, -r * 0.15f), center + Offset(r * 0.8f, -r * 0.15f), strokeWidth = 2f)
                    drawLine(color, center + Offset(-r * 0.8f, r * 0.15f), center + Offset(r * 0.8f, r * 0.15f), strokeWidth = 2f)
                }
                "OUTLET_DOUBLE" -> {
                    // Outlet simple with double line or marked "2"
                    drawCircle(color, radius = r * 0.5f, center = center, style = Stroke(width = 2f))
                    drawLine(color, center + Offset(-r * 0.8f, -r * 0.25f), center + Offset(r * 0.8f, -r * 0.25f), strokeWidth = 1.5f)
                    drawLine(color, center + Offset(-r * 0.8f, 0f), center + Offset(r * 0.8f, 0f), strokeWidth = 1.5f)
                    drawLine(color, center + Offset(-r * 0.8f, r * 0.25f), center + Offset(r * 0.8f, r * 0.25f), strokeWidth = 1.5f)
                }
                "OUTLET_GFCI" -> {
                    drawCircle(color, radius = r * 0.5f, center = center, style = Stroke(width = 2f))
                    drawLine(color, center + Offset(-r * 0.8f, -r * 0.15f), center + Offset(r * 0.8f, -r * 0.15f), strokeWidth = 2f)
                    drawLine(color, center + Offset(-r * 0.8f, r * 0.15f), center + Offset(r * 0.8f, r * 0.15f), strokeWidth = 2f)
                    // Draw text "G" inside
                    drawLine(color, center + Offset(-r * 0.15f, -r * 0.2f), center + Offset(r * 0.15f, -r * 0.2f), strokeWidth = 1.5f)
                    drawLine(color, center + Offset(-r * 0.15f, -r * 0.2f), center + Offset(-r * 0.15f, r * 0.2f), strokeWidth = 1.5f)
                    drawLine(color, center + Offset(-r * 0.15f, r * 0.2f), center + Offset(r * 0.15f, r * 0.2f), strokeWidth = 1.5f)
                    drawLine(color, center + Offset(r * 0.15f, 0f), center + Offset(r * 0.15f, r * 0.2f), strokeWidth = 1.5f)
                }
                "OUTLET_240V" -> {
                    // Triple outlets or heavy marked circle
                    drawCircle(color, radius = r * 0.5f, center = center, style = Stroke(width = 2f))
                    drawCircle(color, radius = r * 0.2f, center = center, style = Stroke(width = 1.5f))
                    drawLine(color, center + Offset(-r * 0.8f, 0f), center + Offset(r * 0.8f, 0f), strokeWidth = 2f)
                    drawLine(color, center + Offset(0f, -r * 0.8f), center + Offset(0f, r * 0.8f), strokeWidth = 2f)
                }
                "OUTLET_FLOOR" -> {
                    // Triangle or square with circle inside
                    drawRect(color, Offset(center.x - r * 0.6f, center.y - r * 0.6f), Size(r * 1.2f, r * 1.2f), style = Stroke(width = 2f))
                    drawCircle(color, radius = r * 0.4f, center = center, style = Stroke(width = 2f))
                    drawLine(color, center + Offset(-r * 0.6f, 0f), center + Offset(r * 0.6f, 0f), strokeWidth = 1.5f)
                }
                "OUTLET_EXTERIOR" -> {
                    // Outlet with WP marked or weatherproof hatch
                    drawCircle(color, radius = r * 0.5f, center = center, style = Stroke(width = 2f))
                    drawLine(color, center + Offset(-r * 0.8f, -r * 0.15f), center + Offset(r * 0.8f, -r * 0.15f), strokeWidth = 2f)
                    drawLine(color, center + Offset(-r * 0.8f, r * 0.15f), center + Offset(r * 0.8f, r * 0.15f), strokeWidth = 2f)
                    // WP text layout indicators
                    drawRect(color, Offset(center.x - r * 0.6f, center.y - r * 0.9f), Size(r * 1.2f, r * 0.4f), style = Stroke(width = 1f))
                }
                "OUTLET_KITCHEN", "OUTLET_LAUNDRY", "OUTLET_AC", "OUTLET_REFRIGERATOR", "OUTLET_OVEN" -> {
                    // Special marked outlet
                    drawCircle(color, radius = r * 0.5f, center = center, style = Stroke(width = 2f))
                    drawLine(color, center + Offset(-r * 0.8f, -r * 0.15f), center + Offset(r * 0.8f, -r * 0.15f), strokeWidth = 2f)
                    drawLine(color, center + Offset(-r * 0.8f, r * 0.15f), center + Offset(r * 0.8f, r * 0.15f), strokeWidth = 2f)
                    // letter indicator background circle
                    drawCircle(color, radius = r * 0.2f, center = center + Offset(r * 0.4f, -r * 0.4f), style = Stroke(width = 1f))
                }

                // DISPOSITIVOS ESPECIALES
                "BELL" -> {
                    // Timbre symbol: semi-circle with rectangle
                    val path = Path().apply {
                        arcTo(Rect(center.x - r * 0.7f, center.y - r * 0.7f, center.x + r * 0.7f, center.y + r * 0.7f), 180f, 180f, true)
                        lineTo(center.x + r * 0.7f, center.y + r * 0.2f)
                        lineTo(center.x - r * 0.7f, center.y + r * 0.2f)
                        close()
                    }
                    drawPath(path, color, style = Stroke(width = 2f))
                }
                "MOTION_SENSOR" -> {
                    // Triangle in circle, or "S" inside circle
                    drawCircle(color, radius = r, center = center, style = Stroke(width = 2f))
                    drawLine(color, center - Offset(r * 0.5f, 0f), center + Offset(r * 0.5f, 0f), strokeWidth = 1.5f)
                    drawLine(color, center + Offset(-r * 0.3f, -r * 0.4f), center + Offset(r * 0.3f, -r * 0.4f), strokeWidth = 1.5f)
                    drawLine(color, center + Offset(-r * 0.3f, r * 0.4f), center + Offset(r * 0.3f, r * 0.4f), strokeWidth = 1.5f)
                }
                "PHOTOCELL" -> {
                    // Circle with wave arrow
                    drawCircle(color, radius = r, center = center, style = Stroke(width = 2f))
                    drawLine(color, center - Offset(r * 0.5f, r * 0.5f), center + Offset(r * 0.5f, r * 0.5f), strokeWidth = 2f)
                    // Arrow heads
                    drawLine(color, center + Offset(r * 0.5f, r * 0.5f), center + Offset(r * 0.2f, r * 0.5f), strokeWidth = 2f)
                    drawLine(color, center + Offset(r * 0.5f, r * 0.5f), center + Offset(r * 0.5f, r * 0.2f), strokeWidth = 2f)
                }
                "TIMER" -> {
                    // Circle with clock hands
                    drawCircle(color, radius = r, center = center, style = Stroke(width = 2f))
                    drawLine(color, center, center + Offset(0f, -r * 0.7f), strokeWidth = 2f)
                    drawLine(color, center, center + Offset(r * 0.4f, r * 0.2f), strokeWidth = 2f)
                }
                "SMOKE_DETECTOR" -> {
                    // Nested circles with waves
                    drawCircle(color, radius = r, center = center, style = Stroke(width = 2f))
                    drawCircle(color, radius = r * 0.6f, center = center, style = Stroke(width = 1.5f))
                    drawCircle(color, radius = r * 0.2f, center = center)
                }
                "GAS_DETECTOR" -> {
                    drawCircle(color, radius = r, center = center, style = Stroke(width = 2f))
                    // Draw G symbol inside
                    val path = Path().apply {
                        arcTo(Rect(center.x - r * 0.5f, center.y - r * 0.5f, center.x + r * 0.5f, center.y + r * 0.5f), 45f, 270f, true)
                        lineTo(center.x + r * 0.2f, center.y)
                        lineTo(center.x, center.y)
                    }
                    drawPath(path, color, style = Stroke(width = 2f))
                }

                // CANALIZACIÓN
                "BOX_RECT" -> {
                    // Rectangular outlet box outline
                    drawRect(color, Offset(center.x - r, center.y - r * 0.6f), Size(r * 2f, r * 1.2f), style = Stroke(width = 2f))
                }
                "BOX_SQ" -> {
                    // Square outlet box outline
                    drawRect(color, Offset(center.x - r * 0.8f, center.y - r * 0.8f), Size(r * 1.6f, r * 1.6f), style = Stroke(width = 2f))
                }
                "BOX_OCT" -> {
                    // Octagonal box outline
                    val path = Path()
                    val s = r * 0.8f
                    val o = s * 0.414f // octagon offset
                    path.moveTo(center.x - o, center.y - s)
                    path.lineTo(center.x + o, center.y - s)
                    path.lineTo(center.x + s, center.y - o)
                    path.lineTo(center.x + s, center.y + o)
                    path.lineTo(center.x + o, center.y + s)
                    path.lineTo(center.x - o, center.y + s)
                    path.lineTo(center.x - s, center.y + o)
                    path.lineTo(center.x - s, center.y - o)
                    path.close()
                    drawPath(path, color, style = Stroke(width = 2f))
                }
                "BOX_REG" -> {
                    // Registry / junction box
                    drawCircle(color, radius = r * 0.7f, center = center, style = Stroke(width = 2f))
                    drawLine(color, center - Offset(r * 0.7f, 0f), center + Offset(r * 0.7f, 0f), strokeWidth = 2f)
                    drawLine(color, center - Offset(0f, r * 0.7f), center + Offset(0f, r * 0.7f), strokeWidth = 2f)
                }
                "CONDUIT_UP" -> {
                    // Conduit goes UP
                    drawCircle(color, radius = r * 0.5f, center = center, style = Stroke(width = 2f))
                    drawCircle(color, radius = r * 0.15f, center = center) // central dot
                }
                "CONDUIT_DOWN" -> {
                    // Conduit goes DOWN
                    drawCircle(color, radius = r * 0.5f, center = center, style = Stroke(width = 2f))
                    drawLine(color, center - Offset(r * 0.35f, r * 0.35f), center + Offset(r * 0.35f, r * 0.35f), strokeWidth = 2f)
                    drawLine(color, center - Offset(-r * 0.35f, r * 0.35f), center + Offset(-r * 0.35f, r * 0.35f), strokeWidth = 2f)
                }
                "CONDUIT_CROSS" -> {
                    // Conduit crossing jumping
                    drawLine(color, center - Offset(r, 0f), center - Offset(r * 0.2f, 0f), strokeWidth = 2f)
                    drawLine(color, center + Offset(r * 0.2f, 0f), center + Offset(r, 0f), strokeWidth = 2f)
                    drawArc(
                        color,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = center - Offset(r * 0.2f, r * 0.2f),
                        size = Size(r * 0.4f, r * 0.4f),
                        style = Stroke(width = 2f)
                    )
                }

                // DISTRIBUCIÓN
                "METER" -> {
                    // Circle with "M" inside
                    drawCircle(color, radius = r, center = center, style = Stroke(width = 2f))
                    // Draw M
                    val path = Path().apply {
                        moveTo(center.x - r * 0.5f, center.y + r * 0.4f)
                        lineTo(center.x - r * 0.5f, center.y - r * 0.4f)
                        lineTo(center.x, center.y + r * 0.1f)
                        lineTo(center.x + r * 0.5f, center.y - r * 0.4f)
                        lineTo(center.x + r * 0.5f, center.y + r * 0.4f)
                    }
                    drawPath(path, color, style = Stroke(width = 2f))
                }
                "SERVICE_ENTRANCE" -> {
                    // Meter with arrowhead incoming line
                    drawCircle(color, radius = r * 0.8f, center = center, style = Stroke(width = 2f))
                    drawLine(color, center - Offset(r * 1.5f, 0f), center - Offset(r * 0.8f, 0f), strokeWidth = 2f)
                    // arrow head
                    val path = Path().apply {
                        moveTo(center.x - r * 1.0f, center.y - r * 0.2f)
                        lineTo(center.x - r * 0.8f, center.y)
                        lineTo(center.x - r * 1.0f, center.y + r * 0.2f)
                    }
                    drawPath(path, color)
                }
                "MAIN_PANEL" -> {
                    // Rect half filled diagonally
                    drawRect(color, Offset(center.x - r, center.y - r * 0.5f), Size(r * 2f, r * 1f), style = Stroke(width = 2f))
                    val path = Path().apply {
                        moveTo(center.x - r, center.y + r * 0.5f)
                        lineTo(center.x + r, center.y - r * 0.5f)
                        lineTo(center.x + r, center.y + r * 0.5f)
                        close()
                    }
                    drawPath(path, color)
                }
                "SUB_PANEL" -> {
                    // Rect half dashed, or hatched
                    drawRect(color, Offset(center.x - r, center.y - r * 0.5f), Size(r * 2f, r * 1f), style = Stroke(width = 2f))
                    // Hatched lines inside half panel
                    for (i in 0..4) {
                        val offsetMultiplier = i / 4f
                        val start = center + Offset(-r + r * offsetMultiplier, r * 0.5f)
                        val end = center + Offset(r * offsetMultiplier, -r * 0.5f)
                        drawLine(color, start, end, strokeWidth = 1.5f)
                    }
                }

                else -> {
                    // Default fallback generic symbol (circle with question mark or center cross)
                    drawCircle(color, radius = r, center = center, style = Stroke(width = 1f))
                    drawLine(color, center - Offset(r * 0.5f, 0f), center + Offset(r * 0.5f, 0f), strokeWidth = 1f)
                    drawLine(color, center - Offset(0f, r * 0.5f), center + Offset(0f, r * 0.5f), strokeWidth = 1f)
                }
            }
        }
    }
}
