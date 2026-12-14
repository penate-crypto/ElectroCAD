package com.example.ui.cad

import android.graphics.Paint as NativePaint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.data.AppSettings
import com.example.data.CadElement
import com.example.data.Project
import com.example.ui.theme.DarkElectroColors
import com.example.ui.theme.LightElectroColors
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Reusable Compose Canvas rendering cache to keep frame draw times allocation-free.
 */
class CadCanvasRenderCache {
    val symbolCache = SymbolRenderCache()
    val conduitPath = Path()
    val arrowPath = Path()
    val floorDashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
    val selectedDashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
    val labelPaint = NativePaint().apply {
        isAntiAlias = true
        style = NativePaint.Style.FILL
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = NativePaint.Align.CENTER
    }
    val roomPaint = NativePaint().apply {
        isAntiAlias = true
        style = NativePaint.Style.FILL
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = NativePaint.Align.CENTER
    }
    val textBgPaint = NativePaint().apply {
        isAntiAlias = true
        style = NativePaint.Style.FILL
    }
}

object CadCanvasDrawer {

    fun parseHexColorOrNull(hex: String): Color? {
        val clean = hex.trim()
        if (clean.isEmpty()) return null
        return try {
            Color(android.graphics.Color.parseColor(clean))
        } catch (_: Exception) {
            null
        }
    }

    fun resolveElementColor(element: CadElement, isDark: Boolean): Color {
        parseHexColorOrNull(element.color)?.let { return it }
        val plan = if (isDark) DarkElectroColors.plan else LightElectroColors.plan
        return when (element.type.uppercase(Locale.ROOT)) {
            "SYMBOL" -> ElectricalSymbols.getCategoryColor(element.symbolType, isDark)
            "CONDUIT" -> plan.conduit
            "DIMENSION" -> plan.conduit
            "TEXT", "ROOM_LABEL" -> plan.roomLabels
            "DOOR", "WINDOW", "WALL", "COLUMN", "STAIRS" -> plan.walls
            else -> plan.walls
        }
    }

    fun getConduitLabels(elements: List<CadElement>): Map<Long, String> {
        val result = mutableMapOf<Long, String>()
        val conduits = elements.filter { it.type.equals("CONDUIT", ignoreCase = true) }
        val grouped = conduits.groupBy { elem ->
            val sortedCables = elem.conduitCables.split(";").filter { it.isNotBlank() }.sorted().joinToString(";")
            val type = elem.tag.ifBlank { "PVC" }
            val size = elem.description.ifBlank { "1/2\"" }
            Triple(type, size, sortedCables)
        }
        var letterIndex = 0
        grouped.values.forEach { group ->
            val label = if (letterIndex < 26) {
                ('A' + letterIndex).toString()
            } else {
                "T${letterIndex + 1}"
            }
            group.forEach { el -> result[el.id] = label }
            letterIndex++
        }
        return result
    }

    fun parseScaleRatio(scaleStr: String): Float {
        val parts = scaleStr.split(":")
        if (parts.size == 2) {
            val num = parts[0].trim().toFloatOrNull() ?: 1f
            val den = parts[1].trim().toFloatOrNull() ?: 50f
            if (den > 0f) return (num / den) * 50f
        }
        return 1f
    }

    fun parseConduitPoints(element: CadElement): List<Offset> {
        if (element.pointsJson.isNotBlank()) {
            val pts = element.pointsJson.split(";").mapNotNull { token ->
                val parts = token.split(",")
                if (parts.size == 2) {
                    val x = parts[0].trim().toFloatOrNull()
                    val y = parts[1].trim().toFloatOrNull()
                    if (x != null && y != null) Offset(x, y) else null
                } else null
            }
            if (pts.size >= 2) return pts
        }
        return listOf(Offset(element.x1, element.y1), Offset(element.x2, element.y2))
    }

    fun drawMillimeterGrid(
        drawScope: DrawScope,
        zoom: Float,
        panOffset: Offset,
        gridSize: Float,
        isDark: Boolean
    ) {
        val plan = if (isDark) DarkElectroColors.plan else LightElectroColors.plan
        val minorColor = plan.gridLine
        val majorColor = plan.gridMajor
        val step = (gridSize.coerceAtLeast(10f)) * zoom
        if (step < 6f) return

        val width = drawScope.size.width
        val height = drawScope.size.height

        val startXIdx = kotlin.math.floor(-panOffset.x / step).toInt()
        val endXIdx = kotlin.math.ceil((width - panOffset.x) / step).toInt()
        val startYIdx = kotlin.math.floor(-panOffset.y / step).toInt()
        val endYIdx = kotlin.math.ceil((height - panOffset.y) / step).toInt()

        for (ix in startXIdx..endXIdx) {
            val x = panOffset.x + ix * step
            val isMajor = ix % 5 == 0
            drawScope.drawLine(
                color = if (isMajor) majorColor else minorColor,
                start = Offset(x, 0f),
                end = Offset(x, height),
                strokeWidth = if (isMajor) 1.2f else 0.7f
            )
        }
        for (iy in startYIdx..endYIdx) {
            val y = panOffset.y + iy * step
            val isMajor = iy % 5 == 0
            drawScope.drawLine(
                color = if (isMajor) majorColor else minorColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = if (isMajor) 1.2f else 0.7f
            )
        }
    }

    fun drawAllElements(
        drawScope: DrawScope,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        selectedElementId: Long?,
        zoom: Float,
        panOffset: Offset,
        isDark: Boolean,
        settings: AppSettings,
        project: Project?,
        cache: CadCanvasRenderCache
    ) {
        val unitScale = 40f // 40 world units = 1 meter
        val unitLabel = project?.unitOfMeasure?.ifBlank { "m" } ?: "m"
        val conduitLabels = mutableMapOf<Long, String>()
        var cIdx = 1
        elements.filter { it.type == "CONDUIT" }.forEach {
            conduitLabels[it.id] = "T-$cIdx"
            cIdx++
        }

        // Draw order: Architecture first -> Conduits -> Symbols -> Text & Dimensions on top
        val sorted = elements.sortedBy {
            when (it.type) {
                "WALL", "DOOR", "WINDOW", "COLUMN", "STAIRS" -> 0
                "CONDUIT" -> 1
                "SYMBOL" -> 2
                else -> 3
            }
        }

        sorted.forEach { el ->
            val layerState = layerSettings[el.layer]
            if (layerState != null && !layerState.isVisible) return@forEach

            val plan = if (isDark) DarkElectroColors.plan else LightElectroColors.plan
            val isSelected = el.id == selectedElementId
            val baseColor = resolveElementColor(el, isDark)
            val drawColor = if (isSelected) plan.selection else baseColor

            fun toScreen(wx: Float, wy: Float): Offset =
                Offset(wx * zoom + panOffset.x, wy * zoom + panOffset.y)

            when (el.type) {
                "WALL" -> {
                    val p1 = toScreen(el.x1, el.y1)
                    val p2 = toScreen(el.x2, el.y2)
                    val strokeW = (el.thickness.coerceAtLeast(2f) * settings.lineThickness * zoom).coerceIn(2f, 24f)
                    drawScope.drawLine(
                        color = drawColor,
                        start = p1,
                        end = p2,
                        strokeWidth = strokeW,
                        cap = StrokeCap.Square
                    )
                    if (isSelected) {
                        drawScope.drawCircle(plan.selection, radius = 6f, center = p1)
                        drawScope.drawCircle(plan.selection, radius = 6f, center = p2)
                    }
                }

                "DOOR" -> {
                    val p1 = toScreen(el.x1, el.y1)
                    val p2 = toScreen(el.x2, el.y2)
                    val dx = p2.x - p1.x
                    val dy = p2.y - p1.y
                    val len = hypot(dx, dy).coerceAtLeast(16f)
                    val angleDeg = (atan2(dy, dx) * 180.0 / PI).toFloat()
                    val strokeW = (1.6f * zoom).coerceIn(1.2f, 5f)
                    // Door leaf at 90 deg from hinge p1
                    val leafRad = (angleDeg - 90f) * PI.toFloat() / 180f
                    val leafEnd = Offset(p1.x + cos(leafRad) * len, p1.y + sin(leafRad) * len)
                    drawScope.drawLine(drawColor, p1, leafEnd, strokeWidth = strokeW * 1.4f, cap = StrokeCap.Round)
                    drawScope.drawArc(
                        color = drawColor.copy(alpha = 0.7f),
                        startAngle = angleDeg - 90f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(p1.x - len, p1.y - len),
                        size = Size(len * 2f, len * 2f),
                        style = Stroke(width = strokeW * 0.9f, pathEffect = cache.floorDashEffect)
                    )
                }

                "WINDOW" -> {
                    val p1 = toScreen(el.x1, el.y1)
                    val p2 = toScreen(el.x2, el.y2)
                    val dx = p2.x - p1.x
                    val dy = p2.y - p1.y
                    val len = hypot(dx, dy).coerceAtLeast(1f)
                    val nx = -dy / len * (3f * zoom).coerceIn(2f, 8f)
                    val ny = dx / len * (3f * zoom).coerceIn(2f, 8f)
                    val strokeW = (1.5f * zoom).coerceIn(1.2f, 4f)
                    drawScope.drawLine(drawColor, Offset(p1.x + nx, p1.y + ny), Offset(p2.x + nx, p2.y + ny), strokeWidth = strokeW)
                    drawScope.drawLine(drawColor, Offset(p1.x - nx, p1.y - ny), Offset(p2.x - nx, p2.y - ny), strokeWidth = strokeW)
                    drawScope.drawLine(plan.conduit.copy(alpha = 0.75f), p1, p2, strokeWidth = strokeW * 0.9f)
                }

                "COLUMN" -> {
                    val c = toScreen(el.x1, el.y1)
                    val half = (12f * el.scale * zoom).coerceIn(6f, 48f)
                    drawScope.drawRect(
                        color = drawColor.copy(alpha = 0.25f),
                        topLeft = Offset(c.x - half, c.y - half),
                        size = Size(half * 2f, half * 2f),
                        style = Fill
                    )
                    drawScope.drawRect(
                        color = drawColor,
                        topLeft = Offset(c.x - half, c.y - half),
                        size = Size(half * 2f, half * 2f),
                        style = Stroke(width = (1.8f * zoom).coerceIn(1.2f, 5f))
                    )
                }

                "STAIRS" -> {
                    val p1 = toScreen(el.x1, el.y1)
                    val p2 = toScreen(el.x2, el.y2)
                    val left = minOf(p1.x, p2.x)
                    val top = minOf(p1.y, p2.y)
                    val w = kotlin.math.abs(p2.x - p1.x).coerceAtLeast(24f * zoom)
                    val h = kotlin.math.abs(p2.y - p1.y).coerceAtLeast(40f * zoom)
                    val strokeW = (1.4f * zoom).coerceIn(1f, 4f)
                    drawScope.drawRect(drawColor, Offset(left, top), Size(w, h), style = Stroke(width = strokeW))
                    val steps = 8
                    for (i in 1 until steps) {
                        val sy = top + (h * i / steps)
                        drawScope.drawLine(drawColor.copy(alpha = 0.75f), Offset(left, sy), Offset(left + w, sy), strokeWidth = strokeW * 0.8f)
                    }
                    // Direction arrow
                    val midX = left + w / 2f
                    drawScope.drawLine(plan.selection, Offset(midX, top + h * 0.85f), Offset(midX, top + h * 0.15f), strokeWidth = strokeW * 1.1f)
                }

                "CONDUIT" -> {
                    drawConduitCompose(
                        drawScope = drawScope,
                        element = el,
                        color = drawColor,
                        isSelected = isSelected,
                        zoom = zoom,
                        panOffset = panOffset,
                        settings = settings,
                        isDark = isDark,
                        conduitCode = conduitLabels[el.id].orEmpty(),
                        cache = cache
                    )
                }

                "SYMBOL" -> {
                    val center = toScreen(el.x1, el.y1)
                    val radius = (15f * el.scale * settings.symbolScale * zoom).coerceIn(7f, 72f)
                    if (isSelected) {
                        drawScope.drawCircle(
                            color = plan.selection.copy(alpha = 0.18f),
                            radius = radius * 1.55f,
                            center = center
                        )
                        drawScope.drawCircle(
                            color = plan.selection,
                            radius = radius * 1.55f,
                            center = center,
                            style = Stroke(width = 1.6f, pathEffect = cache.selectedDashEffect)
                        )
                    }
                    ElectricalSymbols.drawToCompose(
                        drawScope = drawScope,
                        symbolType = el.symbolType,
                        center = center,
                        radius = radius,
                        color = drawColor,
                        rotationDeg = el.rotation,
                        settings = settings,
                        controlLetters = el.controlLetters,
                        powerWatts = el.powerWatts,
                        mountingHeight = el.mountingHeight,
                        circuitNumber = el.circuitNumber,
                        customLabel = el.name,
                        legacySwitchPositions = el.switchPositions,
                        cache = cache.symbolCache
                    )
                }

                "DIMENSION" -> {
                    val p1 = toScreen(el.x1, el.y1)
                    val p2 = toScreen(el.x2, el.y2)
                    val strokeW = (1.3f * zoom).coerceIn(1f, 3.5f)
                    drawScope.drawLine(drawColor, p1, p2, strokeWidth = strokeW)
                    drawScope.drawCircle(drawColor, radius = 3.5f, center = p1)
                    drawScope.drawCircle(drawColor, radius = 3.5f, center = p2)
                    val distWorld = hypot(el.x2 - el.x1, el.y2 - el.y1)
                    val meters = distWorld / unitScale
                    val label = String.format(Locale.US, "%.2f %s", meters, unitLabel)
                    val mid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f - 10f)
                    drawUprightMonoLabel(drawScope, label, mid, drawColor, isDark, (11f * zoom).coerceIn(9f, 16f), cache)
                }

                "ROOM_LABEL", "TEXT" -> {
                    val c = toScreen(el.x1, el.y1)
                    val label = el.name.ifBlank { el.description.ifBlank { "Etiqueta" } }
                    val fontSize = ((if (el.type == "ROOM_LABEL") 13f else 11.5f) * el.scale * zoom).coerceIn(9f, 28f)
                    cache.roomPaint.color = drawColor.toArgb()
                    cache.roomPaint.textSize = fontSize
                    val fm = cache.roomPaint.fontMetrics
                    drawScope.drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawText(label, c.x, c.y - (fm.ascent + fm.descent) / 2f, cache.roomPaint)
                    }
                    if (isSelected) {
                        drawScope.drawCircle(plan.selection, radius = 5f, center = c)
                    }
                }
            }
        }
    }

    private fun drawConduitCompose(
        drawScope: DrawScope,
        element: CadElement,
        color: Color,
        isSelected: Boolean,
        zoom: Float,
        panOffset: Offset,
        settings: AppSettings,
        isDark: Boolean,
        conduitCode: String,
        cache: CadCanvasRenderCache
    ) {
        val worldPts = parseConduitPoints(element)
        if (worldPts.size < 2) return
        val pts = worldPts.map { Offset(it.x * zoom + panOffset.x, it.y * zoom + panOffset.y) }

        val isFloor = element.conduitMount.equals("FLOOR", ignoreCase = true)
        val strokeW = (element.thickness.coerceAtLeast(1.2f) * settings.conduitThickness * zoom).coerceIn(1.5f, 10f)
        val pathEffect = if (isFloor) cache.floorDashEffect else null

        cache.conduitPath.reset()
        cache.conduitPath.moveTo(pts.first().x, pts.first().y)

        // Compute midpoint & tangent for conductor slash marks
        var midPt: Offset
        var tangentX: Float
        var tangentY: Float

        if (pts.size == 2) {
            val a = pts[0]
            val b = pts[1]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            // Gentle curved unifilar arc for two-point conduits unless straight home run
            val curveFactor = if (element.isHomeRun) 0.08f else 0.14f
            val ctrlX = (a.x + b.x) / 2f - (dy / len) * (len * curveFactor)
            val ctrlY = (a.y + b.y) / 2f + (dx / len) * (len * curveFactor)
            cache.conduitPath.quadraticTo(ctrlX, ctrlY, b.x, b.y)

            // Point at t = 0.5 on quadratic Bezier
            midPt = Offset(
                0.25f * a.x + 0.5f * ctrlX + 0.25f * b.x,
                0.25f * a.y + 0.5f * ctrlY + 0.25f * b.y
            )
            tangentX = dx / len
            tangentY = dy / len
        } else {
            for (i in 1 until pts.size) {
                cache.conduitPath.lineTo(pts[i].x, pts[i].y)
            }
            val segIdx = (pts.size - 1) / 2
            val a = pts[segIdx]
            val b = pts[(segIdx + 1).coerceAtMost(pts.lastIndex)]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            midPt = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
            tangentX = dx / len
            tangentY = dy / len
        }

        if (isSelected) {
            val selectionColor = (if (isDark) DarkElectroColors.plan else LightElectroColors.plan).selection
            drawScope.drawPath(
                path = cache.conduitPath,
                color = selectionColor.copy(alpha = 0.28f),
                style = Stroke(width = strokeW + 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        drawScope.drawPath(
            path = cache.conduitPath,
            color = color,
            style = Stroke(
                width = strokeW,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = pathEffect
            )
        )

        // Conductor oblique tick marks
        val ticks = ElectricalSymbols.parseConductorTicks(element.conduitCables)
        if (ticks.isNotEmpty()) {
            val spacing = (5.5f * zoom).coerceIn(4f, 12f)
            val halfSpan = (ticks.size - 1) * spacing / 2f
            val nx = -tangentY
            val ny = tangentX
            val baseTickLen = (6.5f * zoom).coerceIn(5f, 14f)
            val slashStroke = (strokeW * 0.85f).coerceIn(1.2f, 4f)

            ticks.forEachIndexed { idx, tick ->
                val along = -halfSpan + idx * spacing
                val cx = midPt.x + tangentX * along
                val cy = midPt.y + tangentY * along
                val lenMult = when (tick.kind) {
                    ConductorKind.NEUTRAL -> 1.45f
                    ConductorKind.GROUND -> 1.15f
                    ConductorKind.RETURN -> 0.82f
                    ConductorKind.PHASE -> 1.0f
                }
                val h = baseTickLen * lenMult
                // Oblique angle (~30 deg tilt relative to perpendicular)
                val ox = (nx * 0.86f + tangentX * 0.50f) * h
                val oy = (ny * 0.86f + tangentY * 0.50f) * h
                val start = Offset(cx - ox, cy - oy)
                val end = Offset(cx + ox, cy + oy)
                drawScope.drawLine(color, start, end, strokeWidth = slashStroke, cap = StrokeCap.Round)

                if (tick.kind == ConductorKind.GROUND) {
                    drawScope.drawCircle(color, radius = (slashStroke * 1.25f).coerceIn(2f, 4.5f), center = end)
                }
            }
        }

        // Home-run arrowhead + circuit label
        if (element.isHomeRun && pts.size >= 2) {
            val tip = pts.last()
            val prev = pts[pts.lastIndex - 1]
            val dx = tip.x - prev.x
            val dy = tip.y - prev.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / len
            val uy = dy / len
            val arrowLen = (12f * zoom).coerceIn(8f, 24f)
            val arrowW = arrowLen * 0.48f
            val baseX = tip.x - ux * arrowLen
            val baseY = tip.y - uy * arrowLen
            val px = -uy * arrowW
            val py = ux * arrowW

            cache.arrowPath.reset()
            cache.arrowPath.moveTo(tip.x, tip.y)
            cache.arrowPath.lineTo(baseX + px, baseY + py)
            cache.arrowPath.lineTo(baseX - px, baseY - py)
            cache.arrowPath.close()
            drawScope.drawPath(cache.arrowPath, color = color, style = Fill)

            val cText = element.circuitNumber.ifBlank { element.tag }.trim()
            if (cText.isNotEmpty()) {
                val formatted = if (cText.startsWith("C", ignoreCase = true)) cText.uppercase(Locale.ROOT) else "C-$cText"
                val back = (18f * zoom).coerceIn(13f, 26f)
                val side = (13f * zoom).coerceIn(10f, 20f)
                drawUprightMonoLabel(
                    drawScope = drawScope,
                    text = formatted,
                    pos = Offset(tip.x - ux * back - uy * side, tip.y - uy * back + ux * side),
                    color = color,
                    isDark = isDark,
                    fontSize = (10.5f * zoom).coerceIn(8.5f, 15f),
                    cache = cache
                )
            }
        } else if (conduitCode.isNotEmpty() && zoom >= 0.75f && element.circuitNumber.isNotBlank()) {
            val formatted = if (element.circuitNumber.startsWith("C", ignoreCase = true)) {
                element.circuitNumber.uppercase(Locale.ROOT)
            } else {
                "C-${element.circuitNumber}"
            }
            drawUprightMonoLabel(
                drawScope = drawScope,
                text = formatted,
                pos = Offset(midPt.x, midPt.y - (13f * zoom).coerceIn(9f, 20f)),
                color = color,
                isDark = isDark,
                fontSize = (9.5f * zoom).coerceIn(8f, 14f),
                cache = cache
            )
        }
    }

    private fun drawUprightMonoLabel(
        drawScope: DrawScope,
        text: String,
        pos: Offset,
        color: Color,
        isDark: Boolean,
        fontSize: Float,
        cache: CadCanvasRenderCache
    ) {
        cache.labelPaint.textSize = fontSize
        cache.labelPaint.color = color.toArgb()
        val textW = cache.labelPaint.measureText(text)
        val fm = cache.labelPaint.fontMetrics
        val textH = fm.descent - fm.ascent
        val padX = 4f
        val padY = 2f
        val plan = if (isDark) DarkElectroColors.plan else LightElectroColors.plan
        val bgColor = plan.labelBackdrop
        cache.textBgPaint.color = bgColor.toArgb()
        drawScope.drawIntoCanvas { canvas ->
            val left = pos.x - textW / 2f - padX
            val top = pos.y - textH / 2f - padY
            val right = pos.x + textW / 2f + padX
            val bottom = pos.y + textH / 2f + padY
            canvas.nativeCanvas.drawRoundRect(left, top, right, bottom, 4f, 4f, cache.textBgPaint)
            canvas.nativeCanvas.drawText(text, pos.x, pos.y - (fm.ascent + fm.descent) / 2f, cache.labelPaint)
        }
    }

    /**
     * Compact blueprint mini-preview renderer for project cards.
     */
    fun drawPlanMiniPreview(
        drawScope: DrawScope,
        elements: List<CadElement>,
        isDark: Boolean,
        settings: AppSettings,
        cache: CadCanvasRenderCache
    ) {
        val w = drawScope.size.width
        val h = drawScope.size.height
        if (w <= 0f || h <= 0f) return

        // Subtle grid in thumbnail
        val plan = if (isDark) DarkElectroColors.plan else LightElectroColors.plan
        val gridCol = plan.gridMajor
        val step = 14f
        var gx = step
        while (gx < w) {
            drawScope.drawLine(gridCol, Offset(gx, 0f), Offset(gx, h), strokeWidth = 0.6f)
            gx += step
        }
        var gy = step
        while (gy < h) {
            drawScope.drawLine(gridCol, Offset(0f, gy), Offset(w, gy), strokeWidth = 0.6f)
            gy += step
        }

        if (elements.isEmpty()) return

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        elements.forEach { el ->
            minX = minOf(minX, el.x1)
            minY = minOf(minY, el.y1)
            maxX = maxOf(maxX, el.x1)
            maxY = maxOf(maxY, el.y1)
            if (el.x2 != 0f || el.y2 != 0f) {
                minX = minOf(minX, el.x2)
                minY = minOf(minY, el.y2)
                maxX = maxOf(maxX, el.x2)
                maxY = maxOf(maxY, el.y2)
            }
        }
        val spanX = (maxX - minX).coerceAtLeast(120f)
        val spanY = (maxY - minY).coerceAtLeast(80f)
        val pad = 12f
        val scale = minOf((w - pad * 2f) / spanX, (h - pad * 2f) / spanY)
        val ox = (w - spanX * scale) / 2f - minX * scale
        val oy = (h - spanY * scale) / 2f - minY * scale

        elements.forEach { el ->
            val c = resolveElementColor(el, isDark)
            when (el.type) {
                "WALL", "WINDOW", "DOOR" -> {
                    drawScope.drawLine(
                        color = c,
                        start = Offset(el.x1 * scale + ox, el.y1 * scale + oy),
                        end = Offset(el.x2 * scale + ox, el.y2 * scale + oy),
                        strokeWidth = if (el.type == "WALL") 2.2f else 1.2f,
                        cap = StrokeCap.Round
                    )
                }
                "CONDUIT" -> {
                    drawScope.drawLine(
                        color = c.copy(alpha = 0.85f),
                        start = Offset(el.x1 * scale + ox, el.y1 * scale + oy),
                        end = Offset(el.x2 * scale + ox, el.y2 * scale + oy),
                        strokeWidth = 1.2f,
                        pathEffect = if (el.conduitMount.equals("FLOOR", true)) cache.floorDashEffect else null
                    )
                }
                "SYMBOL" -> {
                    val center = Offset(el.x1 * scale + ox, el.y1 * scale + oy)
                    drawScope.drawCircle(color = c, radius = 3.2f, center = center)
                }
            }
        }
    }
}
