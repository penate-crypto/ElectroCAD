package com.example.ui.budget

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.*
import com.example.ui.cad.CadExporter
import java.io.File
import java.io.FileOutputStream
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*

object BudgetExporter {

    fun exportBudget(
        context: Context,
        project: Project,
        materials: List<ProjectMaterial>,
        labors: List<ProjectLabor>,
        config: ProjectBudgetConfig,
        format: String
    ) {
        try {
            val file = when (format.uppercase(Locale.ROOT)) {
                "PDF" -> generateBudgetPdf(context, project, materials, labors, config)
                "CSV" -> generateBudgetCsv(context, project, materials, labors, config)
                else -> {
                    Toast.makeText(context, "Formato no soportado", Toast.LENGTH_SHORT).show()
                    return
                }
            }

            if (file != null && file.exists()) {
                CadExporter.shareFile(context, file, format)
            } else {
                Toast.makeText(context, "Error al generar el archivo", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun generateBudgetPdf(
        context: Context,
        project: Project,
        materials: List<ProjectMaterial>,
        labors: List<ProjectLabor>,
        config: ProjectBudgetConfig
    ): File? {
        val pdfDoc = PdfDocument()
        val pageWidth = 842 // Landscape A4
        val pageHeight = 595

        var pageNum = 1

        // PAGE 1: PORTADA (COVER)
        val coverPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        val coverPage = pdfDoc.startPage(coverPageInfo)
        drawCoverPage(coverPage.canvas, project, config, pageWidth, pageHeight, pageNum, 1) // estimate total as we go
        pdfDoc.finishPage(coverPage)
        pageNum++

        // PAGE 2: MATERIALS BUDGET
        val matPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        val matPage = pdfDoc.startPage(matPageInfo)
        drawMaterialsTable(matPage.canvas, project, materials, config, pageWidth, pageHeight, pageNum)
        pdfDoc.finishPage(matPage)
        pageNum++

        // PAGE 3: LABOR BUDGET
        val labPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        val labPage = pdfDoc.startPage(labPageInfo)
        drawLaborTable(labPage.canvas, project, labors, config, pageWidth, pageHeight, pageNum)
        pdfDoc.finishPage(labPage)
        pageNum++

        // PAGE 4: GENERAL BUDGET SUMMARY
        val sumPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        val sumPage = pdfDoc.startPage(sumPageInfo)
        drawSummaryPage(sumPage.canvas, project, materials, labors, config, pageWidth, pageHeight, pageNum)
        pdfDoc.finishPage(sumPage)

        val cacheDir = File(context.cacheDir, "exports")
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val cleanName = project.name.replace("\\s+".toRegex(), "_")
        val file = File(cacheDir, "Presupuesto_${cleanName}.pdf")

        FileOutputStream(file).use { out ->
            pdfDoc.writeTo(out)
        }
        pdfDoc.close()
        return file
    }

    fun drawCoverPage(
        canvas: Canvas,
        project: Project,
        config: ProjectBudgetConfig,
        pageWidth: Int,
        pageHeight: Int,
        pageNum: Int,
        totalPages: Int
    ) {
        // Paints
        val primaryPaint = Paint().apply {
            color = 0xFF1A237E.toInt() // Indigo primary
            isAntiAlias = true
        }
        
        val bgPaint = Paint().apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)

        // Accent header bar
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 40f, primaryPaint)
        // Accent bottom bar
        canvas.drawRect(0f, (pageHeight - 20).toFloat(), pageWidth.toFloat(), pageHeight.toFloat(), primaryPaint)

        // Title and brand
        val titlePaint = Paint().apply {
            color = 0xFF1A237E.toInt()
            textSize = 28f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        canvas.drawText("REPORTE DE MATERIALES Y PRESUPUESTO ELÉCTRICO", 60f, 130f, titlePaint)

        val subTitlePaint = Paint().apply {
            color = 0xFF455A64.toInt()
            textSize = 14f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.ITALIC)
        }
        canvas.drawText("Documentación Profesional Generada por ElectroCAD Residencial", 60f, 160f, subTitlePaint)

        // Decorative horizontal rule
        val rulePaint = Paint().apply {
            color = 0xFFC5CAE9.toInt()
            strokeWidth = 3f
        }
        canvas.drawLine(60f, 180f, (pageWidth - 60).toFloat(), 180f, rulePaint)

        // Details Panel
        val labelPaint = Paint().apply {
            color = 0xFF3F51B5.toInt()
            textSize = 12f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }

        val textPaint = Paint().apply {
            color = 0xFF212121.toInt()
            textSize = 12f
            isAntiAlias = true
        }

        val col1X = 80f
        val col2X = 420f
        var currentY = 220f
        val lineSpacing = 32f

        canvas.drawText("INFORMACIÓN DEL PROYECTO", col1X, currentY, labelPaint)
        canvas.drawText("DETALLES DEL CLIENTE / DISEÑADOR", col2X, currentY, labelPaint)
        currentY += 24f
        canvas.drawLine(col1X, currentY - 14f, col1X + 220f, currentY - 14f, Paint().apply { color = 0xFFE0E0E0.toInt(); strokeWidth = 1f })
        canvas.drawLine(col2X, currentY - 14f, col2X + 220f, currentY - 14f, Paint().apply { color = 0xFFE0E0E0.toInt(); strokeWidth = 1f })

        // Row 1
        canvas.drawText("Nombre:", col1X, currentY, textPaint)
        canvas.drawText(project.name, col1X + 80f, currentY, Paint(textPaint).apply { typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD) })
        canvas.drawText("Cliente:", col2X, currentY, textPaint)
        canvas.drawText(project.client, col2X + 80f, currentY, Paint(textPaint).apply { typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD) })
        currentY += lineSpacing

        // Row 2
        canvas.drawText("Fecha:", col1X, currentY, textPaint)
        canvas.drawText(project.date, col1X + 80f, currentY, textPaint)
        canvas.drawText("Diseñador:", col2X, currentY, textPaint)
        canvas.drawText(if (project.designer.isNotEmpty()) project.designer else "Instalador ElectroCAD", col2X + 80f, currentY, textPaint)
        currentY += lineSpacing

        // Row 3
        canvas.drawText("Ubicación:", col1X, currentY, textPaint)
        val fullAddr = "${project.address}, ${project.city}, ${project.department}"
        canvas.drawText(if (fullAddr.length > 38) fullAddr.take(36) + "..." else fullAddr, col1X + 80f, currentY, textPaint)
        canvas.drawText("País:", col2X, currentY, textPaint)
        canvas.drawText(project.country, col2X + 80f, currentY, textPaint)
        currentY += lineSpacing + 20f

        // Observations Section
        if (config.observations.isNotEmpty() || project.observations.isNotEmpty()) {
            canvas.drawText("NOTAS Y OBSERVACIONES", col1X, currentY, labelPaint)
            currentY += 20f
            val obsText = if (config.observations.isNotEmpty()) config.observations else project.observations
            val chunks = obsText.chunked(100)
            chunks.take(4).forEach { chunk ->
                canvas.drawText(chunk, col1X, currentY, textPaint)
                currentY += 18f
            }
        }

        // Footer block
        val footerPaint = Paint().apply {
            color = 0xFF757575.toInt()
            textSize = 9f
            isAntiAlias = true
        }
        val genDateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        canvas.drawText("Generado el: $genDateStr - ElectroCAD Residencial", 60f, (pageHeight - 40).toFloat(), footerPaint)
        canvas.drawText("Página $pageNum", (pageWidth - 100).toFloat(), (pageHeight - 40).toFloat(), footerPaint)
    }

    fun drawMaterialsTable(
        canvas: Canvas,
        project: Project,
        materials: List<ProjectMaterial>,
        config: ProjectBudgetConfig,
        pageWidth: Int,
        pageHeight: Int,
        pageNum: Int
    ) {
        val bgPaint = Paint().apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)

        // Header
        val headerPaint = Paint().apply {
            color = 0xFF1A237E.toInt()
            textSize = 18f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        canvas.drawText("LISTADO Y PRESUPUESTO DE MATERIALES ELÉCTRICOS", 40f, 50f, headerPaint)

        val linePaint = Paint().apply {
            color = 0xFFB0BEC5.toInt()
            strokeWidth = 1.5f
        }
        canvas.drawLine(40f, 65f, (pageWidth - 40).toFloat(), 65f, linePaint)

        // Table headers
        val thPaint = Paint().apply {
            color = 0xFF37474F.toInt()
            textSize = 10f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }

        val textPaint = Paint().apply {
            color = 0xFF212121.toInt()
            textSize = 9.5f
            isAntiAlias = true
        }

        // Table layout columns
        val colCode = 45f
        val colDesc = 140f
        val colCat = 440f
        val colUnit = 550f
        val colQty = 610f
        val colPrice = 680f
        val colSub = 750f

        var currentY = 90f

        // Draw header row background
        val headerBgPaint = Paint().apply {
            color = 0xFFE8EAF6.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(40f, currentY - 14f, (pageWidth - 40).toFloat(), currentY + 6f, headerBgPaint)

        // Headers
        canvas.drawText("CÓDIGO", colCode, currentY, thPaint)
        canvas.drawText("DESCRIPCIÓN DEL MATERIAL", colDesc, currentY, thPaint)
        canvas.drawText("CATEGORÍA", colCat, currentY, thPaint)
        canvas.drawText("UNID.", colUnit, currentY, thPaint)
        canvas.drawText("CANT.", colQty, currentY, thPaint)
        canvas.drawText("PRECIO U.", colPrice, currentY, thPaint)
        canvas.drawText("SUBTOTAL", colSub, currentY, thPaint)

        currentY += 22f

        var totalMaterialsSum = 0.0

        // Filter & limit rows to fit single page, otherwise user can print detailed tables
        materials.take(18).forEach { mat ->
            val sub = mat.quantity * mat.priceUnit
            totalMaterialsSum += sub

            // Row background alternating
            if (materials.indexOf(mat) % 2 == 1) {
                canvas.drawRect(40f, currentY - 12f, (pageWidth - 40).toFloat(), currentY + 4f, Paint().apply { color = 0xFFF5F5F5.toInt() })
            }

            canvas.drawText(mat.code, colCode, currentY, textPaint)
            val desc = if (mat.description.length > 42) mat.description.take(40) + ".." else mat.description
            canvas.drawText(desc, colDesc, currentY, textPaint)
            canvas.drawText(mat.category, colCat, currentY, textPaint)
            canvas.drawText(mat.unit, colUnit, currentY, textPaint)
            canvas.drawText(String.format(Locale.US, "%.1f", mat.quantity), colQty, currentY, textPaint)
            canvas.drawText(String.format(Locale.US, "$%.2f", mat.priceUnit), colPrice, currentY, textPaint)
            canvas.drawText(String.format(Locale.US, "$%.2f", sub), colSub, currentY, textPaint)

            currentY += 20f
        }

        if (materials.size > 18) {
            canvas.drawText("... y ${materials.size - 18} materiales adicionales (ver listado completo en el sistema)", colDesc, currentY, Paint(textPaint).apply { typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.ITALIC) })
            currentY += 20f
        }

        // Subtotal materials box
        canvas.drawLine(40f, currentY - 10f, (pageWidth - 40).toFloat(), currentY - 10f, linePaint)
        val subPaint = Paint().apply {
            color = 0xFF1A237E.toInt()
            textSize = 11f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        val fullMatSubtotal = materials.sumOf { it.quantity * it.priceUnit }
        canvas.drawText(String.format(Locale.US, "SUBTOTAL MATERIALES: $%.2f", fullMatSubtotal), 540f, currentY + 10f, subPaint)

        // Footer info
        val footerPaint = Paint().apply {
            color = 0xFF757575.toInt()
            textSize = 9f
            isAntiAlias = true
        }
        canvas.drawText("Proyecto: ${project.name} - Cliente: ${project.client}", 40f, (pageHeight - 30).toFloat(), footerPaint)
        canvas.drawText("Página $pageNum", (pageWidth - 80).toFloat(), (pageHeight - 30).toFloat(), footerPaint)
    }

    fun drawLaborTable(
        canvas: Canvas,
        project: Project,
        labors: List<ProjectLabor>,
        config: ProjectBudgetConfig,
        pageWidth: Int,
        pageHeight: Int,
        pageNum: Int
    ) {
        val bgPaint = Paint().apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)

        // Header
        val headerPaint = Paint().apply {
            color = 0xFF1A237E.toInt()
            textSize = 18f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        canvas.drawText("PRESUPUESTO DE MANO DE OBRA ELÉCTRICA", 40f, 50f, headerPaint)

        val linePaint = Paint().apply {
            color = 0xFFB0BEC5.toInt()
            strokeWidth = 1.5f
        }
        canvas.drawLine(40f, 65f, (pageWidth - 40).toFloat(), 65f, linePaint)

        // Table headers
        val thPaint = Paint().apply {
            color = 0xFF37474F.toInt()
            textSize = 10f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }

        val textPaint = Paint().apply {
            color = 0xFF212121.toInt()
            textSize = 9.5f
            isAntiAlias = true
        }

        // Table columns
        val colCode = 45f
        val colDesc = 140f
        val colCat = 440f
        val colUnit = 550f
        val colQty = 610f
        val colPrice = 680f
        val colSub = 750f

        var currentY = 90f

        // Header bg
        val headerBgPaint = Paint().apply {
            color = 0xFFE8EAF6.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(40f, currentY - 14f, (pageWidth - 40).toFloat(), currentY + 6f, headerBgPaint)

        canvas.drawText("CÓDIGO", colCode, currentY, thPaint)
        canvas.drawText("ACTIVIDAD DE INSTALACIÓN ELÉCTRICA", colDesc, currentY, thPaint)
        canvas.drawText("CATEGORÍA", colCat, currentY, thPaint)
        canvas.drawText("UNID.", colUnit, currentY, thPaint)
        canvas.drawText("CANT.", colQty, currentY, thPaint)
        canvas.drawText("TARIFA U.", colPrice, currentY, thPaint)
        canvas.drawText("SUBTOTAL", colSub, currentY, thPaint)

        currentY += 22f

        var totalLaborSum = 0.0

        labors.take(18).forEach { lab ->
            val sub = lab.quantity * lab.rateUnit
            totalLaborSum += sub

            // Row bg alternating
            if (labors.indexOf(lab) % 2 == 1) {
                canvas.drawRect(40f, currentY - 12f, (pageWidth - 40).toFloat(), currentY + 4f, Paint().apply { color = 0xFFF5F5F5.toInt() })
            }

            canvas.drawText(lab.code, colCode, currentY, textPaint)
            val desc = if (lab.description.length > 42) lab.description.take(40) + ".." else lab.description
            canvas.drawText(desc, colDesc, currentY, textPaint)
            canvas.drawText(lab.category, colCat, currentY, textPaint)
            canvas.drawText(lab.unit, colUnit, currentY, textPaint)
            canvas.drawText(String.format(Locale.US, "%.1f", lab.quantity), colQty, currentY, textPaint)
            canvas.drawText(String.format(Locale.US, "$%.2f", lab.rateUnit), colPrice, currentY, textPaint)
            canvas.drawText(String.format(Locale.US, "$%.2f", sub), colSub, currentY, textPaint)

            currentY += 20f
        }

        if (labors.size > 18) {
            canvas.drawText("... y ${labors.size - 18} actividades adicionales (ver listado completo en el sistema)", colDesc, currentY, Paint(textPaint).apply { typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.ITALIC) })
            currentY += 20f
        }

        // Subtotal labor box
        canvas.drawLine(40f, currentY - 10f, (pageWidth - 40).toFloat(), currentY - 10f, linePaint)
        val subPaint = Paint().apply {
            color = 0xFF1A237E.toInt()
            textSize = 11f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        val fullLaborSubtotal = labors.sumOf { it.quantity * it.rateUnit }
        canvas.drawText(String.format(Locale.US, "SUBTOTAL MANO DE OBRA: $%.2f", fullLaborSubtotal), 530f, currentY + 10f, subPaint)

        // Footer info
        val footerPaint = Paint().apply {
            color = 0xFF757575.toInt()
            textSize = 9f
            isAntiAlias = true
        }
        canvas.drawText("Proyecto: ${project.name} - Instalador: ${if (project.designer.isNotEmpty()) project.designer else "Instalador ElectroCAD"}", 40f, (pageHeight - 30).toFloat(), footerPaint)
        canvas.drawText("Página $pageNum", (pageWidth - 80).toFloat(), (pageHeight - 30).toFloat(), footerPaint)
    }

    fun drawSummaryPage(
        canvas: Canvas,
        project: Project,
        materials: List<ProjectMaterial>,
        labors: List<ProjectLabor>,
        config: ProjectBudgetConfig,
        pageWidth: Int,
        pageHeight: Int,
        pageNum: Int
    ) {
        val bgPaint = Paint().apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)

        // Header
        val headerPaint = Paint().apply {
            color = 0xFF1A237E.toInt()
            textSize = 18f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        canvas.drawText("RESUMEN DE PRESUPUESTO GENERAL", 40f, 50f, headerPaint)

        val linePaint = Paint().apply {
            color = 0xFFB0BEC5.toInt()
            strokeWidth = 1.5f
        }
        canvas.drawLine(40f, 65f, (pageWidth - 40).toFloat(), 65f, linePaint)

        // Calculations
        val matSub = materials.sumOf { it.quantity * it.priceUnit }
        val labSub = labors.sumOf { it.quantity * it.rateUnit }
        val rawSubtotal = matSub + labSub

        val discountAmount = rawSubtotal * (config.discountPercent / 100.0)
        val discountedSubtotal = rawSubtotal - discountAmount
        val taxAmount = discountedSubtotal * (config.taxPercent / 100.0)
        val grandTotal = discountedSubtotal + taxAmount

        // Double column layout
        val col1X = 60f
        val col2X = 460f
        var currentY = 110f

        val labelPaint = Paint().apply {
            color = 0xFF3F51B5.toInt()
            textSize = 12f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }

        val textPaint = Paint().apply {
            color = 0xFF212121.toInt()
            textSize = 11f
            isAntiAlias = true
        }

        // Column 1: Financial breakdown Card
        canvas.drawText("RESUMEN ECONÓMICO", col1X, currentY, labelPaint)
        currentY += 24f

        // Draw a light grey card
        val cardPaint = Paint().apply {
            color = 0xFFF5F5F5.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(col1X, currentY - 14f, col1X + 350f, currentY + 180f, cardPaint)
        canvas.drawRect(col1X, currentY - 14f, col1X + 350f, currentY + 180f, Paint().apply { color = 0xFFE0E0E0.toInt(); style = Paint.Style.STROKE; strokeWidth = 1f })

        val itemSpacing = 28f
        var cardY = currentY + 12f
        val valColX = col1X + 220f

        canvas.drawText("Subtotal Materiales:", col1X + 20f, cardY, textPaint)
        canvas.drawText(String.format(Locale.US, "$%.2f", matSub), valColX, cardY, textPaint)
        cardY += itemSpacing

        canvas.drawText("Subtotal Mano de Obra:", col1X + 20f, cardY, textPaint)
        canvas.drawText(String.format(Locale.US, "$%.2f", labSub), valColX, cardY, textPaint)
        cardY += itemSpacing

        canvas.drawText("Subtotal Bruto:", col1X + 20f, cardY, Paint(textPaint).apply { typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD) })
        canvas.drawText(String.format(Locale.US, "$%.2f", rawSubtotal), valColX, cardY, Paint(textPaint).apply { typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD) })
        cardY += itemSpacing

        canvas.drawText(String.format(Locale.US, "Descuento (%.1f%%):", config.discountPercent), col1X + 20f, cardY, textPaint)
        canvas.drawText(String.format(Locale.US, "-$%.2f", discountAmount), valColX, cardY, Paint(textPaint).apply { color = 0xFFD32F2F.toInt() })
        cardY += itemSpacing

        canvas.drawText(String.format(Locale.US, "Impuestos (%.1f%%):", config.taxPercent), col1X + 20f, cardY, textPaint)
        canvas.drawText(String.format(Locale.US, "$%.2f", taxAmount), valColX, cardY, textPaint)
        cardY += itemSpacing + 8f

        canvas.drawLine(col1X + 15f, cardY - 12f, col1X + 335f, cardY - 12f, Paint().apply { color = 0xFFBDBDBD.toInt(); strokeWidth = 1f })

        canvas.drawText("TOTAL PROYECTO:", col1X + 20f, cardY, Paint(textPaint).apply { textSize = 14f; color = 0xFF1A237E.toInt(); typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD) })
        canvas.drawText(String.format(Locale.US, "$%.2f", grandTotal), valColX, cardY, Paint(textPaint).apply { textSize = 14f; color = 0xFF1A237E.toInt(); typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD) })


        // Column 2: Observations & Signatures
        var currentRightY = 110f
        canvas.drawText("REVISIÓN Y FIRMAS", col2X, currentRightY, labelPaint)
        currentRightY += 30f

        canvas.drawText("El presente presupuesto tiene una validez de 30 días", col2X, currentRightY, textPaint)
        currentRightY += 18f
        canvas.drawText("a partir de la fecha de emisión. Únicamente incluye", col2X, currentRightY, textPaint)
        currentRightY += 18f
        canvas.drawText("las actividades eléctricas especificadas. No incluye", col2X, currentRightY, textPaint)
        currentRightY += 18f
        canvas.drawText("obra civil, albañilería ni acabados.", col2X, currentRightY, textPaint)

        // Signature lines
        currentRightY += 90f
        canvas.drawLine(col2X, currentRightY, col2X + 140f, currentRightY, Paint().apply { color = 0xFF212121.toInt(); strokeWidth = 1f })
        canvas.drawLine(col2X + 180f, currentRightY, col2X + 320f, currentRightY, Paint().apply { color = 0xFF212121.toInt(); strokeWidth = 1f })
        
        currentRightY += 14f
        canvas.drawText("Firma Diseñador", col2X + 25f, currentRightY, Paint(textPaint).apply { textSize = 9f })
        canvas.drawText("Firma Cliente", col2X + 215f, currentRightY, Paint(textPaint).apply { textSize = 9f })

        // Footer info
        val footerPaint = Paint().apply {
            color = 0xFF757575.toInt()
            textSize = 9f
            isAntiAlias = true
        }
        canvas.drawText("ElectroCAD Residencial - Generación de Documentación y Presupuestos", 40f, (pageHeight - 30).toFloat(), footerPaint)
        canvas.drawText("Página $pageNum", (pageWidth - 80).toFloat(), (pageHeight - 30).toFloat(), footerPaint)
    }

    private fun generateBudgetCsv(
        context: Context,
        project: Project,
        materials: List<ProjectMaterial>,
        labors: List<ProjectLabor>,
        config: ProjectBudgetConfig
    ): File? {
        val cacheDir = File(context.cacheDir, "exports")
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val cleanName = project.name.replace("\\s+".toRegex(), "_")
        val file = File(cacheDir, "Presupuesto_${cleanName}.csv")

        val writer = FileWriter(file)
        
        // Project metadata
        writer.append("REPORTE DE MATERIALES Y PRESUPUESTO ELÉCTRICO\n")
        writer.append("Generado por,ElectroCAD Residencial\n")
        writer.append("Proyecto,${project.name}\n")
        writer.append("Cliente,${project.client}\n")
        writer.append("Dirección,${project.address}, ${project.city}, ${project.department}\n")
        writer.append("Diseñador,${if (project.designer.isNotEmpty()) project.designer else "Instalador ElectroCAD"}\n")
        writer.append("Fecha,${project.date}\n")
        writer.append("\n")

        // Materials Section
        writer.append("LISTA DE MATERIALES ELÉCTRICOS\n")
        writer.append("Código,Categoría,Descripción,Unidad,Cantidad,Precio Unitario,Subtotal\n")
        materials.forEach { mat ->
            val sub = mat.quantity * mat.priceUnit
            writer.append("${mat.code},${mat.category},\"${mat.description}\",${mat.unit},${String.format(Locale.US, "%.1f", mat.quantity)},${String.format(Locale.US, "%.2f", mat.priceUnit)},${String.format(Locale.US, "%.2f", sub)}\n")
        }
        val matSub = materials.sumOf { it.quantity * it.priceUnit }
        writer.append(",,,,Total Materiales,,${String.format(Locale.US, "%.2f", matSub)}\n")
        writer.append("\n")

        // Labor Section
        writer.append("MANO DE OBRA ELÉCTRICA\n")
        writer.append("Código,Categoría,Descripción,Unidad,Cantidad,Tarifa Unitaria,Subtotal\n")
        labors.forEach { lab ->
            val sub = lab.quantity * lab.rateUnit
            writer.append("${lab.code},${lab.category},\"${lab.description}\",${lab.unit},${String.format(Locale.US, "%.1f", lab.quantity)},${String.format(Locale.US, "%.2f", lab.rateUnit)},${String.format(Locale.US, "%.2f", sub)}\n")
        }
        val labSub = labors.sumOf { it.quantity * it.rateUnit }
        writer.append(",,,,Total Mano de Obra,,${String.format(Locale.US, "%.2f", labSub)}\n")
        writer.append("\n")

        // General Summary
        val subtotalGeneral = matSub + labSub
        val discountVal = subtotalGeneral * (config.discountPercent / 100.0)
        val subtotalDiscounted = subtotalGeneral - discountVal
        val taxVal = subtotalDiscounted * (config.taxPercent / 100.0)
        val totalFinal = subtotalDiscounted + taxVal

        writer.append("RESUMEN ECONÓMICO GENERAL\n")
        writer.append("Concepto,Monto\n")
        writer.append("Subtotal Materiales,${String.format(Locale.US, "%.2f", matSub)}\n")
        writer.append("Subtotal Mano de Obra,${String.format(Locale.US, "%.2f", labSub)}\n")
        writer.append("Subtotal Bruto,${String.format(Locale.US, "%.2f", subtotalGeneral)}\n")
        writer.append("Descuento (${config.discountPercent}%),-${String.format(Locale.US, "%.2f", discountVal)}\n")
        writer.append("Impuestos (${config.taxPercent}%),${String.format(Locale.US, "%.2f", taxVal)}\n")
        writer.append("TOTAL DEL PROYECTO,${String.format(Locale.US, "%.2f", totalFinal)}\n")

        if (config.observations.isNotEmpty()) {
            writer.append("\n")
            writer.append("Observaciones,\"${config.observations}\"\n")
        }

        writer.flush()
        writer.close()
        return file
    }
}
