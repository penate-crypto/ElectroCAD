package com.example.ui.cad

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.example.data.CadElement
import com.example.data.Project
import org.json.JSONArray
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object CadCanvasDrawer {

    fun drawCadElements(
        drawScope: DrawScope,
        elements: List<CadElement>,
        project: Project,
        layerSettings: Map<String, LayerState>,
        selectedIds: Set<Long>,
        activeLayer: String,
        isDarkMode: Boolean = true
    ) {
        val conduitLabels = getConduitLabels(elements)
        val scaleRatio = parseScaleRatio(project.scale) // e.g. 1:50 means 1 unit (meter) is 50 pixels or similar scale.
        // Let's assume 1 unit in coordinate space is 100 pixels on our CAD canvas.

        val sortedElements = elements.sortedBy { elem ->
            when (elem.type.uppercase()) {
                "WALL", "COLUMN", "DOOR", "WINDOW", "STAIRS" -> 1
                "CONDUIT" -> 2
                "SYMBOL" -> 3
                "TEXT", "ROOM_LABEL" -> 4
                else -> 5
            }
        }
        sortedElements.forEach { element ->
            // Check if layer is visible
            val layerState = layerSettings[element.layer] ?: LayerState(name = element.layer)
            if (!layerState.isVisible) return@forEach

            // Determine active color and thickness
            val elementColor = if (selectedIds.contains(element.id)) {
                Color(0xFFE91E63) // Selection Highlight Pink!
            } else if (element.color.isNotEmpty()) {
                try {
                    Color(android.graphics.Color.parseColor(element.color))
                } catch (e: Exception) {
                    getLayerDefaultColor(element.layer, isDarkMode)
                }
            } else if (layerState.color.isNotEmpty()) {
                try {
                    Color(android.graphics.Color.parseColor(layerState.color))
                } catch (e: Exception) {
                    getLayerDefaultColor(element.layer, isDarkMode)
                }
            } else {
                getLayerDefaultColor(element.layer, isDarkMode)
            }

            val baseThickness = if (element.thickness > 0f) element.thickness else layerState.thickness
            val thicknessPx = baseThickness * 1.5f * CadConfig.lineThickness

            when (element.type) {
                "WALL" -> {
                    // Thick architectural wall
                    drawScope.drawLine(
                        color = elementColor,
                        start = Offset(element.x1, element.y1),
                        end = Offset(element.x2, element.y2),
                        strokeWidth = thicknessPx * 4f, // Walls are thick
                        cap = StrokeCap.Square
                    )
                    // Draw a thin inner centerline to look highly technical
                    drawScope.drawLine(
                        color = elementColor.copy(alpha = 0.5f),
                        start = Offset(element.x1, element.y1),
                        end = Offset(element.x2, element.y2),
                        strokeWidth = 1f,
                        cap = StrokeCap.Square
                    )
                }
                "DOOR" -> {
                    // Door swing
                    val p1 = Offset(element.x1, element.y1)
                    val p2 = Offset(element.x2, element.y2)
                    val dx = p2.x - p1.x
                    val dy = p2.y - p1.y
                    val len = sqrt(dx * dx + dy * dy)
                    val angle = atan2(dy, dx)

                    // Draw door frame / threshold line (faint)
                    drawScope.drawLine(
                        color = elementColor.copy(alpha = 0.3f),
                        start = p1,
                        end = p2,
                        strokeWidth = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                    )

                    // Draw door panel (rotated 90 degrees out)
                    val panelAngle = angle - Math.PI.toFloat() / 2f
                    val panelEnd = Offset(
                        p1.x + len * cos(panelAngle),
                        p1.y + len * sin(panelAngle)
                    )
                    drawScope.drawLine(
                        color = elementColor,
                        start = p1,
                        end = panelEnd,
                        strokeWidth = thicknessPx
                    )

                    // Draw swing arc
                    drawScope.withTransform({
                        rotate(Math.toDegrees(panelAngle.toDouble()).toFloat(), p1)
                    }) {
                        drawArc(
                            color = elementColor,
                            startAngle = 0f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = p1 - Offset(len, len),
                            size = Size(len * 2f, len * 2f),
                            style = Stroke(width = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
                        )
                    }
                }
                "WINDOW" -> {
                    // Double lines with cross lines
                    val p1 = Offset(element.x1, element.y1)
                    val p2 = Offset(element.x2, element.y2)
                    val dx = p2.x - p1.x
                    val dy = p2.y - p1.y
                    val len = sqrt(dx * dx + dy * dy)
                    val angle = atan2(dy, dx)
                    
                    val perpX = -sin(angle) * 6f
                    val perpY = cos(angle) * 6f

                    // Draw 2 parallel lines
                    drawScope.drawLine(
                        color = elementColor,
                        start = p1 - Offset(perpX, perpY),
                        end = p2 - Offset(perpX, perpY),
                        strokeWidth = 2f
                    )
                    drawScope.drawLine(
                        color = elementColor,
                        start = p1 + Offset(perpX, perpY),
                        end = p2 + Offset(perpX, perpY),
                        strokeWidth = 2f
                    )
                    // Draw outer boundaries
                    drawScope.drawLine(
                        color = elementColor,
                        start = p1 - Offset(perpX, perpY),
                        end = p1 + Offset(perpX, perpY),
                        strokeWidth = 2f
                    )
                    drawScope.drawLine(
                        color = elementColor,
                        start = p2 - Offset(perpX, perpY),
                        end = p2 + Offset(perpX, perpY),
                        strokeWidth = 2f
                    )
                    // Draw middle glass pane line
                    drawScope.drawLine(
                        color = elementColor.copy(alpha = 0.5f),
                        start = p1,
                        end = p2,
                        strokeWidth = 1f
                    )
                }
                "COLUMN" -> {
                    // Filled rectangle column
                    val rect = Rect(
                        element.x1.coerceAtMost(element.x2),
                        element.y1.coerceAtMost(element.y2),
                        element.x1.coerceAtLeast(element.x2),
                        element.y1.coerceAtLeast(element.y2)
                    )
                    drawScope.drawRect(
                        color = elementColor,
                        topLeft = rect.topLeft,
                        size = rect.size
                    )
                }
                "ROOM_LABEL" -> {
                    // Draw room name label text
                    drawScope.drawIntoCanvas { canvas ->
                        val paint = Paint().apply {
                            this.color = elementColor.value.toInt()
                            textSize = 14f * element.scale
                            isAntiAlias = true
                            textAlign = Paint.Align.CENTER
                            style = Paint.Style.FILL
                        }
                        canvas.nativeCanvas.drawText(
                            element.name,
                            element.x1,
                            element.y1,
                            paint
                        )
                    }
                }
                "STAIRS" -> {
                    // Rectangle boundary with steps inside
                    val p1 = Offset(element.x1, element.y1)
                    val p2 = Offset(element.x2, element.y2)
                    val left = p1.x.coerceAtMost(p2.x)
                    val top = p1.y.coerceAtMost(p2.y)
                    val w = kotlin.math.abs(p1.x - p2.x)
                    val h = kotlin.math.abs(p1.y - p2.y)
                    
                    if (w > 0.1f && h > 0.1f) {
                        drawScope.drawRect(
                            color = elementColor,
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            style = Stroke(width = thicknessPx)
                        )
                        
                        // Draw steps
                        val numSteps = 8
                        if (w > h) {
                            val stepW = w / numSteps
                            for (i in 1 until numSteps) {
                                val x = left + i * stepW
                                drawScope.drawLine(
                                    color = elementColor,
                                    start = Offset(x, top),
                                    end = Offset(x, top + h),
                                    strokeWidth = thicknessPx
                                )
                            }
                        } else {
                            val stepH = h / numSteps
                            for (i in 1 until numSteps) {
                                val y = top + i * stepH
                                drawScope.drawLine(
                                    color = elementColor,
                                    start = Offset(left, y),
                                    end = Offset(left + w, y),
                                    strokeWidth = thicknessPx
                                )
                            }
                        }
                    }
                }
                "TEXT" -> {
                    drawScope.drawIntoCanvas { canvas ->
                        val paint = Paint().apply {
                            this.color = elementColor.value.toInt()
                            textSize = if (element.thickness > 0f) element.thickness else (12f * element.scale).coerceAtLeast(8f)
                            isAntiAlias = true
                            style = Paint.Style.FILL
                            val tf = when (element.description.uppercase()) {
                                "SERIF" -> android.graphics.Typeface.SERIF
                                "MONOSPACE" -> android.graphics.Typeface.MONOSPACE
                                "SANS_SERIF", "SANS" -> android.graphics.Typeface.SANS_SERIF
                                else -> android.graphics.Typeface.DEFAULT
                            }
                            typeface = tf
                        }
                        canvas.nativeCanvas.save()
                        canvas.nativeCanvas.rotate(element.rotation, element.x1, element.y1)
                        canvas.nativeCanvas.drawText(
                            element.name,
                            element.x1,
                            element.y1,
                            paint
                        )
                        canvas.nativeCanvas.restore()
                    }
                }
                "DIMENSION" -> {
                    // Architectural dimension lines (Cotas)
                    val p1 = Offset(element.x1, element.y1)
                    val p2 = Offset(element.x2, element.y2)
                    val dx = p2.x - p1.x
                    val dy = p2.y - p1.y
                    val len = sqrt(dx * dx + dy * dy)
                    val angle = atan2(dy, dx)

                    // Draw main line
                    drawScope.drawLine(
                        color = elementColor,
                        start = p1,
                        end = p2,
                        strokeWidth = 1f
                    )

                    // Draw ticks at ends (slashes rotated at 45 degrees)
                    val tickLen = 8f
                    val angle45 = angle + Math.PI.toFloat() / 4f
                    val angle135 = angle + 3f * Math.PI.toFloat() / 4f

                    drawScope.drawLine(
                        color = elementColor,
                        start = p1 - Offset(cos(angle45) * tickLen, sin(angle45) * tickLen),
                        end = p1 + Offset(cos(angle45) * tickLen, sin(angle45) * tickLen),
                        strokeWidth = 1.5f
                    )
                    drawScope.drawLine(
                        color = elementColor,
                        start = p2 - Offset(cos(angle45) * tickLen, sin(angle45) * tickLen),
                        end = p2 + Offset(cos(angle45) * tickLen, sin(angle45) * tickLen),
                        strokeWidth = 1.5f
                    )

                    // Compute physical length: e.g. if 100px is 1 meter, physical len = pixels / 100f
                    val physicalLen = len / 100f
                    val unitStr = if (project.unitOfMeasure == "ft") "ft" else "m"
                    val valStr = String.format("%.2f %s", physicalLen, unitStr)

                    // Draw text centered on line
                    drawScope.drawIntoCanvas { canvas ->
                        val paint = Paint().apply {
                            this.color = elementColor.value.toInt()
                            textSize = 10f
                            isAntiAlias = true
                            textAlign = Paint.Align.CENTER
                        }
                        canvas.nativeCanvas.save()
                        val textCenter = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
                        // Rotate text so it aligns with the dimension line
                        var textAngleDegrees = Math.toDegrees(angle.toDouble()).toFloat()
                        // Ensure text is never upside down (between -90 and 90)
                        if (textAngleDegrees > 90f || textAngleDegrees < -90f) {
                            textAngleDegrees += 180f
                        }
                        canvas.nativeCanvas.rotate(textAngleDegrees, textCenter.x, textCenter.y)
                        canvas.nativeCanvas.drawText(
                            valStr,
                            textCenter.x,
                            textCenter.y - 4f, // draw slightly above the line
                            paint
                        )
                        canvas.nativeCanvas.restore()
                    }
                }
                "CONDUIT" -> {
                    // Draw a manual cable or conduit line
                    val p1 = Offset(element.x1, element.y1)
                    val p2 = Offset(element.x2, element.y2)

                    // We can check if pointsJson is defined to draw complex curved segments,
                    // otherwise draw a beautiful bezier curve (which is standard practice for conduits)
                    val path = Path()
                    path.moveTo(p1.x, p1.y)

                    if (element.pointsJson.isNotEmpty()) {
                        try {
                            val arr = JSONArray(element.pointsJson)
                            if (arr.length() > 0) {
                                for (i in 0 until arr.length()) {
                                    val obj = arr.getJSONObject(i)
                                    val x = obj.getDouble("x").toFloat()
                                    val y = obj.getDouble("y").toFloat()
                                    path.lineTo(x, y)
                                }
                            } else {
                                drawDefaultConduitCurve(path, p1, p2)
                            }
                        } catch (e: Exception) {
                            drawDefaultConduitCurve(path, p1, p2)
                        }
                    } else {
                        drawDefaultConduitCurve(path, p1, p2)
                    }

                    val pipeType = if (element.tag.isNotEmpty()) element.tag else if (element.symbolType.isNotEmpty() && element.symbolType != "CONDUIT") element.symbolType else "PVC"
                    // Depending on channelization material, choose line style (dashed, dotted, or colored solid)
                    val dashEffect = when (pipeType) {
                        "PVC", "TECNODUCT", "POLYDUCT" -> PathEffect.dashPathEffect(floatArrayOf(15f, 10f))
                        "EMT" -> PathEffect.dashPathEffect(floatArrayOf(8f, 5f, 2f, 5f)) // alternate short-long dash
                        "CONDUIT_LINE" -> null // solid
                        else -> PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) // default dashed
                    }

                    drawScope.drawPath(
                        path = path,
                        color = elementColor,
                        style = Stroke(
                            width = thicknessPx * CadConfig.conduitThickness,
                            cap = StrokeCap.Round,
                            pathEffect = dashEffect
                        )
                    )

                    // Draw perpendicular cable ticks at midpoint
                    val dx = p2.x - p1.x
                    val dy = p2.y - p1.y
                    val dist = sqrt(dx * dx + dy * dy)
                    val angle = atan2(dy, dx)

                    val mid = if (dist > 1f) {
                        val midX = (p1.x + p2.x) / 2f
                        val midY = (p1.y + p2.y) / 2f
                        val perpX = -dy / dist
                        val perpY = dx / dist
                        val deflection = dist * 0.2f
                        val ctrlX = midX + perpX * deflection
                        val ctrlY = midY + perpY * deflection
                        Offset(0.25f * p1.x + 0.5f * ctrlX + 0.25f * p2.x, 0.25f * p1.y + 0.5f * ctrlY + 0.25f * p2.y)
                    } else {
                        Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
                    }

                    val numCables = if (element.conduitCables.isNotEmpty()) {
                        element.conduitCables.split(";").filter { it.isNotBlank() }.size
                    } else 0

                    if (numCables > 0) {
                        val perpX = -sin(angle)
                        val perpY = cos(angle)
                        val spacing = 8f
                        val tickLength = 12f
                        val halfWidth = (numCables - 1) * spacing / 2f
                        for (i in 0 until numCables) {
                            val offsetFactor = -halfWidth + i * spacing
                            val tickMid = Offset(
                                mid.x + cos(angle) * offsetFactor,
                                mid.y + sin(angle) * offsetFactor
                            )
                            val startTick = Offset(
                                tickMid.x - perpX * tickLength / 2f,
                                tickMid.y - perpY * tickLength / 2f
                            )
                            val endTick = Offset(
                                tickMid.x + perpX * tickLength / 2f,
                                tickMid.y + perpY * tickLength / 2f
                            )
                            drawScope.drawLine(
                                color = elementColor,
                                start = startTick,
                                end = endTick,
                                strokeWidth = 2f
                            )
                        }
                    }

                    // Draw a small background circle and the alphabetical label (e.g., A, B, C)
                    val label = conduitLabels[element.id] ?: ""
                    if (label.isNotEmpty()) {
                        val textPaint = android.graphics.Paint().apply {
                            color = if (isDarkMode) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                            textSize = 10f * element.scale
                            isAntiAlias = true
                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                            textAlign = android.graphics.Paint.Align.CENTER
                        }
                        
                        // Background shield
                        drawScope.drawCircle(
                            color = if (isDarkMode) Color(0xFF1E1E24) else Color(0xFFECEFF1),
                            radius = 9f * element.scale,
                            center = mid
                        )
                        // Thin border for the shield
                        drawScope.drawCircle(
                            color = elementColor,
                            radius = 9f * element.scale,
                            center = mid,
                            style = Stroke(width = 1f)
                        )
                        
                        drawScope.drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawText(
                                label,
                                mid.x,
                                mid.y + 3.5f * element.scale, // simple offset to center text vertically
                                textPaint
                            )
                        }
                    }
                }
                "SYMBOL" -> {
                    // Place symbol from symbol drawer
                    val isSelected = selectedIds.contains(element.id)
                    val symbolColor = if (isSelected) {
                        elementColor // keep selection pink
                    } else {
                        getSymbolCategoryColor(element.symbolType, isDarkMode)
                    }
                    CadSymbolDrawer.drawSymbol(
                        drawScope = drawScope,
                        symbolType = element.symbolType,
                        center = Offset(element.x1, element.y1),
                        size = 32f * element.scale * CadConfig.symbolScale, // base symbol size
                        rotation = element.rotation,
                        color = symbolColor,
                        switchPositions = element.switchPositions,
                        isDarkMode = isDarkMode
                    )
                }
            }
        }
    }

    fun getSymbolCategoryColor(symbolType: String, isDarkMode: Boolean): Color {
        val type = symbolType.uppercase()
        return when {
            // Lighting / Iluminarias (yellow) & Tablero QO (yellow)
            type in listOf("LAMP", "LED_LAMP", "REFLECTOR", "EMERGENCY_LAMP", "CEILING_FAN", "WALL_FAN", "EXTRACTOR", "MAIN_PANEL") -> {
                if (isDarkMode) Color(0xFFFFEB3B) else Color(0xFFF57F17) // Yellow / Dark Yellow-Amber
            }
            // Outlets / Tomacorriente simple/doble/GFCI/exterior (celeste)
            type in listOf("OUTLET_SIMPLE", "OUTLET_DOUBLE", "OUTLET_GFCI", "OUTLET_EXTERIOR") -> {
                if (isDarkMode) Color(0xFF29B6F6) else Color(0xFF0288D1) // Celeste / Sky Blue
            }
            // Outlets 240V (magenta/pink)
            type == "OUTLET_240V" -> {
                if (isDarkMode) Color(0xFFFF4081) else Color(0xFFC2185B) // Pink / Magenta
            }
            // Switches / Interruptores (green)
            type.startsWith("SWITCH") -> {
                if (isDarkMode) Color(0xFF4CAF50) else Color(0xFF2E7D32) // Green / Dark Green
            }
            // Meter / Medidor (orange)
            type == "METER" -> {
                if (isDarkMode) Color(0xFFFF9800) else Color(0xFFE65100) // Orange / Dark Orange
            }
            else -> {
                if (isDarkMode) Color.White else Color.Black
            }
        }
    }

    private fun drawDefaultConduitCurve(path: Path, p1: Offset, p2: Offset) {
        // Draw a beautiful curved conduit (Bezier) so it curves gracefully
        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        val dist = sqrt(dx * dx + dy * dy)
        if (dist > 1f) {
            // Calculate a control point perpendicular to the middle segment
            val midX = (p1.x + p2.x) / 2f
            val midY = (p1.y + p2.y) / 2f
            
            // Perpendicular vector
            val perpX = -dy / dist
            val perpY = dx / dist
            
            // Deflection of curve (e.g. 20% of distance)
            val deflection = dist * 0.2f
            val ctrlX = midX + perpX * deflection
            val ctrlY = midY + perpY * deflection

            path.quadraticTo(ctrlX, ctrlY, p2.x, p2.y)
        } else {
            path.lineTo(p2.x, p2.y)
        }
    }

    fun parseScaleRatio(scale: String): Float {
        // Parse scale like "1:50", "1:100", etc.
        return try {
            val parts = scale.split(":")
            if (parts.size == 2) {
                val denom = parts[1].trim().toFloat()
                if (denom > 0f) 1f / denom else 0.02f
            } else {
                0.02f // default 1:50
            }
        } catch (e: Exception) {
            0.02f
        }
    }

    fun getLayerDefaultColor(layer: String, isDarkMode: Boolean = true): Color {
        return when (layer) {
            "Architecture", "Arquitectura" -> if (isDarkMode) Color(0xFF90A4AE) else Color(0xFF455A64) // Slate Grey
            "Conduit", "Canalización" -> if (isDarkMode) Color(0xFF4CAF50) else Color(0xFF2E7D32) // Green
            "Lighting", "Iluminación" -> if (isDarkMode) Color(0xFFFFEB3B) else Color(0xFFF57F17) // Yellow
            "Outlets", "Tomacorrientes" -> if (isDarkMode) Color(0xFF03A9F4) else Color(0xFF1565C0) // Light Blue
            "Switches", "Interruptores" -> if (isDarkMode) Color(0xFFFF9800) else Color(0xFFE65100) // Orange
            "Text", "Texto" -> if (isDarkMode) Color(0xFFEEEEEE) else Color(0xFF212121) // White/Black
            "Dimensions", "Cotas" -> if (isDarkMode) Color(0xFFE0E0E0) else Color(0xFF37474F) // Light Grey
            "References", "Referencias" -> if (isDarkMode) Color(0xFF9C27B0) else Color(0xFF6A1B9A) // Purple
            else -> if (isDarkMode) Color.White else Color.Black
        }
    }

    fun getConduitLabels(elements: List<CadElement>): Map<Long, String> {
        val conduits = elements.filter { it.type == "CONDUIT" }
        val uniqueConfigs = conduits.map { elem ->
            val sortedCables = elem.conduitCables.split(";").filter { it.isNotBlank() }.sorted().joinToString(";")
            val type = if (elem.tag.isNotEmpty()) elem.tag else "PVC"
            val size = if (elem.description.isNotEmpty()) elem.description else "1/2\""
            "$type|$size|$sortedCables"
        }.distinct().sorted()

        val configToLabel = uniqueConfigs.mapIndexed { index, config ->
            val label = if (index < 26) {
                "${('A'.code + index).toChar()}"
            } else {
                "${('A'.code + (index / 26) - 1).toChar()}${('A'.code + (index % 26)).toChar()}"
            }
            config to label
        }.toMap()

        return conduits.associate { elem ->
            val sortedCables = elem.conduitCables.split(";").filter { it.isNotBlank() }.sorted().joinToString(";")
            val type = if (elem.tag.isNotEmpty()) elem.tag else "PVC"
            val size = if (elem.description.isNotEmpty()) elem.description else "1/2\""
            val config = "$type|$size|$sortedCables"
            elem.id to (configToLabel[config] ?: "")
        }
    }
}

data class LayerState(
    val name: String,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val color: String = "", // empty means default layer color
    val thickness: Float = 2f
)
