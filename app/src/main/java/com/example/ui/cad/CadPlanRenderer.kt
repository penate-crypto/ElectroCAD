package com.example.ui.cad

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import com.example.data.AppSettings
import com.example.data.CadElement
import com.example.data.Project
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Unified plan renderer for PNG, PDF, and SVG exports sharing the exact same
 * [ElectricalSymbols] geometric primitives, colors, conduit styles, and symbol legend.
 */
object CadPlanRenderer {

    private fun colorToHex(colorInt: Int): String =
        String.format(Locale.US, "#%06X", 0xFFFFFF and colorInt)

    private fun resolveColorInt(elem: CadElement, isDarkMode: Boolean): Int =
        CadCanvasDrawer.resolveElementColor(elem, isDarkMode).toArgb()

    fun generateSvg(
        context: Context,
        project: Project,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        isDarkMode: Boolean,
        settings: AppSettings
    ): File {
        val cleanName = project.name.replace("\\s+".toRegex(), "_")
        val cacheDir = File(context.cacheDir, "exports")
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val file = File(cacheDir, "Plano_${cleanName}.svg")
        val writer = FileWriter(file)

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE

        elements.forEach {
            minX = minOf(minX, it.x1, if (it.x2 != 0f) it.x2 else it.x1)
            minY = minOf(minY, it.y1, if (it.y2 != 0f) it.y2 else it.y1)
            maxX = maxOf(maxX, it.x1, if (it.x2 != 0f) it.x2 else it.x1)
            maxY = maxOf(maxY, it.y1, if (it.y2 != 0f) it.y2 else it.y1)
        }

        val viewWidth = if (maxX > minX) (maxX - minX + 240f) else 1000f
        val viewHeight = if (maxY > minY) (maxY - minY + 240f) else 800f
        val startX = if (minX != Float.MAX_VALUE) minX - 120f else 0f
        val startY = if (minY != Float.MAX_VALUE) minY - 120f else 0f

        fun fmt(v: Float): String = String.format(Locale.US, "%.2f", v)
        fun esc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

        writer.write("""<?xml version="1.0" encoding="UTF-8" standalone="no"?>""" + "\n")
        writer.write("""<svg width="100%" height="100%" viewBox="${fmt(startX)} ${fmt(startY)} ${fmt(viewWidth)} ${fmt(viewHeight)}" xmlns="http://www.w3.org/2000/svg">""" + "\n")

        val bgColor = if (isDarkMode) "#0B1220" else "#FFFFFF"
        writer.write("""  <rect x="${fmt(startX)}" y="${fmt(startY)}" width="${fmt(viewWidth)}" height="${fmt(viewHeight)}" fill="$bgColor" />""" + "\n")

        val sorted = elements.sortedBy {
            when (it.type.uppercase(Locale.ROOT)) {
                "WALL", "DOOR", "WINDOW", "COLUMN", "STAIRS" -> 0
                "CONDUIT" -> 1
                "SYMBOL" -> 2
                else -> 3
            }
        }

        sorted.forEach { elem ->
            val layerState = layerSettings[elem.layer]
            if (layerState != null && !layerState.isVisible) return@forEach

            val strokeHex = colorToHex(resolveColorInt(elem, isDarkMode))
            val baseThick = elem.thickness.coerceAtLeast(1.5f) * settings.lineThickness

            when (elem.type.uppercase(Locale.ROOT)) {
                "WALL" -> {
                    writer.write("""  <line x1="${fmt(elem.x1)}" y1="${fmt(elem.y1)}" x2="${fmt(elem.x2)}" y2="${fmt(elem.y2)}" stroke="$strokeHex" stroke-width="${fmt(baseThick * 1.5f)}" stroke-linecap="square" />""" + "\n")
                }
                "DOOR", "WINDOW", "STAIRS", "DIMENSION" -> {
                    writer.write("""  <line x1="${fmt(elem.x1)}" y1="${fmt(elem.y1)}" x2="${fmt(elem.x2)}" y2="${fmt(elem.y2)}" stroke="$strokeHex" stroke-width="${fmt(baseThick)}" stroke-linecap="round" />""" + "\n")
                    if (elem.type.equals("DIMENSION", true)) {
                        val distM = sqrt((elem.x2 - elem.x1) * (elem.x2 - elem.x1) + (elem.y2 - elem.y1) * (elem.y2 - elem.y1)) / 40f
                        val label = String.format(Locale.US, "%.2f %s", distM, project.unitOfMeasure.ifBlank { "m" })
                        writer.write("""  <text x="${fmt((elem.x1 + elem.x2) / 2f)}" y="${fmt((elem.y1 + elem.y2) / 2f - 8f)}" fill="$strokeHex" font-size="11" font-family="monospace" text-anchor="middle">${esc(label)}</text>""" + "\n")
                    }
                }
                "COLUMN" -> {
                    val half = 12f * elem.scale
                    writer.write("""  <rect x="${fmt(elem.x1 - half)}" y="${fmt(elem.y1 - half)}" width="${fmt(half * 2f)}" height="${fmt(half * 2f)}" fill="none" stroke="$strokeHex" stroke-width="${fmt(baseThick)}" />""" + "\n")
                }
                "TEXT", "ROOM_LABEL" -> {
                    val labelText = esc(elem.name.ifBlank { elem.description.ifBlank { "Etiqueta" } })
                    val fontSize = (if (elem.type == "ROOM_LABEL") 13f else 11f) * elem.scale
                    writer.write("""  <text x="${fmt(elem.x1)}" y="${fmt(elem.y1)}" fill="$strokeHex" font-size="${fmt(fontSize)}" font-family="sans-serif" font-weight="bold" text-anchor="middle">$labelText</text>""" + "\n")
                }
                "CONDUIT" -> {
                    val pts = CadCanvasDrawer.parseConduitPoints(elem)
                    val isFloor = elem.conduitMount.equals("FLOOR", ignoreCase = true)
                    val dashAttr = if (isFloor) """ stroke-dasharray="10,6"""" else ""
                    val cWidth = elem.thickness.coerceAtLeast(1.2f) * settings.conduitThickness

                    val midX: Float
                    val midY: Float
                    val ux: Float
                    val uy: Float

                    if (pts.size == 2) {
                        val a = pts[0]
                        val b = pts[1]
                        val dx = b.x - a.x
                        val dy = b.y - a.y
                        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                        val curveFactor = if (elem.isHomeRun) 0.08f else 0.14f
                        val ctrlX = (a.x + b.x) / 2f - (dy / dist) * (dist * curveFactor)
                        val ctrlY = (a.y + b.y) / 2f + (dx / dist) * (dist * curveFactor)
                        writer.write("""  <path d="M ${fmt(a.x)},${fmt(a.y)} Q ${fmt(ctrlX)},${fmt(ctrlY)} ${fmt(b.x)},${fmt(b.y)}" fill="none" stroke="$strokeHex" stroke-width="${fmt(cWidth)}" stroke-linecap="round"$dashAttr />""" + "\n")
                        midX = 0.25f * a.x + 0.5f * ctrlX + 0.25f * b.x
                        midY = 0.25f * a.y + 0.5f * ctrlY + 0.25f * b.y
                        ux = dx / dist
                        uy = dy / dist
                    } else {
                        val poly = pts.joinToString(" ") { "${fmt(it.x)},${fmt(it.y)}" }
                        writer.write("""  <polyline points="$poly" fill="none" stroke="$strokeHex" stroke-width="${fmt(cWidth)}" stroke-linecap="round" stroke-linejoin="round"$dashAttr />""" + "\n")
                        val seg = (pts.size - 1) / 2
                        val a = pts[seg]
                        val b = pts[(seg + 1).coerceAtMost(pts.lastIndex)]
                        val dx = b.x - a.x
                        val dy = b.y - a.y
                        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                        midX = (a.x + b.x) / 2f
                        midY = (a.y + b.y) / 2f
                        ux = dx / dist
                        uy = dy / dist
                    }

                    val ticks = ElectricalSymbols.parseConductorTicks(elem.conduitCables)
                    if (ticks.isNotEmpty()) {
                        val spacing = 5.5f
                        val halfSpan = (ticks.size - 1) * spacing / 2f
                        val nx = -uy
                        val ny = ux
                        ticks.forEachIndexed { idx, tick ->
                            val along = -halfSpan + idx * spacing
                            val cx = midX + ux * along
                            val cy = midY + uy * along
                            val len = 6.5f * when (tick.kind) {
                                ConductorKind.NEUTRAL -> 1.45f
                                ConductorKind.GROUND -> 1.15f
                                ConductorKind.RETURN -> 0.82f
                                ConductorKind.PHASE -> 1.0f
                            }
                            val ox = (nx * 0.86f + ux * 0.50f) * len
                            val oy = (ny * 0.86f + uy * 0.50f) * len
                            writer.write("""  <line x1="${fmt(cx - ox)}" y1="${fmt(cy - oy)}" x2="${fmt(cx + ox)}" y2="${fmt(cy + oy)}" stroke="$strokeHex" stroke-width="${fmt(cWidth * 0.85f)}" stroke-linecap="round" />""" + "\n")
                            if (tick.kind == ConductorKind.GROUND) {
                                writer.write("""  <circle cx="${fmt(cx + ox)}" cy="${fmt(cy + oy)}" r="${fmt((cWidth * 1.1f).coerceAtLeast(2f))}" fill="$strokeHex" />""" + "\n")
                            }
                        }
                    }

                    if (elem.isHomeRun && pts.size >= 2) {
                        val tip = pts.last()
                        val prev = pts[pts.lastIndex - 1]
                        val dx = tip.x - prev.x
                        val dy = tip.y - prev.y
                        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                        val hx = dx / dist
                        val hy = dy / dist
                        val arrowLen = 12f
                        val arrowW = 5.5f
                        val bx = tip.x - hx * arrowLen
                        val by = tip.y - hy * arrowLen
                        val px = -hy * arrowW
                        val py = hx * arrowW
                        writer.write("""  <polygon points="${fmt(tip.x)},${fmt(tip.y)} ${fmt(bx + px)},${fmt(by + py)} ${fmt(bx - px)},${fmt(by - py)}" fill="$strokeHex" />""" + "\n")
                        val cText = elem.circuitNumber.ifBlank { elem.tag }.trim()
                        if (cText.isNotEmpty()) {
                            val formatted = if (cText.startsWith("C", true)) cText.uppercase(Locale.ROOT) else "C-$cText"
                            writer.write("""  <text x="${fmt(tip.x + hx * 14f)}" y="${fmt(tip.y + hy * 14f)}" fill="$strokeHex" font-size="10" font-family="monospace" font-weight="bold" text-anchor="middle">${esc(formatted)}</text>""" + "\n")
                        }
                    }
                }
                "SYMBOL" -> {
                    val radius = 15f * elem.scale * settings.symbolScale
                    writer.write("  <g>\n")
                    writer.write(
                        ElectricalSymbols.toSvgElements(
                            symbolType = elem.symbolType,
                            cx = elem.x1,
                            cy = elem.y1,
                            radius = radius,
                            hexColor = strokeHex,
                            rotationDeg = elem.rotation,
                            settings = settings,
                            controlLetters = elem.controlLetters,
                            powerWatts = elem.powerWatts,
                            mountingHeight = elem.mountingHeight,
                            circuitNumber = elem.circuitNumber,
                            customLabel = elem.name,
                            legacySwitchPositions = elem.switchPositions
                        )
                    )
                    writer.write("  </g>\n")
                }
            }
        }

        writer.write("</svg>\n")
        writer.flush()
        writer.close()
        return file
    }

    fun drawPlanToNativeCanvas(
        canvas: Canvas,
        bounds: Rect,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        isDarkMode: Boolean,
        settings: AppSettings,
        project: Project
    ) {
        if (bounds.width() <= 0 || bounds.height() <= 0) return
        val visible = elements.filter { el ->
            val st = layerSettings[el.layer]
            st == null || st.isVisible
        }
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        visible.forEach { el ->
            minX = minOf(minX, el.x1, if (el.x2 != 0f) el.x2 else el.x1)
            minY = minOf(minY, el.y1, if (el.y2 != 0f) el.y2 else el.y1)
            maxX = maxOf(maxX, el.x1, if (el.x2 != 0f) el.x2 else el.x1)
            maxY = maxOf(maxY, el.y1, if (el.y2 != 0f) el.y2 else el.y1)
        }
        if (minX == Float.MAX_VALUE) {
            minX = 0f; minY = 0f; maxX = 800f; maxY = 600f
        }
        val pad = 48f
        val contentW = (maxX - minX + pad * 2f).coerceAtLeast(100f)
        val contentH = (maxY - minY + pad * 2f).coerceAtLeast(100f)
        val scale = minOf(bounds.width() / contentW, bounds.height() / contentH).coerceIn(0.15f, 4f)
        val offsetX = bounds.left + (bounds.width() - contentW * scale) / 2f - (minX - pad) * scale
        val offsetY = bounds.top + (bounds.height() - contentH * scale) / 2f - (minY - pad) * scale

        canvas.save()
        canvas.clipRect(bounds)
        drawElementsOnNativeCanvas(
            canvas = canvas,
            elements = elements,
            layerSettings = layerSettings,
            isDarkMode = isDarkMode,
            offsetX = offsetX,
            offsetY = offsetY,
            scale = scale,
            project = project,
            settings = settings
        )
        canvas.restore()
    }

    fun drawElementsOnNativeCanvas(
        canvas: Canvas,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        isDarkMode: Boolean,
        offsetX: Float,
        offsetY: Float,
        scale: Float,
        project: Project,
        settings: AppSettings
    ) {
        val symbolCache = SymbolRenderCache()
        val paint = Paint().apply {
            isAntiAlias = true
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dashEffect = DashPathEffect(
            floatArrayOf(10f * scale.coerceAtLeast(0.5f), 6f * scale.coerceAtLeast(0.5f)),
            0f
        )
        val path = Path()

        val sortedElements = elements.sortedBy { elem ->
            when (elem.type.uppercase(Locale.ROOT)) {
                "WALL", "COLUMN", "DOOR", "WINDOW", "STAIRS" -> 1
                "CONDUIT" -> 2
                "SYMBOL" -> 3
                "TEXT", "ROOM_LABEL", "DIMENSION" -> 4
                else -> 5
            }
        }

        val unitLabel = project.unitOfMeasure.ifBlank { "m" }

        sortedElements.forEach { elem ->
            val layerState = layerSettings[elem.layer]
            if (layerState != null && !layerState.isVisible) return@forEach

            val colorInt = resolveColorInt(elem, isDarkMode)
            val tx1 = elem.x1 * scale + offsetX
            val ty1 = elem.y1 * scale + offsetY
            val tx2 = elem.x2 * scale + offsetX
            val ty2 = elem.y2 * scale + offsetY

            paint.color = colorInt
            paint.pathEffect = null

            when (elem.type.uppercase(Locale.ROOT)) {
                "WALL" -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = (elem.thickness.coerceAtLeast(2f) * settings.lineThickness * scale).coerceIn(1.5f, 16f)
                    canvas.drawLine(tx1, ty1, tx2, ty2, paint)
                }

                "DOOR" -> {
                    val dx = tx2 - tx1
                    val dy = ty2 - ty1
                    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(8f)
                    val angleDeg = (atan2(dy, dx) * 180.0 / Math.PI).toFloat()
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = (1.6f * scale).coerceIn(1f, 5f)
                    val leafRad = Math.toRadians((angleDeg - 90f).toDouble())
                    canvas.drawLine(tx1, ty1, tx1 + (cos(leafRad) * len).toFloat(), ty1 + (sin(leafRad) * len).toFloat(), paint)
                    paint.pathEffect = dashEffect
                    canvas.drawArc(tx1 - len, ty1 - len, tx1 + len, ty1 + len, angleDeg - 90f, 90f, false, paint)
                    paint.pathEffect = null
                }

                "WINDOW" -> {
                    val dx = tx2 - tx1
                    val dy = ty2 - ty1
                    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                    val nx = -dy / len * (3f * scale).coerceIn(1.5f, 6f)
                    val ny = dx / len * (3f * scale).coerceIn(1.5f, 6f)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = (1.4f * scale).coerceIn(1f, 4f)
                    canvas.drawLine(tx1 + nx, ty1 + ny, tx2 + nx, ty2 + ny, paint)
                    canvas.drawLine(tx1 - nx, ty1 - ny, tx2 - nx, ty2 - ny, paint)
                    canvas.drawLine(tx1, ty1, tx2, ty2, paint)
                }

                "COLUMN" -> {
                    val half = (12f * elem.scale * scale).coerceIn(4f, 36f)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = (1.6f * scale).coerceIn(1f, 4f)
                    canvas.drawRect(tx1 - half, ty1 - half, tx1 + half, ty1 + half, paint)
                }

                "STAIRS" -> {
                    val left = minOf(tx1, tx2)
                    val top = minOf(ty1, ty2)
                    val right = maxOf(tx1, tx2)
                    val bottom = maxOf(ty1, ty2)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = (1.3f * scale).coerceIn(1f, 4f)
                    canvas.drawRect(left, top, right, bottom, paint)
                    for (i in 1..7) {
                        val sy = top + (bottom - top) * (i / 8f)
                        canvas.drawLine(left, sy, right, sy, paint)
                    }
                }

                "DIMENSION" -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = (1.2f * scale).coerceIn(1f, 3f)
                    canvas.drawLine(tx1, ty1, tx2, ty2, paint)
                    val distM = sqrt((elem.x2 - elem.x1) * (elem.x2 - elem.x1) + (elem.y2 - elem.y1) * (elem.y2 - elem.y1)) / 40f
                    val label = String.format(Locale.US, "%.2f %s", distM, unitLabel)
                    paint.style = Paint.Style.FILL
                    paint.textSize = (10f * scale).coerceIn(7f, 20f)
                    paint.textAlign = Paint.Align.CENTER
                    canvas.drawText(label, (tx1 + tx2) / 2f, (ty1 + ty2) / 2f - 4f, paint)
                }

                "TEXT", "ROOM_LABEL" -> {
                    val label = elem.name.ifBlank { elem.description.ifBlank { "Etiqueta" } }
                    paint.style = Paint.Style.FILL
                    paint.textSize = ((if (elem.type == "ROOM_LABEL") 12.5f else 10.5f) * elem.scale * scale).coerceIn(7f, 26f)
                    paint.textAlign = Paint.Align.CENTER
                    paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    canvas.drawText(label, tx1, ty1, paint)
                }

                "CONDUIT" -> {
                    val pts = CadCanvasDrawer.parseConduitPoints(elem).map {
                        Pair(it.x * scale + offsetX, it.y * scale + offsetY)
                    }
                    if (pts.size < 2) return@forEach

                    val isFloor = elem.conduitMount.equals("FLOOR", ignoreCase = true)
                    val strokeW = (elem.thickness.coerceAtLeast(1.2f) * settings.conduitThickness * scale).coerceIn(1.2f, 8f)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = strokeW
                    paint.pathEffect = if (isFloor) dashEffect else null

                    path.reset()
                    path.moveTo(pts.first().first, pts.first().second)

                    val midX: Float
                    val midY: Float
                    val ux: Float
                    val uy: Float

                    if (pts.size == 2) {
                        val a = pts[0]
                        val b = pts[1]
                        val dx = b.first - a.first
                        val dy = b.second - a.second
                        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                        val curveFactor = if (elem.isHomeRun) 0.08f else 0.14f
                        val ctrlX = (a.first + b.first) / 2f - (dy / dist) * (dist * curveFactor)
                        val ctrlY = (a.second + b.second) / 2f + (dx / dist) * (dist * curveFactor)
                        path.quadTo(ctrlX, ctrlY, b.first, b.second)
                        midX = 0.25f * a.first + 0.5f * ctrlX + 0.25f * b.first
                        midY = 0.25f * a.second + 0.5f * ctrlY + 0.25f * b.second
                        ux = dx / dist
                        uy = dy / dist
                    } else {
                        for (i in 1 until pts.size) {
                            path.lineTo(pts[i].first, pts[i].second)
                        }
                        val seg = (pts.size - 1) / 2
                        val a = pts[seg]
                        val b = pts[(seg + 1).coerceAtMost(pts.lastIndex)]
                        val dx = b.first - a.first
                        val dy = b.second - a.second
                        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                        midX = (a.first + b.first) / 2f
                        midY = (a.second + b.second) / 2f
                        ux = dx / dist
                        uy = dy / dist
                    }

                    canvas.drawPath(path, paint)
                    paint.pathEffect = null

                    val ticks = ElectricalSymbols.parseConductorTicks(elem.conduitCables)
                    if (ticks.isNotEmpty()) {
                        val spacing = (5.5f * scale).coerceIn(3.5f, 12f)
                        val halfSpan = (ticks.size - 1) * spacing / 2f
                        val nx = -uy
                        val ny = ux
                        val baseLen = (6.5f * scale).coerceIn(4f, 14f)
                        paint.strokeWidth = (strokeW * 0.85f).coerceIn(1f, 4f)
                        ticks.forEachIndexed { idx, tick ->
                            val along = -halfSpan + idx * spacing
                            val cx = midX + ux * along
                            val cy = midY + uy * along
                            val mult = when (tick.kind) {
                                ConductorKind.NEUTRAL -> 1.45f
                                ConductorKind.GROUND -> 1.15f
                                ConductorKind.RETURN -> 0.82f
                                ConductorKind.PHASE -> 1.0f
                            }
                            val h = baseLen * mult
                            val ox = (nx * 0.86f + ux * 0.50f) * h
                            val oy = (ny * 0.86f + uy * 0.50f) * h
                            paint.style = Paint.Style.STROKE
                            canvas.drawLine(cx - ox, cy - oy, cx + ox, cy + oy, paint)
                            if (tick.kind == ConductorKind.GROUND) {
                                paint.style = Paint.Style.FILL
                                canvas.drawCircle(cx + ox, cy + oy, (strokeW * 1.15f).coerceIn(1.8f, 4.5f), paint)
                            }
                        }
                    }

                    if (elem.isHomeRun && pts.size >= 2) {
                        val tip = pts.last()
                        val prev = pts[pts.lastIndex - 1]
                        val dx = tip.first - prev.first
                        val dy = tip.second - prev.second
                        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                        val hx = dx / dist
                        val hy = dy / dist
                        val arrowLen = (12f * scale).coerceIn(7f, 24f)
                        val arrowW = arrowLen * 0.48f
                        val bx = tip.first - hx * arrowLen
                        val by = tip.second - hy * arrowLen
                        val px = -hy * arrowW
                        val py = hx * arrowW

                        path.reset()
                        path.moveTo(tip.first, tip.second)
                        path.lineTo(bx + px, by + py)
                        path.lineTo(bx - px, by - py)
                        path.close()
                        paint.style = Paint.Style.FILL
                        canvas.drawPath(path, paint)

                        val cText = elem.circuitNumber.ifBlank { elem.tag }.trim()
                        if (cText.isNotEmpty()) {
                            val formatted = if (cText.startsWith("C", true)) cText.uppercase(Locale.ROOT) else "C-$cText"
                            paint.textSize = (10f * scale).coerceIn(7.5f, 18f)
                            paint.textAlign = Paint.Align.CENTER
                            paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            canvas.drawText(formatted, tip.first + hx * (14f * scale).coerceIn(9f, 26f), tip.second + hy * (14f * scale).coerceIn(9f, 26f), paint)
                        }
                    }
                }

                "SYMBOL" -> {
                    val radius = (15f * elem.scale * settings.symbolScale * scale).coerceIn(6f, 64f)
                    ElectricalSymbols.drawToNativeCanvas(
                        canvas = canvas,
                        symbolType = elem.symbolType,
                        cx = tx1,
                        cy = ty1,
                        radius = radius,
                        colorArgb = colorInt,
                        rotationDeg = elem.rotation,
                        settings = settings,
                        controlLetters = elem.controlLetters,
                        powerWatts = elem.powerWatts,
                        mountingHeight = elem.mountingHeight,
                        circuitNumber = elem.circuitNumber,
                        customLabel = elem.name,
                        legacySwitchPositions = elem.switchPositions,
                        cache = symbolCache
                    )
                }
            }
        }
    }

    /**
     * Auto-generates a Symbol Legend box (Cuadro de Simbología) listing only the symbols
     * actually used in the plan, their count, and the active switch notation mode.
     */
    fun drawSymbolLegend(
        canvas: Canvas,
        elements: List<CadElement>,
        settings: AppSettings,
        isDarkMode: Boolean,
        left: Float,
        top: Float,
        right: Float,
        maxBottom: Float,
        densityScale: Float
    ) {
        val usedSymbols = elements
            .filter { it.type.equals("SYMBOL", ignoreCase = true) }
            .groupingBy { ElectricalSymbols.normalizeSymbolType(it.symbolType, it.switchPositions) }
            .eachCount()
            .entries
            .sortedByDescending { it.value }

        if (usedSymbols.isEmpty()) return

        val rowHeight = 20f * densityScale
        val headerHeight = 32f * densityScale
        val footerHeight = 22f * densityScale
        val maxRows = ((maxBottom - top - headerHeight - footerHeight) / rowHeight).toInt().coerceAtLeast(1)
        val rowsToShow = usedSymbols.take(maxRows)
        val boxBottom = top + headerHeight + rowsToShow.size * rowHeight + footerHeight

        val paint = Paint().apply { isAntiAlias = true }
        val symbolCache = SymbolRenderCache()

        paint.style = Paint.Style.FILL
        paint.color = if (isDarkMode) 0xFF111A2E.toInt() else 0xFFFFFFFF.toInt()
        canvas.drawRect(left, top, right, boxBottom, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.2f * densityScale
        paint.color = if (isDarkMode) 0xFF24324F.toInt() else 0xFFCBD8EB.toInt()
        canvas.drawRect(left, top, right, boxBottom, paint)

        paint.style = Paint.Style.FILL
        paint.color = if (isDarkMode) 0xFF16223A.toInt() else 0xFFEBF0F8.toInt()
        canvas.drawRect(left, top, right, top + headerHeight, paint)

        paint.color = if (isDarkMode) 0xFF22D3EE.toInt() else 0xFF0891B2.toInt()
        paint.textSize = 9.5f * densityScale
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        canvas.drawText("CUADRO DE SIMBOLOGÍA", left + 8f * densityScale, top + 14f * densityScale, paint)

        paint.color = if (isDarkMode) 0xFF8DA2C0.toInt() else 0xFF526480.toInt()
        paint.textSize = 7f * densityScale
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        canvas.drawText("Norma: ${settings.switchNotationMode.title}".take(42), left + 8f * densityScale, top + 25f * densityScale, paint)

        var curY = top + headerHeight + rowHeight / 2f
        val iconCenterX = left + 18f * densityScale
        val textX = left + 36f * densityScale
        val countX = right - 8f * densityScale
        val iconRadius = 6.8f * densityScale

        rowsToShow.forEach { (symType, count) ->
            val spec = ElectricalSymbols.getSpec(symType)
            val code = ElectricalSymbols.getShortCode(symType, settings.switchNotationMode)
            val symColor = ElectricalSymbols.getCategoryColor(symType, isDarkMode).toArgb()

            ElectricalSymbols.drawToNativeCanvas(
                canvas = canvas,
                symbolType = symType,
                cx = iconCenterX,
                cy = curY,
                radius = iconRadius,
                colorArgb = symColor,
                settings = settings,
                cache = symbolCache
            )

            paint.style = Paint.Style.FILL
            paint.color = if (isDarkMode) 0xFFE6EDF7.toInt() else 0xFF0F172A.toInt()
            paint.textSize = 8f * densityScale
            paint.textAlign = Paint.Align.LEFT
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            canvas.drawText("${spec.name} ($code)".take(28), textX, curY + 3f * densityScale, paint)

            paint.textAlign = Paint.Align.RIGHT
            paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            paint.color = if (isDarkMode) 0xFF22D3EE.toInt() else 0xFF0891B2.toInt()
            canvas.drawText("×$count", countX, curY + 3f * densityScale, paint)

            curY += rowHeight
        }

        paint.textAlign = Paint.Align.LEFT
        paint.color = if (isDarkMode) 0xFF8DA2C0.toInt() else 0xFF526480.toInt()
        paint.textSize = 6.8f * densityScale
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        canvas.drawText("─── Techo/Losa   - - - Piso   ▸ Retorno tablero", left + 8f * densityScale, boxBottom - 7f * densityScale, paint)
    }

    fun drawSymbolLegend(
        canvas: Canvas,
        rect: RectF,
        elements: List<CadElement>,
        isDarkMode: Boolean,
        settings: AppSettings
    ) {
        val densityScale = (rect.width() / 180f).coerceIn(0.7f, 2.2f)
        drawSymbolLegend(
            canvas = canvas,
            elements = elements,
            settings = settings,
            isDarkMode = isDarkMode,
            left = rect.left,
            top = rect.top,
            right = rect.right,
            maxBottom = rect.bottom,
            densityScale = densityScale
        )
    }

    fun drawTitleBlock(
        canvas: Canvas,
        rect: RectF,
        project: Project,
        isDarkMode: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val bg = if (isDarkMode) 0xFF111A2E.toInt() else 0xFFFFFFFF.toInt()
        val border = if (isDarkMode) 0xFF24324F.toInt() else 0xFF1E293B.toInt()
        val primary = if (isDarkMode) 0xFF22D3EE.toInt() else 0xFF0B4F8A.toInt()
        val text = if (isDarkMode) 0xFFE6EDF7.toInt() else 0xFF0F172A.toInt()
        val muted = if (isDarkMode) 0xFF94A3B8.toInt() else 0xFF475569.toInt()
        val scale = (rect.height() / 56f).coerceIn(0.8f, 2.5f)

        paint.style = Paint.Style.FILL
        paint.color = bg
        canvas.drawRect(rect, paint)
        paint.style = Paint.Style.STROKE
        paint.color = border
        paint.strokeWidth = 1.2f * scale
        canvas.drawRect(rect, paint)

        val col1 = rect.left + rect.width() * 0.44f
        val col2 = rect.left + rect.width() * 0.74f
        canvas.drawLine(col1, rect.top, col1, rect.bottom, paint)
        canvas.drawLine(col2, rect.top, col2, rect.bottom, paint)

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.color = primary
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.textSize = 9.5f * scale
        canvas.drawText(project.name.ifBlank { "PLANO ELÉCTRICO" }.take(38), rect.left + 8f * scale, rect.top + 16f * scale, paint)

        paint.color = muted
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        paint.textSize = 7.5f * scale
        canvas.drawText("Cliente: ${project.client.ifBlank { "—" }}".take(42), rect.left + 8f * scale, rect.top + 30f * scale, paint)
        canvas.drawText(project.address.ifBlank { project.city }.take(46), rect.left + 8f * scale, rect.top + 43f * scale, paint)

        paint.color = text
        paint.textSize = 7.8f * scale
        canvas.drawText("Diseñador: ${project.designer.ifBlank { "—" }}".take(28), col1 + 8f * scale, rect.top + 18f * scale, paint)
        canvas.drawText("Escala: ${project.scale.ifBlank { "1:50" }}", col1 + 8f * scale, rect.top + 34f * scale, paint)
        canvas.drawText("Unidad: ${project.unitOfMeasure.ifBlank { "m" }}", col1 + 8f * scale, rect.top + 47f * scale, paint)

        paint.color = primary
        paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        paint.textSize = 8f * scale
        canvas.drawText("ELECTROCAD", col2 + 8f * scale, rect.top + 18f * scale, paint)
        paint.color = muted
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        paint.textSize = 7.5f * scale
        canvas.drawText("Fecha: ${project.date.ifBlank { "—" }}", col2 + 8f * scale, rect.top + 34f * scale, paint)
        canvas.drawText(project.country.ifBlank { "Norma NEC" }.take(20), col2 + 8f * scale, rect.top + 47f * scale, paint)
    }

    fun drawTitleBlock(
        canvas: Canvas,
        project: Project,
        pageWidth: Float,
        pageHeight: Float,
        isDarkMode: Boolean,
        scale: Float = 1.0f
    ) {
        val paint = Paint().apply { isAntiAlias = true }
        val blockW = 220f * scale
        val blockH = 125f * scale
        val margin = 15f * scale
        val left = pageWidth - blockW - margin
        val top = pageHeight - blockH - margin
        val right = pageWidth - margin
        val bottom = pageHeight - margin

        paint.color = if (isDarkMode) 0xFF111A2E.toInt() else 0xFFFFFFFF.toInt()
        paint.style = Paint.Style.FILL
        canvas.drawRect(left, top, right, bottom, paint)

        paint.color = if (isDarkMode) 0xFF24324F.toInt() else 0xFF0F172A.toInt()
        paint.strokeWidth = 1.5f * scale
        paint.style = Paint.Style.STROKE
        canvas.drawRect(left, top, right, bottom, paint)

        canvas.drawLine(left, top + 25f * scale, right, top + 25f * scale, paint)
        canvas.drawLine(left, top + 50f * scale, right, top + 50f * scale, paint)
        canvas.drawLine(left, top + 75f * scale, right, top + 75f * scale, paint)
        canvas.drawLine(left + 110f * scale, top + 75f * scale, left + 110f * scale, bottom, paint)

        paint.style = Paint.Style.FILL
        paint.color = if (isDarkMode) 0xFF8DA2C0.toInt() else 0xFF526480.toInt()
        paint.textSize = 7f * scale

        canvas.drawText("PROYECTO:", left + 6f * scale, top + 9f * scale, paint)
        canvas.drawText("CLIENTE:", left + 6f * scale, top + 34f * scale, paint)
        canvas.drawText("UBICACIÓN:", left + 6f * scale, top + 59f * scale, paint)
        canvas.drawText("FECHA / ESCALA:", left + 6f * scale, top + 84f * scale, paint)
        canvas.drawText("PROYECTISTA:", left + 116f * scale, top + 84f * scale, paint)

        paint.color = if (isDarkMode) 0xFFE6EDF7.toInt() else 0xFF0F172A.toInt()
        paint.textSize = 10f * scale
        paint.isFakeBoldText = true

        canvas.drawText(project.name.take(30), left + 6f * scale, top + 21f * scale, paint)
        canvas.drawText(project.client.ifBlank { "N/A" }.take(30), left + 6f * scale, top + 46f * scale, paint)
        canvas.drawText("${project.city}, ${project.country}".trim(',', ' ').ifBlank { "N/A" }.take(30), left + 6f * scale, top + 71f * scale, paint)

        paint.textSize = 8f * scale
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        canvas.drawText("$dateStr  /  ${project.scale}", left + 6f * scale, top + 98f * scale, paint)
        val designerName = if (project.designer.isNotEmpty()) project.designer else "Instalador ElectroCAD"
        canvas.drawText(designerName.take(18), left + 116f * scale, top + 98f * scale, paint)
    }
}
