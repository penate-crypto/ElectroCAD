package com.example.ui.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.*
import com.example.ui.cad.CadPlanRenderer
import com.example.ui.cad.LayerState
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Single unified PDF generator shared across Plan, Load Schedule, Budget, and Full Project Delivery.
 * All documents render with identical template, color palette, typography, creator attribution, and pagination.
 */
object UnifiedPdfRenderer {

    private fun todayDate(): String =
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())

    private fun safeBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        return try {
            val f = File(path)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Renders a crisp live preview Bitmap of Page 1 for the "Personalizar PDF" dialog.
     */
    fun renderPreviewBitmap(
        style: PdfStyle,
        documentTitle: String,
        documentSubtitle: String,
        clientName: String = "Cliente Ejemplo"
    ): Bitmap {
        val pageW = style.resolvedPageWidth
        val pageH = style.resolvedPageHeight
        val scale = 420f / maxOf(pageW, pageH).toFloat()
        val bmpW = (pageW * scale).toInt().coerceAtLeast(180)
        val bmpH = (pageH * scale).toInt().coerceAtLeast(180)
        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.save()
        canvas.scale(scale, scale)
        drawCoverPage(
            canvas = canvas,
            style = style,
            docTitle = documentTitle,
            docSubtitle = documentSubtitle,
            client = clientName,
            address = "Proyecto Eléctrico Residencial",
            date = todayDate(),
            metaPairs = listOf(
                "Plantilla" to style.template.title,
                "Hoja" to "${style.pageSize.title} · ${style.orientation.title}"
            ),
            pageNum = 1,
            totalPages = 3
        )
        canvas.restore()
        return bmp
    }

    // ==================== COVER PAGE ====================

    fun drawCoverPage(
        canvas: Canvas,
        style: PdfStyle,
        docTitle: String,
        docSubtitle: String,
        client: String,
        address: String,
        date: String,
        metaPairs: List<Pair<String, String>>,
        pageNum: Int,
        totalPages: Int
    ) {
        val w = style.resolvedPageWidth.toFloat()
        val h = style.resolvedPageHeight.toFloat()
        val m = style.margins.points
        val palette = style.resolvedPalette
        val isTech = style.template == PdfTemplate.TECHNICAL

        val bgColor = if (isTech) 0xFF0B1220.toInt() else Color.WHITE
        val textPrimary = if (isTech) 0xFFE6EDF7.toInt() else 0xFF0F172A.toInt()
        val textSecondary = if (isTech) 0xFF8DA2C0.toInt() else 0xFF475569.toInt()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Background
        paint.style = Paint.Style.FILL
        paint.color = bgColor
        canvas.drawRect(0f, 0f, w, h, paint)

        when (style.template) {
            PdfTemplate.TECHNICAL -> {
                // Blueprint subtle grid
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.6f
                paint.color = 0xFF16223A.toInt()
                var gx = 0f
                while (gx <= w) {
                    canvas.drawLine(gx, 0f, gx, h, paint)
                    gx += 28f
                }
                var gy = 0f
                while (gy <= h) {
                    canvas.drawLine(0f, gy, w, gy, paint)
                    gy += 28f
                }
                // Double technical frame
                paint.color = palette.secondaryInt
                paint.strokeWidth = 2.0f
                canvas.drawRect(m, m, w - m, h - m, paint)
                paint.strokeWidth = 0.8f
                canvas.drawRect(m + 5f, m + 5f, w - m - 5f, h - m - 5f, paint)
            }
            PdfTemplate.CLASSIC -> {
                // Top primary band + full frame
                paint.style = Paint.Style.FILL
                paint.color = palette.primaryInt
                canvas.drawRect(0f, 0f, w, 96f, paint)
                paint.color = palette.secondaryInt
                canvas.drawRect(0f, 96f, w, 102f, paint)
                paint.style = Paint.Style.STROKE
                paint.color = palette.borderInt
                paint.strokeWidth = 1.5f
                canvas.drawRect(m, m + 82f, w - m, h - m, paint)
            }
            PdfTemplate.MODERN -> {
                // Left accent sidebar
                paint.style = Paint.Style.FILL
                paint.color = palette.primaryInt
                canvas.drawRect(0f, 0f, m + 34f, h, paint)
                paint.color = palette.secondaryInt
                canvas.drawRect(m + 34f, 0f, m + 40f, h, paint)
            }
            PdfTemplate.MINIMAL -> {
                // Crisp top hairline
                paint.style = Paint.Style.FILL
                paint.color = palette.primaryInt
                canvas.drawRect(m, m, m + 90f, m + 4f, paint)
            }
        }

        val contentLeft = when (style.template) {
            PdfTemplate.MODERN -> m + 64f
            else -> m + 20f
        }
        val contentRight = w - m - 20f

        // Optional Logo
        val logoBmp = safeBitmap(style.creatorLogoPath)
        if (logoBmp != null) {
            val maxLogoW = 92f
            val maxLogoH = 54f
            val ratio = minOf(maxLogoW / logoBmp.width, maxLogoH / logoBmp.height)
            val lw = logoBmp.width * ratio
            val lh = logoBmp.height * ratio
            val logoTop = if (style.template == PdfTemplate.CLASSIC) 20f else m + 16f
            canvas.drawBitmap(
                logoBmp,
                null,
                RectF(contentRight - lw, logoTop, contentRight, logoTop + lh),
                paint
            )
        }

        // Brand tag
        val brandY = if (style.template == PdfTemplate.CLASSIC) 56f else m + 46f
        paint.style = Paint.Style.FILL
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.textSize = 14f
        paint.color = when (style.template) {
            PdfTemplate.CLASSIC -> Color.WHITE
            PdfTemplate.TECHNICAL -> palette.secondaryInt
            else -> palette.primaryInt
        }
        val brandText = style.creatorCompany.ifBlank { "ELECTROCAD · INGENIERÍA ELÉCTRICA" }.uppercase(Locale.ROOT)
        canvas.drawText(brandText, contentLeft, brandY, paint)

        // Document Title
        val titleStartY = if (style.template == PdfTemplate.CLASSIC) 168f else h * 0.30f
        paint.textSize = 28f
        paint.color = textPrimary
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        canvas.drawText(docTitle.take(46), contentLeft, titleStartY, paint)

        // Subtitle
        paint.textSize = 14f
        paint.color = if (isTech) palette.secondaryInt else palette.primaryInt
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        canvas.drawText(docSubtitle.take(72), contentLeft, titleStartY + 26f, paint)

        // Metadata Card
        val cardTop = titleStartY + 52f
        val allMeta = buildList {
            if (client.isNotBlank()) add("Cliente" to client)
            if (address.isNotBlank()) add("Dirección" to address)
            add("Fecha" to date.ifBlank { todayDate() })
            addAll(metaPairs)
        }
        val cardHeight = (allMeta.size * 24f + 24f).coerceAtMost(h - cardTop - m - 105f)
        paint.style = Paint.Style.FILL
        paint.color = if (isTech) 0xFF111A2E.toInt() else palette.surfaceInt
        canvas.drawRoundRect(RectF(contentLeft, cardTop, contentRight, cardTop + cardHeight), 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = if (isTech) 0xFF24324F.toInt() else palette.borderInt
        canvas.drawRoundRect(RectF(contentLeft, cardTop, contentRight, cardTop + cardHeight), 8f, 8f, paint)

        var rowY = cardTop + 26f
        paint.style = Paint.Style.FILL
        allMeta.forEach { (k, v) ->
            if (rowY < cardTop + cardHeight - 8f) {
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                paint.textSize = 10.5f
                paint.color = textSecondary
                canvas.drawText("$k:", contentLeft + 14f, rowY, paint)

                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                paint.color = textPrimary
                canvas.drawText(v.take(64), contentLeft + 110f, rowY, paint)
                rowY += 23f
            }
        }

        // Creator Attribution & Optional Signature Block
        val creatorBlockY = h - m - 84f
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.textSize = 11f
        paint.color = textPrimary
        val creatorName = style.creatorName.ifBlank { "Profesional Eléctrico" }
        canvas.drawText("Elaborado por: $creatorName", contentLeft, creatorBlockY, paint)

        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        paint.textSize = 9.5f
        paint.color = textSecondary
        val subLine = listOf(style.creatorTitle, style.creatorLicense.takeIf { it.isNotBlank() }?.let { "Reg. $it" })
            .filterNotNull()
            .filter { it.isNotBlank() }
            .joinToString(" · ")
        if (subLine.isNotBlank()) {
            canvas.drawText(subLine, contentLeft, creatorBlockY + 15f, paint)
        }
        if (style.creatorContact.isNotBlank()) {
            canvas.drawText(style.creatorContact, contentLeft, creatorBlockY + 29f, paint)
        }

        val sigBmp = safeBitmap(style.creatorSignaturePath)
        if (sigBmp != null) {
            val sigW = 110f
            val sigH = 40f
            canvas.drawBitmap(
                sigBmp,
                null,
                RectF(contentRight - sigW, creatorBlockY - 12f, contentRight, creatorBlockY - 12f + sigH),
                paint
            )
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.8f
            paint.color = textSecondary
            canvas.drawLine(contentRight - sigW, creatorBlockY + 32f, contentRight, creatorBlockY + 32f, paint)
        }

        drawFooter(canvas, style, date.ifBlank { todayDate() }, pageNum, totalPages)
    }

    // ==================== HEADER / FOOTER / TABLE PRIMITIVES ====================

    fun drawPageHeader(
        canvas: Canvas,
        style: PdfStyle,
        sectionTitle: String,
        subtitle: String
    ): Float {
        val w = style.resolvedPageWidth.toFloat()
        val m = style.margins.points
        val palette = style.resolvedPalette
        val isTech = style.template == PdfTemplate.TECHNICAL
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Background
        paint.style = Paint.Style.FILL
        paint.color = if (isTech) 0xFF0B1220.toInt() else Color.WHITE
        canvas.drawRect(0f, 0f, w, style.resolvedPageHeight.toFloat(), paint)

        val headerBottom = m + 46f
        when (style.template) {
            PdfTemplate.CLASSIC -> {
                paint.color = palette.primaryInt
                canvas.drawRect(m, m, w - m, headerBottom, paint)
                paint.color = Color.WHITE
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                paint.textSize = 14f
                canvas.drawText(sectionTitle, m + 12f, m + 20f, paint)
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                paint.textSize = 9.5f
                canvas.drawText(subtitle.take(86), m + 12f, m + 36f, paint)
            }
            PdfTemplate.MODERN -> {
                paint.color = palette.surfaceInt
                canvas.drawRoundRect(RectF(m, m, w - m, headerBottom), 6f, 6f, paint)
                paint.color = palette.primaryInt
                canvas.drawRect(m, m, m + 5f, headerBottom, paint)
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                paint.textSize = 14f
                canvas.drawText(sectionTitle, m + 14f, m + 20f, paint)
                paint.color = 0xFF475569.toInt()
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                paint.textSize = 9.5f
                canvas.drawText(subtitle.take(86), m + 14f, m + 36f, paint)
            }
            PdfTemplate.MINIMAL -> {
                paint.color = 0xFF0F172A.toInt()
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                paint.textSize = 15f
                canvas.drawText(sectionTitle, m, m + 18f, paint)
                paint.color = 0xFF64748B.toInt()
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                paint.textSize = 9.5f
                canvas.drawText(subtitle.take(86), m, m + 33f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.2f
                paint.color = palette.primaryInt
                canvas.drawLine(m, headerBottom - 4f, w - m, headerBottom - 4f, paint)
            }
            PdfTemplate.TECHNICAL -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.2f
                paint.color = palette.secondaryInt
                canvas.drawRect(m, m, w - m, style.resolvedPageHeight.toFloat() - m, paint)
                paint.style = Paint.Style.FILL
                paint.color = 0xFF111A2E.toInt()
                canvas.drawRect(m + 1f, m + 1f, w - m - 1f, headerBottom, paint)
                paint.color = palette.secondaryInt
                paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                paint.textSize = 13f
                canvas.drawText(sectionTitle.uppercase(Locale.ROOT), m + 12f, m + 20f, paint)
                paint.color = 0xFF8DA2C0.toInt()
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                paint.textSize = 9.5f
                canvas.drawText(subtitle.take(86), m + 12f, m + 36f, paint)
            }
        }

        // Small logo in header right if available
        val logo = safeBitmap(style.creatorLogoPath)
        if (logo != null) {
            val ratio = minOf(64f / logo.width, 32f / logo.height)
            val lw = logo.width * ratio
            val lh = logo.height * ratio
            canvas.drawBitmap(logo, null, RectF(w - m - lw - 8f, m + 7f, w - m - 8f, m + 7f + lh), paint)
        }

        return headerBottom + 14f
    }

    fun drawFooter(
        canvas: Canvas,
        style: PdfStyle,
        date: String,
        pageNum: Int,
        totalPages: Int
    ) {
        val w = style.resolvedPageWidth.toFloat()
        val h = style.resolvedPageHeight.toFloat()
        val m = style.margins.points
        val isTech = style.template == PdfTemplate.TECHNICAL
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val lineY = h - m - 18f

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.8f
        paint.color = if (isTech) 0xFF24324F.toInt() else style.resolvedPalette.borderInt
        canvas.drawLine(m, lineY, w - m, lineY, paint)

        paint.style = Paint.Style.FILL
        paint.textSize = 8.5f
        paint.color = if (isTech) 0xFF8DA2C0.toInt() else 0xFF64748B.toInt()
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

        val creator = style.creatorName.ifBlank { "ElectroCAD" }
        canvas.drawText("Elaborado por $creator · $date", m + 4f, h - m - 5f, paint)

        val pageLabel = "Página $pageNum de $totalPages"
        val tw = paint.measureText(pageLabel)
        canvas.drawText(pageLabel, w - m - tw - 4f, h - m - 5f, paint)
    }

    fun drawStyledTable(
        canvas: Canvas,
        style: PdfStyle,
        headers: List<String>,
        rows: List<List<String>>,
        weights: List<Float>,
        startY: Float,
        maxY: Float
    ): Float {
        val m = style.margins.points
        val tableW = style.resolvedPageWidth.toFloat() - m * 2f
        val palette = style.resolvedPalette
        val isTech = style.template == PdfTemplate.TECHNICAL
        val totalWeight = weights.sum().coerceAtLeast(1f)
        val colWidths = weights.map { tableW * (it / totalWeight) }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var y = startY
        val headerH = 22f
        val rowH = 18f

        // Header row
        paint.style = Paint.Style.FILL
        paint.color = if (isTech) 0xFF16223A.toInt() else palette.primaryInt
        canvas.drawRect(m, y, m + tableW, y + headerH, paint)

        paint.color = if (isTech) palette.secondaryInt else Color.WHITE
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.textSize = 8.5f
        var x = m
        headers.forEachIndexed { idx, text ->
            canvas.drawText(text, x + 5f, y + 14.5f, paint)
            x += colWidths[idx]
        }
        y += headerH

        // Data rows
        rows.forEachIndexed { rowIdx, row ->
            if (y + rowH > maxY) return y
            if (rowIdx % 2 == 1) {
                paint.style = Paint.Style.FILL
                paint.color = if (isTech) 0xFF111A2E.toInt() else palette.surfaceInt
                canvas.drawRect(m, y, m + tableW, y + rowH, paint)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.5f
            paint.color = if (isTech) 0xFF24324F.toInt() else palette.borderInt
            canvas.drawRect(m, y, m + tableW, y + rowH, paint)

            paint.style = Paint.Style.FILL
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            paint.textSize = 8.2f
            paint.color = if (isTech) 0xFFE6EDF7.toInt() else 0xFF0F172A.toInt()
            var cx = m
            row.forEachIndexed { colIdx, cell ->
                val maxChars = ((colWidths[colIdx] - 8f) / 4.8f).toInt().coerceAtLeast(4)
                val display = if (cell.length > maxChars) cell.take(maxChars - 1) + "…" else cell
                canvas.drawText(display, cx + 5f, y + 12.5f, paint)
                cx += colWidths[colIdx]
            }
            y += rowH
        }
        return y + 10f
    }

    // ==================== 1. PLAN PDF ====================

    fun generatePlanPdf(
        context: Context,
        plan: Project,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        settings: AppSettings,
        style: PdfStyle
    ): File {
        val pdf = PdfDocument()
        val w = style.resolvedPageWidth
        val h = style.resolvedPageHeight
        val isDarkCanvas = style.template == PdfTemplate.TECHNICAL

        val pageInfo = PdfDocument.PageInfo.Builder(w, h, 1).create()
        val page = pdf.startPage(pageInfo)
        drawPlanPage(page.canvas, plan, elements, layerSettings, settings, style, isDarkCanvas, 1, 1)
        pdf.finishPage(page)

        return savePdf(context, pdf, "Plano_${sanitize(plan.name)}.pdf")
    }

    private fun drawPlanPage(
        canvas: Canvas,
        plan: Project,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        settings: AppSettings,
        style: PdfStyle,
        isDarkCanvas: Boolean,
        pageNum: Int,
        totalPages: Int
    ) {
        val w = style.resolvedPageWidth
        val h = style.resolvedPageHeight
        val m = style.margins.points.toInt()
        val palette = style.resolvedPalette

        val bg = Paint().apply {
            color = if (isDarkCanvas) 0xFF0B1220.toInt() else Color.WHITE
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = 1.6f
            color = if (isDarkCanvas) palette.secondaryInt else palette.primaryInt
        }
        canvas.drawRect(m.toFloat(), m.toFloat(), (w - m).toFloat(), (h - m - 22).toFloat(), borderPaint)

        val legendW = (w * 0.23f).coerceIn(135f, 195f)
        val titleBlockH = 56f
        val planRect = Rect(
            m + 8,
            m + 8,
            (w - m - legendW - 10).toInt(),
            (h - m - titleBlockH - 30).toInt()
        )
        CadPlanRenderer.drawPlanToNativeCanvas(
            canvas = canvas,
            bounds = planRect,
            elements = elements,
            layerSettings = layerSettings,
            isDarkMode = isDarkCanvas,
            settings = settings,
            project = plan
        )

        val legendRect = RectF(
            planRect.right + 6f,
            m + 8f,
            (w - m - 8).toFloat(),
            (h - m - titleBlockH - 30).toFloat()
        )
        CadPlanRenderer.drawSymbolLegend(
            canvas = canvas,
            rect = legendRect,
            elements = elements,
            isDarkMode = isDarkCanvas,
            settings = settings
        )

        val tbRect = RectF(
            m + 8f,
            (h - m - titleBlockH - 24).toFloat(),
            (w - m - 8).toFloat(),
            (h - m - 24).toFloat()
        )
        val titledPlan = plan.copy(
            designer = style.creatorName.ifBlank { plan.designer }
        )
        CadPlanRenderer.drawTitleBlock(canvas, tbRect, titledPlan, isDarkCanvas)
        drawFooter(canvas, style, plan.date.ifBlank { todayDate() }, pageNum, totalPages)
    }

    // ==================== 2. LOAD SCHEDULE PDF ====================

    fun generateLoadSchedulePdf(
        context: Context,
        schedule: LoadSchedule,
        circuits: List<LoadCircuit>,
        style: PdfStyle
    ): File {
        val pdf = PdfDocument()
        val w = style.resolvedPageWidth
        val h = style.resolvedPageHeight
        val pageInfo = PdfDocument.PageInfo.Builder(w, h, 1).create()
        val page = pdf.startPage(pageInfo)
        drawLoadSchedulePage(page.canvas, schedule, circuits, style, 1, 1)
        pdf.finishPage(page)
        return savePdf(context, pdf, "CuadroCarga_${sanitize(schedule.name)}.pdf")
    }

    private fun drawLoadSchedulePage(
        canvas: Canvas,
        schedule: LoadSchedule,
        circuits: List<LoadCircuit>,
        style: PdfStyle,
        pageNum: Int,
        totalPages: Int
    ) {
        val m = style.margins.points
        val h = style.resolvedPageHeight.toFloat()
        val systemLabel = if (schedule.systemType == "TRIFASICO") "Trifásico 208/120V" else "Monofásico 120/240V"
        val subtitle = "${schedule.name.ifBlank { "Cuadro de Carga" }} · Cliente: ${schedule.client.ifBlank { "N/A" }} · $systemLabel · Tablero ${schedule.cabinetSize} esp. (${schedule.mainBreakerBrand})"

        var y = drawPageHeader(canvas, style, "Cuadro de Carga y Balance de Fases", subtitle)

        val headers = listOf("Cto", "Esp", "Polos", "V", "Hilos", "Carga (VA)", "Fase A (A)", "Fase B (A)", "Breaker", "Calibre", "Descripción")
        val weights = listOf(0.7f, 0.5f, 0.6f, 0.65f, 0.6f, 1.0f, 0.9f, 0.9f, 0.95f, 0.95f, 2.3f)
        val rows = circuits.map { c ->
            listOf(
                c.circuitNumber,
                c.spacesOccupied.toString(),
                "${c.poles}P",
                "${c.voltage}V",
                c.numWires.toString(),
                String.format(Locale.US, "%.0f", c.installedLoad),
                String.format(Locale.US, "%.2f", c.ampsPhaseA),
                String.format(Locale.US, "%.2f", c.ampsPhaseB),
                c.breakerSize,
                c.conductorSize,
                c.description
            )
        }

        y = drawStyledTable(canvas, style, headers, rows, weights, y, h - m - 110f)

        // Totals Summary Box
        val totalInstalled = circuits.sumOf { it.installedLoad.toDouble() }
        val reserve = totalInstalled * (schedule.reservePercent / 100.0)
        val totalWithReserve = totalInstalled + reserve
        val demandVA = totalWithReserve * schedule.demandFactor
        val ampsA = circuits.sumOf { it.ampsPhaseA.toDouble() }
        val ampsB = circuits.sumOf { it.ampsPhaseB.toDouble() }
        val maxPhase = maxOf(ampsA, ampsB)
        val unbalance = if (maxPhase > 0) (abs(ampsA - ampsB) / maxPhase) * 100.0 else 0.0

        val isTech = style.template == PdfTemplate.TECHNICAL
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val boxRect = RectF(m, y, style.resolvedPageWidth - m, minOf(y + 68f, h - m - 26f))
        paint.style = Paint.Style.FILL
        paint.color = if (isTech) 0xFF111A2E.toInt() else style.resolvedPalette.surfaceInt
        canvas.drawRoundRect(boxRect, 6f, 6f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = if (isTech) 0xFF24324F.toInt() else style.resolvedPalette.borderInt
        canvas.drawRoundRect(boxRect, 6f, 6f, paint)

        paint.style = Paint.Style.FILL
        paint.textSize = 9.2f
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.color = if (isTech) style.resolvedPalette.secondaryInt else style.resolvedPalette.primaryInt
        canvas.drawText(
            String.format(
                Locale.US,
                "Carga Instalada: %.0f VA  |  Reserva (%.0f%%): %.0f VA  |  Demanda (FD %.2f): %.0f VA",
                totalInstalled, schedule.reservePercent, reserve, schedule.demandFactor, demandVA
            ),
            m + 10f, boxRect.top + 22f, paint
        )
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        paint.color = if (isTech) 0xFFE6EDF7.toInt() else 0xFF0F172A.toInt()
        canvas.drawText(
            String.format(
                Locale.US,
                "Corriente Fase A: %.2f A  |  Fase B: %.2f A  |  Desbalance: %.1f%%  |  Instalación: %s",
                ampsA, ampsB, unbalance, if (schedule.isEmbedded) "Empotrado" else "Superficial"
            ),
            m + 10f, boxRect.top + 44f, paint
        )

        drawFooter(canvas, style, schedule.date.ifBlank { todayDate() }, pageNum, totalPages)
    }

    // ==================== 3. BUDGET PDF ====================

    fun generateBudgetPdf(
        context: Context,
        budget: Budget,
        materials: List<ProjectMaterial>,
        labors: List<ProjectLabor>,
        style: PdfStyle
    ): File {
        val pdf = PdfDocument()
        val w = style.resolvedPageWidth
        val h = style.resolvedPageHeight
        val totalPages = 4

        // Page 1: Cover
        pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create()).also { page ->
            drawCoverPage(
                canvas = page.canvas,
                style = style,
                docTitle = "Presupuesto Eléctrico",
                docSubtitle = budget.name.ifBlank { "Cotización de Materiales y Mano de Obra" },
                client = budget.client,
                address = budget.address,
                date = budget.date.ifBlank { todayDate() },
                metaPairs = listOf(
                    "Moneda" to budget.currency,
                    "Validez" to "${budget.validityDays} días",
                    "IVA / Impuesto" to String.format(Locale.US, "%.1f%%", budget.taxPercent)
                ),
                pageNum = 1,
                totalPages = totalPages
            )
            pdf.finishPage(page)
        }

        // Page 2: Materials
        pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 2).create()).also { page ->
            drawMaterialsPage(page.canvas, budget, materials, style, 2, totalPages)
            pdf.finishPage(page)
        }

        // Page 3: Labor
        pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 3).create()).also { page ->
            drawLaborPage(page.canvas, budget, labors, style, 3, totalPages)
            pdf.finishPage(page)
        }

        // Page 4: Summary
        pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 4).create()).also { page ->
            drawBudgetSummaryPage(page.canvas, budget, materials, labors, style, 4, totalPages)
            pdf.finishPage(page)
        }

        return savePdf(context, pdf, "Presupuesto_${sanitize(budget.name)}.pdf")
    }

    private fun drawMaterialsPage(
        canvas: Canvas,
        budget: Budget,
        materials: List<ProjectMaterial>,
        style: PdfStyle,
        pageNum: Int,
        totalPages: Int
    ) {
        val m = style.margins.points
        val h = style.resolvedPageHeight.toFloat()
        val y = drawPageHeader(
            canvas, style,
            "Presupuesto de Materiales",
            "${budget.name} · Cliente: ${budget.client.ifBlank { "N/A" }} · Moneda: ${budget.currency}"
        )
        val headers = listOf("Código", "Descripción", "Categoría", "Unidad", "Cant.", "P. Unit.", "Subtotal")
        val weights = listOf(1.1f, 3.2f, 1.4f, 0.7f, 0.8f, 1.0f, 1.1f)
        val rows = materials.map { item ->
            val sub = item.quantity * item.priceUnit
            listOf(
                item.code,
                item.description,
                item.category,
                item.unit,
                String.format(Locale.US, "%.2f", item.quantity),
                String.format(Locale.US, "$%.2f", item.priceUnit),
                String.format(Locale.US, "$%.2f", sub)
            )
        }
        drawStyledTable(canvas, style, headers, rows, weights, y, h - m - 34f)
        drawFooter(canvas, style, budget.date.ifBlank { todayDate() }, pageNum, totalPages)
    }

    private fun drawLaborPage(
        canvas: Canvas,
        budget: Budget,
        labors: List<ProjectLabor>,
        style: PdfStyle,
        pageNum: Int,
        totalPages: Int
    ) {
        val m = style.margins.points
        val h = style.resolvedPageHeight.toFloat()
        val y = drawPageHeader(
            canvas, style,
            "Presupuesto de Mano de Obra",
            "${budget.name} · Cliente: ${budget.client.ifBlank { "N/A" }} · Moneda: ${budget.currency}"
        )
        val headers = listOf("Código", "Actividad", "Categoría", "Unidad", "Cant.", "Tarifa", "Subtotal")
        val weights = listOf(1.1f, 3.2f, 1.5f, 0.7f, 0.8f, 1.0f, 1.1f)
        val rows = labors.map { item ->
            val sub = item.quantity * item.rateUnit
            listOf(
                item.code,
                item.description,
                item.category,
                item.unit,
                String.format(Locale.US, "%.2f", item.quantity),
                String.format(Locale.US, "$%.2f", item.rateUnit),
                String.format(Locale.US, "$%.2f", sub)
            )
        }
        drawStyledTable(canvas, style, headers, rows, weights, y, h - m - 34f)
        drawFooter(canvas, style, budget.date.ifBlank { todayDate() }, pageNum, totalPages)
    }

    private fun drawBudgetSummaryPage(
        canvas: Canvas,
        budget: Budget,
        materials: List<ProjectMaterial>,
        labors: List<ProjectLabor>,
        style: PdfStyle,
        pageNum: Int,
        totalPages: Int
    ) {
        val m = style.margins.points
        val h = style.resolvedPageHeight.toFloat()
        var y = drawPageHeader(
            canvas, style,
            "Resumen Económico del Presupuesto",
            "${budget.name} · Validez: ${budget.validityDays} días · Moneda: ${budget.currency}"
        )

        val matSub = materials.sumOf { it.quantity * it.priceUnit }
        val wasteAmt = matSub * (budget.wastePercent / 100.0)
        val laborSub = labors.sumOf { it.quantity * it.rateUnit }
        val gross = matSub + wasteAmt + laborSub
        val discountAmt = gross * (budget.discountPercent / 100.0)
        val taxable = gross - discountAmt
        val taxAmt = taxable * (budget.taxPercent / 100.0)
        val grandTotal = taxable + taxAmt

        val rows = listOf(
            listOf("Subtotal Materiales (${materials.size} partidas)", String.format(Locale.US, "$%.2f", matSub)),
            listOf("Desperdicio / Imprevistos (${String.format(Locale.US, "%.1f", budget.wastePercent)}%)", String.format(Locale.US, "$%.2f", wasteAmt)),
            listOf("Subtotal Mano de Obra (${labors.size} partidas)", String.format(Locale.US, "$%.2f", laborSub)),
            listOf("Descuento (${String.format(Locale.US, "%.1f", budget.discountPercent)}%)", String.format(Locale.US, "-$%.2f", discountAmt)),
            listOf("Impuestos / IVA (${String.format(Locale.US, "%.1f", budget.taxPercent)}%)", String.format(Locale.US, "$%.2f", taxAmt)),
            listOf("TOTAL GENERAL (${budget.currency})", String.format(Locale.US, "$%.2f", grandTotal))
        )
        y = drawStyledTable(canvas, style, listOf("Concepto", "Monto"), rows, listOf(3.5f, 1.5f), y, h - m - 110f)

        if (budget.observations.isNotBlank()) {
            val isTech = style.template == PdfTemplate.TECHNICAL
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 9.5f
                color = if (isTech) 0xFFE6EDF7.toInt() else 0xFF334155.toInt()
            }
            canvas.drawText("Notas y condiciones: ${budget.observations.take(120)}", m + 4f, y + 14f, paint)
        }

        drawFooter(canvas, style, budget.date.ifBlank { todayDate() }, pageNum, totalPages)
    }

    // ==================== 4. COMPLETE PROJECT DELIVERABLE PDF ====================

    fun generateProjectDeliveryPdf(
        context: Context,
        project: ElectricalProject,
        plan: Project?,
        elements: List<CadElement>,
        schedule: LoadSchedule?,
        circuits: List<LoadCircuit>,
        budget: Budget?,
        materials: List<ProjectMaterial>,
        labors: List<ProjectLabor>,
        settings: AppSettings,
        style: PdfStyle
    ): File {
        val pdf = PdfDocument()
        val w = style.resolvedPageWidth
        val h = style.resolvedPageHeight
        val isDarkCanvas = style.template == PdfTemplate.TECHNICAL

        val hasPlan = plan != null
        val hasSchedule = schedule != null
        val hasBudget = budget != null

        // Calculate exact page numbers for the Table of Contents
        var cursor = 1
        val coverPageNum = cursor++
        val tocPageNum = cursor++
        val planPageNum = if (hasPlan) cursor++ else null
        val schedulePageNum = if (hasSchedule) cursor++ else null
        val matPageNum = if (hasBudget) cursor++ else null
        val labPageNum = if (hasBudget) cursor++ else null
        val sumPageNum = if (hasBudget) cursor++ else null
        val totalPages = cursor - 1

        // 1. Cover
        pdf.startPage(PdfDocument.PageInfo.Builder(w, h, coverPageNum).create()).also { page ->
            drawCoverPage(
                canvas = page.canvas,
                style = style,
                docTitle = project.name,
                docSubtitle = "Entrega Integral de Proyecto Eléctrico Residencial",
                client = project.client,
                address = listOf(project.address, project.city, project.country).filter { it.isNotBlank() }.joinToString(", "),
                date = project.date.ifBlank { todayDate() },
                metaPairs = listOf(
                    "Escala" to project.scale,
                    "Elementos en plano" to "${elements.size}",
                    "Circuitos en tablero" to "${circuits.size}",
                    "Partidas presupuesto" to "${materials.size + labors.size}"
                ),
                pageNum = coverPageNum,
                totalPages = totalPages
            )
            pdf.finishPage(page)
        }

        // 2. Table of Contents
        pdf.startPage(PdfDocument.PageInfo.Builder(w, h, tocPageNum).create()).also { page ->
            val y = drawPageHeader(
                page.canvas, style,
                "Índice de Contenido",
                "${project.name} · Documento unificado generado con ElectroCAD"
            )
            val tocRows = buildList {
                add(listOf("01", "Portada del Proyecto", "Pág. $coverPageNum"))
                add(listOf("02", "Índice de Contenido", "Pág. $tocPageNum"))
                planPageNum?.let { add(listOf("03", "Plano Eléctrico Unifilar y Cuadro de Simbología", "Pág. $it")) }
                schedulePageNum?.let { add(listOf("04", "Cuadro de Carga y Balance de Fases", "Pág. $it")) }
                matPageNum?.let { add(listOf("05", "Presupuesto de Materiales", "Pág. $it")) }
                labPageNum?.let { add(listOf("06", "Presupuesto de Mano de Obra", "Pág. $it")) }
                sumPageNum?.let { add(listOf("07", "Resumen Económico Final", "Pág. $it")) }
            }
            drawStyledTable(
                page.canvas, style,
                listOf("Sección", "Documento", "Página"),
                tocRows,
                listOf(0.8f, 4.0f, 1.0f),
                y + 10f,
                h - style.margins.points - 40f
            )
            drawFooter(page.canvas, style, project.date.ifBlank { todayDate() }, tocPageNum, totalPages)
            pdf.finishPage(page)
        }

        // 3. Plan + Symbol Legend
        if (plan != null && planPageNum != null) {
            pdf.startPage(PdfDocument.PageInfo.Builder(w, h, planPageNum).create()).also { page ->
                drawPlanPage(page.canvas, plan, elements, emptyMap(), settings, style, isDarkCanvas, planPageNum, totalPages)
                pdf.finishPage(page)
            }
        }

        // 4. Load Schedule
        if (schedule != null && schedulePageNum != null) {
            pdf.startPage(PdfDocument.PageInfo.Builder(w, h, schedulePageNum).create()).also { page ->
                drawLoadSchedulePage(page.canvas, schedule, circuits, style, schedulePageNum, totalPages)
                pdf.finishPage(page)
            }
        }

        // 5-7. Budget
        if (budget != null && matPageNum != null && labPageNum != null && sumPageNum != null) {
            pdf.startPage(PdfDocument.PageInfo.Builder(w, h, matPageNum).create()).also { page ->
                drawMaterialsPage(page.canvas, budget, materials, style, matPageNum, totalPages)
                pdf.finishPage(page)
            }
            pdf.startPage(PdfDocument.PageInfo.Builder(w, h, labPageNum).create()).also { page ->
                drawLaborPage(page.canvas, budget, labors, style, labPageNum, totalPages)
                pdf.finishPage(page)
            }
            pdf.startPage(PdfDocument.PageInfo.Builder(w, h, sumPageNum).create()).also { page ->
                drawBudgetSummaryPage(page.canvas, budget, materials, labors, style, sumPageNum, totalPages)
                pdf.finishPage(page)
            }
        }

        return savePdf(context, pdf, "Entrega_${sanitize(project.name)}.pdf")
    }

    private fun savePdf(context: Context, pdf: PdfDocument, filename: String): File {
        val cacheDir = File(context.cacheDir, "exports")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val file = File(cacheDir, filename)
        FileOutputStream(file).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
        return file
    }

    private fun sanitize(name: String): String =
        name.ifBlank { "ElectroCAD" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
}
