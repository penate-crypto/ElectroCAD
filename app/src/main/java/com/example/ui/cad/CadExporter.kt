package com.example.ui.cad

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.*
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileOutputStream
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object CadExporter {

    fun exportPlan(
        context: Context,
        project: Project,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        isDarkMode: Boolean,
        format: String
    ) {
        try {
            val file = when (format.uppercase(Locale.ROOT)) {
                "PDF" -> generatePdf(context, project, elements, layerSettings, isDarkMode)
                "PNG" -> generatePng(context, project, elements, layerSettings, isDarkMode)
                "SVG" -> generateSvg(context, project, elements, layerSettings, isDarkMode)
                else -> {
                    Toast.makeText(context, "Formato no soportado", Toast.LENGTH_SHORT).show()
                    return
                }
            }

            if (file != null && file.exists()) {
                shareFile(context, file, format)
            } else {
                Toast.makeText(context, "Error al generar el archivo", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    fun shareFile(context: Context, file: File, format: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val mimeType = when (format.uppercase(Locale.ROOT)) {
            "PDF" -> "application/pdf"
            "PNG" -> "image/png"
            "SVG" -> "image/svg+xml"
            else -> "*/*"
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Plano: " + file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        
        context.startActivity(Intent.createChooser(intent, "Compartir Plano Eléctrico (${format.uppercase()})"))
    }

    private fun generatePng(
        context: Context,
        project: Project,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        isDarkMode: Boolean
    ): File? {
        val width = 2400
        val height = 1800
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Draw Background
        val bgPaint = Paint().apply {
            color = if (isDarkMode) 0xFF121316.toInt() else 0xFFF5F5F5.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Shift and Scale elements to center them in the 2400x1800 export bitmap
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

        val hasValidBounds = minX != Float.MAX_VALUE && minY != Float.MAX_VALUE && maxX != -Float.MAX_VALUE && maxY != -Float.MAX_VALUE
        val finalMinX = if (hasValidBounds) minX else 0f
        val finalMinY = if (hasValidBounds) minY else 0f
        val contentWidth = if (hasValidBounds && maxX > minX) maxX - minX else 800f
        val contentHeight = if (hasValidBounds && maxY > minY) maxY - minY else 600f
        
        val targetWidth = width - 400f // leave right-side margins for block
        val targetHeight = height - 200f // leave bottom margins

        val scaleX = targetWidth / contentWidth
        val scaleY = targetHeight / contentHeight
        val scaleFactor = minOf(scaleX, scaleY).coerceIn(0.2f, 8.0f)

        val offsetX = (100f + targetWidth / 2f) - (finalMinX + contentWidth / 2f) * scaleFactor
        val offsetY = (100f + targetHeight / 2f) - (finalMinY + contentHeight / 2f) * scaleFactor

        // Draw Elements
        drawElementsOnNativeCanvas(canvas, elements, layerSettings, isDarkMode, offsetX, offsetY, scaleFactor, project)

        // Draw Title Block (Carátula profesional de Plano) at the bottom right
        drawTitleBlock(canvas, project, width.toFloat(), height.toFloat(), isDarkMode)

        // Save file to cache
        val cacheDir = File(context.cacheDir, "exports")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        
        val cleanName = project.name.replace("\\s+".toRegex(), "_")
        val file = File(cacheDir, "Plano_${cleanName}.png")
        
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    private fun generatePdf(
        context: Context,
        project: Project,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        isDarkMode: Boolean
    ): File? {
        val pdfDoc = PdfDocument()
        
        // A4 page size in PostScript points: 842 x 595 (Landscape A4)
        val pageWidth = 842
        val pageHeight = 595

        // Fetch Budget and Materials database information
        val db = AppDatabase.getDatabase(context)
        val repo = CadRepository(db)
        val budgetConfig = runBlocking {
            try { repo.getBudgetConfig(project.id).firstOrNull() } catch (e: Exception) { null }
        }
        val includeBudget = budgetConfig?.includeInGeneralExport == true
        val materials = if (includeBudget) {
            runBlocking { try { repo.getMaterialsForProject(project.id).firstOrNull() } catch (e: Exception) { null } } ?: emptyList()
        } else emptyList()
        val labors = if (includeBudget) {
            runBlocking { try { repo.getLaborForProject(project.id).firstOrNull() } catch (e: Exception) { null } } ?: emptyList()
        } else emptyList()
        val hasBudget = includeBudget && (materials.isNotEmpty() || labors.isNotEmpty())

        // Compute conduit groupings and sort them first to get accurate page count
        val conduits = elements.filter { it.type == "CONDUIT" }
        val conduitLabels = CadCanvasDrawer.getConduitLabels(elements)
        val uniqueConfigsMap = conduits.groupBy { elem ->
            val sortedCables = elem.conduitCables.split(";").filter { it.isNotBlank() }.sorted().joinToString(";")
            val type = if (elem.tag.isNotEmpty()) elem.tag else "PVC"
            val size = if (elem.description.isNotEmpty()) elem.description else "1/2\""
            ConduitConfig(type, size, sortedCables)
        }
        val sortedConfigs = uniqueConfigsMap.entries.sortedBy { entry ->
            val firstId = entry.value.firstOrNull()?.id ?: 0L
            conduitLabels[firstId] ?: "Z"
        }

        // Simulate pagination of conduit table rows
        val canalPages = mutableListOf<List<Map.Entry<ConduitConfig, List<CadElement>>>>()
        var currentCanalList = mutableListOf<Map.Entry<ConduitConfig, List<CadElement>>>()
        var simulatedY = 318f // Page 2 of tech specs starts drawing rows at 318f (after details & component summary)

        sortedConfigs.forEach { entry ->
            val cablesStrRaw = entry.key.cablesStr
            val parsedCables = cablesStrRaw.split(";").filter { it.isNotBlank() }
            val cableGroupsSize = parsedCables.groupBy { it }.size
            val rowHeight = maxOf(24f, cableGroupsSize * 14f + 8f)

            if (simulatedY + rowHeight > 530f) {
                canalPages.add(currentCanalList)
                currentCanalList = mutableListOf()
                simulatedY = 118f // Continuation pages start drawing rows at 118f
            }
            currentCanalList.add(entry)
            simulatedY += rowHeight
        }
        if (currentCanalList.isNotEmpty() || canalPages.isEmpty()) {
            canalPages.add(currentCanalList)
        }

        val totalPages = if (hasBudget) {
            2 + canalPages.size + 4 // 1 cover, 1 plan, canalPages.size tech, 1 load schedule, 3 budget pages
        } else {
            2 + canalPages.size
        }

        var currentPageNum = 1

        // PAGE 1: COVER (PORTADA) - If budget is included in general export
        if (hasBudget) {
            val coverPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create()
            val coverPage = pdfDoc.startPage(coverPageInfo)
            com.example.ui.budget.BudgetExporter.drawCoverPage(coverPage.canvas, project, budgetConfig ?: ProjectBudgetConfig(projectId = project.id), pageWidth, pageHeight, currentPageNum, totalPages)
            pdfDoc.finishPage(coverPage)
            currentPageNum++
        }
        
        // PAGE 1 (or 2): PLAN LAYOUT
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create()
        val page = pdfDoc.startPage(pageInfo)
        val canvas = page.canvas

        // Draw Background
        val bgPaint = Paint().apply {
            color = if (isDarkMode) 0xFF121316.toInt() else 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)

        // Fit elements inside the 842x595 PDF Page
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

        val hasValidBounds = minX != Float.MAX_VALUE && minY != Float.MAX_VALUE && maxX != -Float.MAX_VALUE && maxY != -Float.MAX_VALUE
        val finalMinX = if (hasValidBounds) minX else 0f
        val finalMinY = if (hasValidBounds) minY else 0f
        val contentWidth = if (hasValidBounds && maxX > minX) maxX - minX else 800f
        val contentHeight = if (hasValidBounds && maxY > minY) maxY - minY else 600f

        // Scaling factor to fit elements neatly leaving margins for the title block
        val targetWidth = pageWidth - 200f // leave 200pt right-side space for professional block
        val targetHeight = pageHeight - 80f
        
        val scaleX = targetWidth / contentWidth
        val scaleY = targetHeight / contentHeight
        val scaleFactor = minOf(scaleX, scaleY).coerceIn(0.2f, 8.0f)

        val offsetX = (40f + targetWidth / 2f) - (finalMinX + contentWidth / 2f) * scaleFactor
        val offsetY = (40f + targetHeight / 2f) - (finalMinY + contentHeight / 2f) * scaleFactor

        drawElementsOnNativeCanvas(canvas, elements, layerSettings, isDarkMode, offsetX, offsetY, scaleFactor, project)

        // Draw Professional Blueprint Stamp Block
        drawTitleBlock(canvas, project, pageWidth.toFloat(), pageHeight.toFloat(), isDarkMode)

        pdfDoc.finishPage(page)
        currentPageNum++

        // ---------------- PAGES FOR TECHNICAL REPORT & CONDUIT SPECIFICATIONS ----------------
        // Setup base paint styles
        val headerPaint = Paint().apply {
            color = 0xFF1A237E.toInt() // Indigo primary
            textSize = 20f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }

        val subtitlePaint = Paint().apply {
            color = 0xFF455A64.toInt() // Blue grey secondary
            textSize = 10f
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = 0xFFB0BEC5.toInt()
            strokeWidth = 1.5f
        }

        val labelPaint = Paint().apply {
            color = 0xFF37474F.toInt()
            textSize = 10f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }

        val valuePaint = Paint().apply {
            color = 0xFF212121.toInt()
            textSize = 10f
            isAntiAlias = true
        }

        val footerPaint = Paint().apply {
            color = 0xFF78909C.toInt()
            textSize = 9f
            isAntiAlias = true
        }

        canalPages.forEachIndexed { pageIndex, rowList ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create()
            val pageObj = pdfDoc.startPage(pageInfo)
            val canvas = pageObj.canvas

            // Fill white background
            val bgPaintWhite = Paint().apply {
                color = 0xFFFFFFFF.toInt()
                style = Paint.Style.FILL
            }
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaintWhite)

            if (pageIndex == 0) {
                // First page of project info: has details, component summary, and starts the conduit table
                canvas.drawText("REPORTE TÉCNICO Y CUADRO DE CANALIZACIONES", 40f, 50f, headerPaint)
                canvas.drawText("ElectroCAD Residencial v5.0.0 - Documentación Automatizada de Proyecto", 40f, 70f, subtitlePaint)
                canvas.drawLine(40f, 85f, (pageWidth - 40).toFloat(), 85f, linePaint)

                // ---------------- SECTION 1: PROJECT DETAILS (LEFT COLUMN) ----------------
                var y = 115f
                canvas.drawText("INFORMACIÓN DEL PROYECTO", 40f, y, labelPaint)
                canvas.drawLine(40f, y + 5f, 350f, y + 5f, linePaint)
                
                y += 20f
                canvas.drawText("Proyecto:", 40f, y, labelPaint)
                canvas.drawText(project.name, 120f, y, valuePaint)
                
                y += 18f
                canvas.drawText("Cliente:", 40f, y, labelPaint)
                canvas.drawText(if (project.client.isNotEmpty()) project.client else "N/A", 120f, y, valuePaint)

                y += 18f
                canvas.drawText("Código:", 40f, y, labelPaint)
                canvas.drawText("#${project.id}", 120f, y, valuePaint)

                y += 18f
                canvas.drawText("Ubicación:", 40f, y, labelPaint)
                val locationStr = if (project.address.isNotEmpty()) {
                    if (project.city.isNotEmpty()) "${project.address}, ${project.city}" else project.address
                } else "No especificada"
                canvas.drawText(locationStr, 120f, y, valuePaint)

                y += 18f
                canvas.drawText("Fecha:", 40f, y, labelPaint)
                canvas.drawText(if (project.date.isNotEmpty()) project.date else "Generada hoy", 120f, y, valuePaint)

                y += 18f
                canvas.drawText("Diseñador:", 40f, y, labelPaint)
                val designerName = if (project.designer.isNotEmpty()) project.designer else "Instalador ElectroCAD"
                canvas.drawText(designerName, 120f, y, valuePaint)

                // ---------------- SECTION 2: COMPONENT SUMMARY (RIGHT COLUMN) ----------------
                val rightColX = 400f
                var yr = 115f
                canvas.drawText("RESUMEN DE COMPONENTES (CANTIDADES)", rightColX, yr, labelPaint)
                canvas.drawLine(rightColX, yr + 5f, (pageWidth - 40).toFloat(), yr + 5f, linePaint)
                
                // Count symbols
                val symbols = elements.filter { it.type == "SYMBOL" }
                val symbolCounts = symbols.groupingBy { 
                    when (it.symbolType.uppercase(Locale.ROOT)) {
                        "LAMP", "LED_LAMP" -> "Luminarias de Techo / LED"
                        "REFLECTOR" -> "Reflectores Exteriores"
                        "EMERGENCY_LAMP" -> "Lámparas de Emergencia"
                        "CEILING_FAN" -> "Ventiladores de Techo"
                        "OUTLET_SIMPLE" -> "Tomas Corriente Simples"
                        "OUTLET_DOUBLE" -> "Tomas Corriente Dobles"
                        "OUTLET_GFCI" -> "Tomas de Protección GFCI"
                        "OUTLET_240V" -> "Tomas de Fuerza 240V"
                        "METER" -> "Medidor Principal de Energía"
                        "MAIN_PANEL" -> "Tablero de Distribución (QO)"
                        "SWITCH_BOX" -> "Cajas de Interruptores de Pared"
                        "SWITCH_SIMPLE" -> "Interruptores Simples"
                        "SWITCH_DOUBLE" -> "Interruptores Dobles"
                        "SWITCH_TRIPLE" -> "Interruptores Triples"
                        "SWITCH_3WAY" -> "Interruptores de 3-Vías"
                        "SWITCH_4WAY" -> "Interruptores de 4-Vías"
                        else -> if (it.name.isNotEmpty()) it.name else "Símbolo Eléctrico"
                    }
                }.eachCount()

                yr += 20f
                if (symbolCounts.isEmpty()) {
                    canvas.drawText("No se han colocado símbolos eléctricos en este plano.", rightColX, yr, valuePaint)
                } else {
                    symbolCounts.entries.sortedByDescending { it.value }.take(10).forEach { (symName, count) ->
                        canvas.drawText("• $symName:", rightColX, yr, valuePaint)
                        canvas.drawText("$count ud.", (pageWidth - 100).toFloat(), yr, labelPaint)
                        yr += 16f
                    }
                }

                // ---------------- SECTION 3: AUTOMATIC CONDUIT CONFIGURATIONS TABLE (BOTTOM) ----------------
                val tableY = 280f
                canvas.drawText("CUADRO DE CANALIZACIONES Y CONDUCTORES (NEC)", 40f, tableY, labelPaint)
                canvas.drawLine(40f, tableY + 5f, (pageWidth - 40).toFloat(), tableY + 5f, linePaint)

                // Draw Table Header
                val headerBgPaint = Paint().apply {
                    color = 0xFFECEFF1.toInt()
                    style = Paint.Style.FILL
                }
                canvas.drawRect(40f, tableY + 12f, (pageWidth - 40).toFloat(), tableY + 32f, headerBgPaint)

                canvas.drawText("Cód.", 45f, tableY + 26f, labelPaint)
                canvas.drawText("Ducto / Diámetro", 80f, tableY + 26f, labelPaint)
                canvas.drawText("Longitud", 180f, tableY + 26f, labelPaint)
                canvas.drawText("Conductores y Calibres (Detalle Completo)", 250f, tableY + 26f, labelPaint)
                canvas.drawText("Llenado NEC (40%)", 685f, tableY + 26f, labelPaint)

                var rowY = tableY + 38f
                if (rowList.isEmpty()) {
                    canvas.drawText("No se han diseñado canalizaciones (ductos) en este plano.", 40f, rowY + 15f, valuePaint)
                } else {
                    drawCanalRows(canvas, rowList, rowY, conduitLabels, project)
                }
            } else {
                // Continuation page for conduit table
                canvas.drawText("CUADRO DE CANALIZACIONES Y CONDUCTORES (CONTINUACIÓN)", 40f, 50f, headerPaint)
                canvas.drawText("Detalle de canalizaciones continuado de la página anterior", 40f, 70f, subtitlePaint)
                canvas.drawLine(40f, 85f, (pageWidth - 40).toFloat(), 85f, linePaint)

                val tableY = 80f
                val headerBgPaint = Paint().apply {
                    color = 0xFFECEFF1.toInt()
                    style = Paint.Style.FILL
                }
                canvas.drawRect(40f, tableY + 12f, (pageWidth - 40).toFloat(), tableY + 32f, headerBgPaint)

                canvas.drawText("Cód.", 45f, tableY + 26f, labelPaint)
                canvas.drawText("Ducto / Diámetro", 80f, tableY + 26f, labelPaint)
                canvas.drawText("Longitud", 180f, tableY + 26f, labelPaint)
                canvas.drawText("Conductores y Calibres (Detalle Completo)", 250f, tableY + 26f, labelPaint)
                canvas.drawText("Llenado NEC (40%)", 685f, tableY + 26f, labelPaint)

                var rowY = tableY + 38f
                drawCanalRows(canvas, rowList, rowY, conduitLabels, project)
            }

            // Draw Page Footer
            canvas.drawText("Generado por ElectroCAD Residencial - Página $currentPageNum de $totalPages", 40f, (pageHeight - 30).toFloat(), footerPaint)
            pdfDoc.finishPage(pageObj)
            currentPageNum++
        }

        // ---------------- PAGE 3: CUADRO DE CARGAS Y ANÁLISIS DE TABLERO ----------------
        val page3Info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create()
        val page3 = pdfDoc.startPage(page3Info)
        val canvas3 = page3.canvas

        // Background Page 3
        val bg3Paint = Paint().apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        canvas3.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bg3Paint)

        // Title Page 3
        canvas3.drawText("CUADRO DE CARGAS Y ANÁLISIS DE TABLERO", 40f, 50f, headerPaint)
        canvas3.drawText("Cálculos y dimensionamientos automáticos según Código Eléctrico Nacional (NEC)", 40f, 70f, subtitlePaint)
        val designerName = if (project.designer.isNotEmpty()) project.designer else "Instalador ElectroCAD"
        canvas3.drawText("Diseñador: $designerName", 580f, 70f, labelPaint)
        canvas3.drawLine(40f, 85f, (pageWidth - 40).toFloat(), 85f, linePaint)

        // Fetch Load Schedule Data Blockingly
        val schedule = runBlocking {
            try {
                repo.getScheduleForProject(project.id).firstOrNull()
            } catch (e: Exception) {
                null
            }
        } ?: LoadSchedule(projectId = project.id)

        val circuits = runBlocking {
            try {
                repo.getCircuitsForProject(project.id).firstOrNull()
            } catch (e: Exception) {
                null
            }
        } ?: emptyList()

        // Calculations
        val totalLoad = circuits.sumOf { it.installedLoad.toDouble() }.toFloat()
        val reservePercent = schedule.reservePercent
        val reserveVA = totalLoad * (reservePercent / 100f)
        val totalWithReserve = totalLoad + reserveVA
        val demandFactor = schedule.demandFactor
        val totalDemandVA = totalWithReserve * demandFactor
        val totalDemandCurrent = totalDemandVA / 240f

        val phaseAAmps = circuits.sumOf { it.ampsPhaseA.toDouble() }.toFloat()
        val phaseBAmps = circuits.sumOf { it.ampsPhaseB.toDouble() }.toFloat()
        val phaseAVA = phaseAAmps * 120f
        val phaseBVA = phaseBAmps * 120f

        val maxVal = maxOf(phaseAVA, phaseBVA)
        val desbalancePercent = if (maxVal > 0f) {
            (kotlin.math.abs(phaseAVA - phaseBVA) / maxVal) * 100f
        } else {
            0f
        }

        val occupiedSpaces = circuits.sumOf { it.spacesOccupied }
        val recommendations = computeRecommendations(totalDemandCurrent, occupiedSpaces)

        // Render Load Circuits Table on Page 3
        var table3Y = 100f
        canvas3.drawText("TABLA DE CIRCUITOS DE DISTRIBUCIÓN", 40f, table3Y, labelPaint)
        table3Y += 8f

        val cols = listOf("Circuito", "Descripción", "Poles", "Volt.", "Hilos", "Carga (VA)", "Fase A (A)", "Fase B (A)", "Breaker", "Conductor", "Color", "Marca")
        val colWidths = listOf(50f, 130f, 40f, 40f, 40f, 65f, 60f, 60f, 60f, 70f, 50f, 65f)
        val tableBgPaint = Paint().apply {
            color = 0xFFECEFF1.toInt()
            style = Paint.Style.FILL
        }
        val gridPaint = Paint().apply {
            color = 0xFFD1D1D1.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val boldPaint = Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 9.5f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        val textPaint = Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 9f
            isAntiAlias = true
        }

        var startX = 40f
        canvas3.drawRect(startX, table3Y, startX + colWidths.sum(), table3Y + 20f, tableBgPaint)
        canvas3.drawRect(startX, table3Y, startX + colWidths.sum(), table3Y + 20f, gridPaint)

        var curX = startX
        cols.forEachIndexed { idx, col ->
            canvas3.drawText(col, curX + 4f, table3Y + 14f, boldPaint)
            curX += colWidths[idx]
        }

        table3Y += 20f

        // Render first 14 circuits
        val circuitsToRender = circuits.sortedBy { it.orderIndex }.take(14)
        circuitsToRender.forEach { c ->
            canvas3.drawRect(startX, table3Y, startX + colWidths.sum(), table3Y + 16f, gridPaint)
            curX = startX

            val rowValues = listOf(
                "C-${c.circuitNumber}",
                if (c.description.length > 22) c.description.take(20) + ".." else c.description,
                c.poles.toString(),
                "${c.voltage}V",
                "${c.numWires}H",
                "${c.installedLoad.toInt()} VA",
                "${c.ampsPhaseA} A",
                "${c.ampsPhaseB} A",
                c.breakerSize,
                c.conductorSize,
                c.conductorColor,
                c.breakerBrand
            )

            rowValues.forEachIndexed { idx, valStr ->
                canvas3.drawText(valStr, curX + 4f, table3Y + 12f, textPaint)
                curX += colWidths[idx]
            }
            table3Y += 16f
        }

        if (circuits.size > 14) {
            canvas3.drawText("* Se muestran los primeros 14 de ${circuits.size} circuitos creados.", 40f, table3Y + 12f, subtitlePaint)
            table3Y += 16f
        }

        // Section for Results
        table3Y += 14f
        canvas3.drawText("RESULTADOS TÉCNICOS Y ESPECIFICACIONES DE ACOMETIDA RECOMENDADA", 40f, table3Y, labelPaint)
        table3Y += 6f

        // Draw Left Box (Totals)
        canvas3.drawRect(40f, table3Y, 400f, table3Y + 110f, tableBgPaint)
        canvas3.drawRect(40f, table3Y, 400f, table3Y + 110f, gridPaint)

        canvas3.drawText("Carga Instalada Total:", 50f, table3Y + 18f, textPaint)
        canvas3.drawText(String.format(Locale.US, "%.1f VA", totalLoad), 250f, table3Y + 18f, boldPaint)

        canvas3.drawText("Reserva (${reservePercent.toInt()}%):", 50f, table3Y + 34f, textPaint)
        canvas3.drawText(String.format(Locale.US, "%.1f VA", reserveVA), 250f, table3Y + 34f, boldPaint)

        canvas3.drawText("Carga Total + Reserva:", 50f, table3Y + 50f, textPaint)
        canvas3.drawText(String.format(Locale.US, "%.1f VA", totalWithReserve), 250f, table3Y + 50f, boldPaint)

        canvas3.drawText("Factor de Demanda:", 50f, table3Y + 66f, textPaint)
        canvas3.drawText(String.format(Locale.US, "%.2f", demandFactor), 250f, table3Y + 66f, boldPaint)

        canvas3.drawText("Demanda Total Calculada:", 50f, table3Y + 82f, boldPaint)
        canvas3.drawText(String.format(Locale.US, "%.1f VA", totalDemandVA), 250f, table3Y + 82f, boldPaint)

        canvas3.drawText("Desbalance de Fases:", 50f, table3Y + 98f, textPaint)
        canvas3.drawText(String.format(Locale.US, "%.1f %%", desbalancePercent), 250f, table3Y + 98f, boldPaint)

        // Draw Right Box (Acometida Recommendations)
        canvas3.drawRect(420f, table3Y, (pageWidth - 40).toFloat(), table3Y + 110f, tableBgPaint)
        canvas3.drawRect(420f, table3Y, (pageWidth - 40).toFloat(), table3Y + 110f, gridPaint)

        canvas3.drawText("Tipo de Servicio:", 430f, table3Y + 18f, textPaint)
        canvas3.drawText(recommendations.serviceType, 610f, table3Y + 18f, boldPaint)

        canvas3.drawText("Breaker Principal (Main):", 430f, table3Y + 34f, textPaint)
        canvas3.drawText(recommendations.mainBreaker, 610f, table3Y + 34f, boldPaint)

        canvas3.drawText("Tamaño del Tablero:", 430f, table3Y + 50f, textPaint)
        canvas3.drawText("${schedule.cabinetSize} Espacios (Rec: ${recommendations.cabinetSize})", 610f, table3Y + 50f, boldPaint)

        canvas3.drawText("Acometida Calibre:", 430f, table3Y + 66f, textPaint)
        canvas3.drawText(recommendations.feederConductorSize, 610f, table3Y + 66f, boldPaint)

        canvas3.drawText("Tipo Conductor / Tubería:", 430f, table3Y + 82f, textPaint)
        canvas3.drawText("${recommendations.feederConductorType} / ${recommendations.feederConduitDiameter}", 610f, table3Y + 82f, boldPaint)

        canvas3.drawText("Instalación Caja:", 430f, table3Y + 98f, textPaint)
        canvas3.drawText(if (schedule.isEmbedded) "Empotrada" else "Superficial", 610f, table3Y + 98f, boldPaint)

        // Legal / professional footer notice Page 3
        canvas3.drawText("Nota: Cálculos de acuerdo a las tolerancias y factores de demanda de la sección respectiva del Código Eléctrico Nacional (NEC).", 40f, (pageHeight - 45).toFloat(), textPaint)
        canvas3.drawText("Generado por ElectroCAD Residencial - Página $currentPageNum de $totalPages", 40f, (pageHeight - 30).toFloat(), footerPaint)

        pdfDoc.finishPage(page3)

        if (hasBudget) {
            currentPageNum++
            // Page 4: Materials List and Materials Budget
            val matPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create()
            val matPage = pdfDoc.startPage(matPageInfo)
            com.example.ui.budget.BudgetExporter.drawMaterialsTable(
                matPage.canvas, project, materials, budgetConfig ?: ProjectBudgetConfig(projectId = project.id),
                pageWidth, pageHeight, currentPageNum
            )
            pdfDoc.finishPage(matPage)

            currentPageNum++
            // Page 5: Labor Budget
            val labPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create()
            val labPage = pdfDoc.startPage(labPageInfo)
            com.example.ui.budget.BudgetExporter.drawLaborTable(
                labPage.canvas, project, labors, budgetConfig ?: ProjectBudgetConfig(projectId = project.id),
                pageWidth, pageHeight, currentPageNum
            )
            pdfDoc.finishPage(labPage)

            currentPageNum++
            // Page 6: General Budget Summary
            val sumPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create()
            val sumPage = pdfDoc.startPage(sumPageInfo)
            com.example.ui.budget.BudgetExporter.drawSummaryPage(
                sumPage.canvas, project, materials, labors, budgetConfig ?: ProjectBudgetConfig(projectId = project.id),
                pageWidth, pageHeight, currentPageNum
            )
            pdfDoc.finishPage(sumPage)
        }

        val cacheDir = File(context.cacheDir, "exports")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        
        val cleanName = project.name.replace("\\s+".toRegex(), "_")
        val file = File(cacheDir, "Plano_${cleanName}.pdf")
        
        FileOutputStream(file).use { out ->
            pdfDoc.writeTo(out)
        }
        pdfDoc.close()
        return file
    }

    private fun drawCanalRows(
        canvas: Canvas,
        rows: List<Map.Entry<ConduitConfig, List<CadElement>>>,
        startY: Float,
        conduitLabels: Map<Long, String>,
        project: Project
    ): Float {
        val labelPaint = Paint().apply {
            color = 0xFF37474F.toInt()
            textSize = 10f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        val valuePaint = Paint().apply {
            color = 0xFF212121.toInt()
            textSize = 10f
            isAntiAlias = true
        }
        val pageWidth = 842f
        var rowY = startY

        rows.forEach { entry ->
            val config = entry.key
            val list = entry.value

            // Draw a nice subtle row line
            canvas.drawLine(40f, rowY + 10f, (pageWidth - 40f), rowY + 10f, Paint().apply { color = 0xFFF0F2F5.toInt(); strokeWidth = 1f })

            val type = config.type
            val size = config.size
            val cablesStrRaw = config.cablesStr

            val firstId = list.firstOrNull()?.id ?: 0L
            val label = conduitLabels[firstId] ?: "A"

            // Calculate cumulative estimated length
            var totalLengthPx = 0f
            list.forEach { elem ->
                val dx = elem.x2 - elem.x1
                val dy = elem.y2 - elem.y1
                val d = kotlin.math.sqrt(dx*dx + dy*dy)
                totalLengthPx += d * 1.05f
            }
            
            // Convert pixels to physical units
            val scaleRatio = CadCanvasDrawer.parseScaleRatio(project.scale)
            val physicalLength = totalLengthPx / (100f * scaleRatio)
            val unitStr = if (project.unitOfMeasure == "ft") "ft" else "m"
            val formattedLen = String.format(Locale.US, "%.1f %s", physicalLength, unitStr)

            // Format cables description
            val parsedCables = cablesStrRaw.split(";").filter { it.isNotBlank() }.mapNotNull {
                val cParts = it.split("|")
                if (cParts.size >= 5) {
                    LocalConduitCable(cParts[0], cParts[1], cParts[2], cParts[3], cParts[4])
                } else if (cParts.size == 4) {
                    LocalConduitCable(cParts[0], cParts[1], cParts[2], cParts[3], "Cobre")
                } else if (cParts.size == 3) {
                    val rawType = cParts[0]
                    val splitIndex = rawType.indexOf("#")
                    val (t, g) = if (splitIndex != -1) {
                        rawType.substring(0, splitIndex).trim() to rawType.substring(splitIndex + 1).trim()
                    } else {
                        rawType to "12"
                    }
                    LocalConduitCable(t, g, cParts[1], cParts[2], "Cobre")
                } else null
            }
            val cableGroups = parsedCables.groupBy { it }

            // Compute NEC fill rate
            val cableAreaMap = mapOf(
                "18" to 5.7f, "16" to 5.7f, "14" to 5.7f, "12" to 8.6f, "10" to 13.2f, "8" to 23.8f, "6" to 33.2f, "4" to 52.8f, "2" to 75.4f, "1/0" to 122.7f, "2/0" to 149.6f, "3/0" to 181.5f, "4/0" to 221.7f
            )
            val totalCableArea = parsedCables.sumOf { (cableAreaMap[it.size] ?: 8.6f).toDouble() }.toFloat()

            val conduitAreaMap = mapOf(
                "1/2\"" to 196f, "3/4\"" to 343f, "1\"" to 556f, "1 1/4\"" to 968f, "1 1/2\"" to 1314f, "2\"" to 2165f
            )
            val totalConduitArea = conduitAreaMap[size] ?: 196f
            val fillRate = if (totalConduitArea > 0f) (totalCableArea / totalConduitArea) * 100f else 0f
            val maxAllowedFillRate = if (parsedCables.size == 1) 53f else if (parsedCables.size == 2) 31f else 40f
            val isOverFilled = fillRate > maxAllowedFillRate

            val statusText = if (isOverFilled) {
                "${String.format(Locale.US, "%.1f", fillRate)}% (⚠️ Exceso)"
            } else {
                "${String.format(Locale.US, "%.1f", fillRate)}% (OK)"
            }
            
            val fillPaint = Paint().apply {
                color = if (isOverFilled) 0xFFD32F2F.toInt() else 0xFF2E7D32.toInt()
                textSize = 9.5f
                isAntiAlias = true
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            }

            val firstLineY = rowY + 22f

            // Render row texts (standard columns on first line)
            canvas.drawText(label, 45f, firstLineY, labelPaint)
            canvas.drawText("$type $size", 80f, firstLineY, valuePaint)
            canvas.drawText(formattedLen, 180f, firstLineY, valuePaint)
            canvas.drawText(statusText, 685f, firstLineY, fillPaint)

            // Render each cable group in separate lines under column 250f
            var currentCableY = firstLineY
            if (cableGroups.isEmpty()) {
                canvas.drawText("Sin conductores", 250f, currentCableY, valuePaint)
            } else {
                cableGroups.forEach { (cable, list) ->
                    val matClean = if (cable.material.contains("Aluminio", ignoreCase = true)) "Aluminio" else "Cobre"
                    val qtyPrefix = if (list.size > 1) "${list.size}x " else ""
                    val cableText = "${qtyPrefix}cable ${cable.type.lowercase()} # ${cable.size} ${cable.color.lowercase()} (${matClean.lowercase()})"
                    canvas.drawText(cableText, 250f, currentCableY, valuePaint)
                    currentCableY += 14f
                }
            }

            val rowHeight = maxOf(24f, (cableGroups.size) * 14f + 8f)
            rowY += rowHeight
        }
        return rowY
    }

    fun generateUnifiedPdf(context: Context, project: Project): File? {
        val database = AppDatabase.getDatabase(context)
        val repository = CadRepository(database)
        val elements = runBlocking {
            try {
                repository.getElementsForProject(project.id).firstOrNull()
            } catch (e: Exception) {
                null
            }
        } ?: emptyList()
        return generatePdf(context, project, elements, emptyMap(), isDarkMode = false)
    }

    private fun computeRecommendations(demandCurrent: Float, occupiedSpaces: Int): PanelRecommendations {
        return when {
            demandCurrent <= 40f -> PanelRecommendations(
                serviceType = "Monofásico Bifilar (120V, 1 Fase + 1 Neutro)",
                cabinetSize = "8 Espacios",
                spacesNeeded = maxOf(8, occupiedSpaces),
                mainBreaker = "1x40A o 1x50A",
                busbars = "100A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fase: 8 AWG | Neutro: 8 AWG | Tierra: 10 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 3/4\" (21 mm)"
            )
            demandCurrent <= 60f -> PanelRecommendations(
                serviceType = "Monofásico Trihilar (120/240V, 2 Fases + 1 Neutro)",
                cabinetSize = "12 Espacios",
                spacesNeeded = maxOf(12, occupiedSpaces),
                mainBreaker = "2x60A",
                busbars = "100A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 6 AWG | Neutro: 6 AWG | Tierra: 10 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 1\" (27 mm)"
            )
            demandCurrent <= 100f -> PanelRecommendations(
                serviceType = "Monofásico Trihilar (120/240V, 2 Fases + 1 Neutro)",
                cabinetSize = "24 Espacios",
                spacesNeeded = maxOf(24, occupiedSpaces),
                mainBreaker = "2x100A",
                busbars = "100A o 125A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 2 AWG | Neutro: 2 AWG | Tierra: 8 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 1-1/4\" (35 mm)"
            )
            demandCurrent <= 125f -> PanelRecommendations(
                serviceType = "Monofásico Trihilar (120/240V, 2 Fases + 1 Neutro)",
                cabinetSize = "24 o 30 Espacios",
                spacesNeeded = maxOf(24, occupiedSpaces),
                mainBreaker = "2x125A",
                busbars = "125A o 150A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 1/0 AWG | Neutro: 1/0 AWG | Tierra: 6 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 1-1/2\" (41 mm)"
            )
            demandCurrent <= 150f -> PanelRecommendations(
                serviceType = "Monofásico Trihilar (120/240V, 2 Fases + 1 Neutro)",
                cabinetSize = "30 Espacios",
                spacesNeeded = maxOf(30, occupiedSpaces),
                mainBreaker = "2x150A",
                busbars = "200A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 2/0 AWG | Neutro: 2/0 AWG | Tierra: 6 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 2\" (53 mm)"
            )
            demandCurrent <= 200f -> PanelRecommendations(
                serviceType = "Monofásico Trihilar (120/240V, 2 Fases + 1 Neutro)",
                cabinetSize = "42 Espacios",
                spacesNeeded = maxOf(42, occupiedSpaces),
                mainBreaker = "2x200A",
                busbars = "200A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 3/0 AWG | Neutro: 3/0 AWG | Tierra: 4 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 2\" (53 mm)"
            )
            else -> PanelRecommendations(
                serviceType = "Monofásico Trihilar o Trifásico (120/240V)",
                cabinetSize = "42 Espacios o superior",
                spacesNeeded = maxOf(42, occupiedSpaces),
                mainBreaker = "2x250A o superior",
                busbars = "250A",
                conduitType = "Tubería EMT Cobre/THHN",
                feederConductorSize = "Fases: 250 kcmil | Neutro: 250 kcmil | Tierra: 4 AWG",
                feederConductorType = "Cobre, Aislamiento THHN",
                feederConduitDiameter = "EMT 2-1/2\" (63 mm)"
            )
        }
    }

    private data class ConduitConfig(
        val type: String,
        val size: String,
        val cablesStr: String
    )

    private data class PanelRecommendations(
        val serviceType: String = "Monofásico Trihilar (120/240V)",
        val cabinetSize: String = "12 Espacios",
        val spacesNeeded: Int = 12,
        val mainBreaker: String = "2x60A",
        val busbars: String = "100A",
        val conduitType: String = "Tubería EMT Cobre/THHN",
        val feederConductorSize: String = "Fases: 6 AWG | Neutro: 6 AWG | Tierra: 10 AWG",
        val feederConductorType: String = "Cobre, Aislamiento THHN",
        val feederConduitDiameter: String = "EMT 1\" (27 mm)"
    )

    private fun generateSvg(
        context: Context,
        project: Project,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        isDarkMode: Boolean
    ): File? {
        val cleanName = project.name.replace("\\s+".toRegex(), "_")
        val cacheDir = File(context.cacheDir, "exports")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        
        val file = File(cacheDir, "Plano_${cleanName}.svg")
        val writer = FileWriter(file)

        // Determine SVG bounds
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

        val viewWidth = if (maxX > minX) (maxX - minX + 200f) else 1000f
        val viewHeight = if (maxY > minY) (maxY - minY + 200f) else 1000f
        
        val startX = if (minX != Float.MAX_VALUE) minX - 100f else 0f
        val startY = if (minY != Float.MAX_VALUE) minY - 100f else 0f

        writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n")
        writer.write("<svg width=\"100%\" height=\"100%\" viewBox=\"$startX $startY $viewWidth $viewHeight\" xmlns=\"http://www.w3.org/2000/svg\">\n")
        
        // Background
        val bgColor = if (isDarkMode) "#121316" else "#FFFFFF"
        writer.write("  <rect x=\"$startX\" y=\"$startY\" width=\"$viewWidth\" height=\"$viewHeight\" fill=\"$bgColor\" />\n")

        elements.forEach { elem ->
            val layerState = layerSettings[elem.layer] ?: LayerState(elem.layer)
            if (!layerState.isVisible) return@forEach

            // Resolve Hex color
            val strokeHex = if (elem.color.isNotEmpty()) elem.color else {
                if (layerState.color.isNotEmpty()) layerState.color else {
                    getLayerDefaultColorHex(elem.layer, isDarkMode)
                }
            }

            val strokeWidth = if (elem.thickness > 0f) elem.thickness else layerState.thickness

            when (elem.type.uppercase()) {
                "WALL", "DOOR", "WINDOW", "STAIRS", "COLUMN", "DIMENSION" -> {
                    writer.write("  <line x1=\"${elem.x1}\" y1=\"${elem.y1}\" x2=\"${elem.x2}\" y2=\"${elem.y2}\" stroke=\"$strokeHex\" stroke-width=\"$strokeWidth\" stroke-linecap=\"round\" />\n")
                }
                "TEXT", "ROOM_LABEL" -> {
                    val labelText = if (elem.name.isNotEmpty()) elem.name else "Texto"
                    writer.write("  <text x=\"${elem.x1}\" y=\"${elem.y1}\" fill=\"$strokeHex\" font-size=\"14\" font-family=\"sans-serif\">$labelText</text>\n")
                }
                "CONDUIT" -> {
                    // Curved Bezier conduit
                    val cx1 = elem.x1
                    val cy1 = elem.y1
                    val cx2 = elem.x2
                    val cy2 = elem.y2
                    val dx = cx2 - cx1
                    val dy = cy2 - cy1
                    val dist = sqrt(dx * dx + dy * dy)
                    
                    if (dist > 1f) {
                        val midX = (cx1 + cx2) / 2f
                        val midY = (cy1 + cy2) / 2f
                        val perpX = -dy / dist
                        val perpY = dx / dist
                        val deflection = dist * 0.2f
                        val ctrlX = midX + perpX * deflection
                        val ctrlY = midY + perpY * deflection
                        
                        writer.write("  <path d=\"M $cx1,$cy1 Q $ctrlX,$ctrlY $cx2,$cy2\" fill=\"none\" stroke=\"$strokeHex\" stroke-width=\"$strokeWidth\" stroke-dasharray=\"10,5\" />\n")
                    } else {
                        writer.write("  <line x1=\"$cx1\" y1=\"$cy1\" x2=\"$cx2\" y2=\"$cy2\" stroke=\"$strokeHex\" stroke-width=\"$strokeWidth\" stroke-dasharray=\"10,5\" />\n")
                    }
                }
                "SYMBOL" -> {
                    // Draw custom symbols in SVG
                    val r = 14f
                    writer.write("  <circle cx=\"${elem.x1}\" cy=\"${elem.y1}\" r=\"$r\" fill=\"none\" stroke=\"$strokeHex\" stroke-width=\"2\" />\n")
                    writer.write("  <text x=\"${elem.x1 - 5f}\" y=\"${elem.y1 + 4f}\" fill=\"$strokeHex\" font-size=\"8\" font-family=\"sans-serif\">${elem.symbolType.take(2)}</text>\n")
                }
            }
        }

        writer.write("</svg>\n")
        writer.flush()
        writer.close()
        return file
    }

    private fun drawElementsOnNativeCanvas(
        canvas: Canvas,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        isDarkMode: Boolean,
        offsetX: Float,
        offsetY: Float,
        scale: Float,
        project: Project
    ) {
        val paint = Paint().apply {
            isAntiAlias = true
            strokeCap = Paint.Cap.ROUND
        }

        val sortedElements = elements.sortedBy { elem ->
            when (elem.type.uppercase(Locale.ROOT)) {
                "WALL", "COLUMN", "DOOR", "WINDOW", "STAIRS" -> 1
                "CONDUIT" -> 2
                "SYMBOL" -> 3
                "TEXT", "ROOM_LABEL" -> 4
                else -> 5
            }
        }
        sortedElements.forEach { elem ->
            val layerState = layerSettings[elem.layer] ?: LayerState(elem.layer)
            if (!layerState.isVisible) return@forEach

            // Resolve color
            val cInt = if (elem.color.isNotEmpty()) {
                try { android.graphics.Color.parseColor(elem.color) } catch (e: Exception) { getDefaultColorInt(elem.layer, isDarkMode) }
            } else if (layerState.color.isNotEmpty()) {
                try { android.graphics.Color.parseColor(layerState.color) } catch (e: Exception) { getDefaultColorInt(elem.layer, isDarkMode) }
            } else {
                getDefaultColorInt(elem.layer, isDarkMode)
            }

            paint.color = cInt
            val rawThick = if (elem.thickness > 0f) elem.thickness else layerState.thickness
            paint.strokeWidth = rawThick * 1.5f * scale * CadConfig.lineThickness

            val tx1 = elem.x1 * scale + offsetX
            val ty1 = elem.y1 * scale + offsetY
            val tx2 = elem.x2 * scale + offsetX
            val ty2 = elem.y2 * scale + offsetY

            when (elem.type.uppercase(Locale.ROOT)) {
                "WALL" -> {
                    // Thick architectural wall
                    paint.style = Paint.Style.STROKE
                    paint.strokeCap = Paint.Cap.SQUARE
                    paint.strokeWidth = paint.strokeWidth * 4f // Walls are thick
                    canvas.drawLine(tx1, ty1, tx2, ty2, paint)

                    // Technical centerline
                    val centerColor = (cInt and 0x00FFFFFF) or 0x80000000.toInt() // 50% alpha
                    val centerPaint = Paint(paint).apply {
                        color = centerColor
                        strokeWidth = 1f * scale
                    }
                    canvas.drawLine(tx1, ty1, tx2, ty2, centerPaint)
                }
                "DOOR" -> {
                    val dx = tx2 - tx1
                    val dy = ty2 - ty1
                    val len = sqrt(dx * dx + dy * dy)
                    val angle = atan2(dy, dx)

                    // Draw door frame / threshold line (faint)
                    val thresholdColor = (cInt and 0x00FFFFFF) or 0x4D000000 // 30% alpha
                    val thresholdPaint = Paint(paint).apply {
                        style = Paint.Style.STROKE
                        color = thresholdColor
                        strokeWidth = 1.5f * scale
                        pathEffect = android.graphics.DashPathEffect(floatArrayOf(4f * scale, 4f * scale), 0f)
                    }
                    canvas.drawLine(tx1, ty1, tx2, ty2, thresholdPaint)

                    // Draw door panel (rotated 90 degrees out)
                    val panelAngle = angle - Math.PI.toFloat() / 2f
                    val panelEndX = tx1 + len * cos(panelAngle)
                    val panelEndY = ty1 + len * sin(panelAngle)
                    val panelPaint = Paint(paint).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = paint.strokeWidth
                        pathEffect = null
                    }
                    canvas.drawLine(tx1, ty1, panelEndX, panelEndY, panelPaint)

                    // Draw swing arc
                    canvas.save()
                    canvas.rotate(Math.toDegrees(panelAngle.toDouble()).toFloat(), tx1, ty1)
                    val swingPaint = Paint(paint).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 1f * scale
                        pathEffect = android.graphics.DashPathEffect(floatArrayOf(5f * scale, 5f * scale), 0f)
                    }
                    val arcRect = android.graphics.RectF(tx1 - len, ty1 - len, tx1 + len, ty1 + len)
                    canvas.drawArc(arcRect, 0f, 90f, false, swingPaint)
                    canvas.restore()
                }
                "WINDOW" -> {
                    val dx = tx2 - tx1
                    val dy = ty2 - ty1
                    val len = sqrt(dx * dx + dy * dy)
                    val angle = atan2(dy, dx)
                    
                    val perpX = -sin(angle) * 6f * scale
                    val perpY = cos(angle) * 6f * scale

                    val windowPaint = Paint(paint).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 2f * scale
                        pathEffect = null
                    }
                    // Draw parallel double lines representing window frame
                    canvas.drawLine(tx1 - perpX, ty1 - perpY, tx2 - perpX, ty2 - perpY, windowPaint)
                    canvas.drawLine(tx1 + perpX, ty1 + perpY, tx2 + perpX, ty2 + perpY, windowPaint)
                    // End boundaries
                    canvas.drawLine(tx1 - perpX, ty1 - perpY, tx1 + perpX, ty1 + perpY, windowPaint)
                    canvas.drawLine(tx2 - perpX, ty2 - perpY, tx2 + perpX, ty2 + perpY, windowPaint)

                    // Draw middle glass pane line
                    val glassPaint = Paint(paint).apply {
                        style = Paint.Style.STROKE
                        color = (cInt and 0x00FFFFFF) or 0x80000000.toInt()
                        strokeWidth = 1f * scale
                        pathEffect = null
                    }
                    canvas.drawLine(tx1, ty1, tx2, ty2, glassPaint)
                }
                "STAIRS" -> {
                    val left = minOf(tx1, tx2)
                    val top = minOf(ty1, ty2)
                    val right = maxOf(tx1, tx2)
                    val bottom = maxOf(ty1, ty2)
                    val w = right - left
                    val h = bottom - top

                    if (w > 0.1f && h > 0.1f) {
                        val stairsBorderPaint = Paint(paint).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = paint.strokeWidth
                            pathEffect = null
                        }
                        canvas.drawRect(left, top, right, bottom, stairsBorderPaint)

                        val numSteps = 8
                        if (w > h) {
                            val stepW = w / numSteps
                            for (i in 1 until numSteps) {
                                val x = left + i * stepW
                                canvas.drawLine(x, top, x, bottom, stairsBorderPaint)
                            }
                        } else {
                            val stepH = h / numSteps
                            for (i in 1 until numSteps) {
                                val y = top + i * stepH
                                canvas.drawLine(left, y, right, y, stairsBorderPaint)
                            }
                        }
                    }
                }
                "COLUMN" -> {
                    val left = minOf(tx1, tx2)
                    val top = minOf(ty1, ty2)
                    val right = maxOf(tx1, tx2)
                    val bottom = maxOf(ty1, ty2)
                    val colPaint = Paint(paint).apply {
                        style = Paint.Style.FILL
                        pathEffect = null
                    }
                    canvas.drawRect(left, top, right, bottom, colPaint)
                }
                "TEXT", "ROOM_LABEL" -> {
                    paint.style = Paint.Style.FILL
                    paint.textSize = 14f * scale * elem.scale
                    canvas.drawText(elem.name, tx1, ty1, paint)
                }
                "DIMENSION" -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 1f * scale
                    canvas.drawLine(tx1, ty1, tx2, ty2, paint)
                    // draw dimension tick ticks
                    val dx = tx2 - tx1
                    val dy = ty2 - ty1
                    val d = sqrt(dx*dx + dy*dy)
                    if (d > 0.1f) {
                        val cos = dx / d
                        val sin = dy / d
                        val tLen = 6f * scale
                        canvas.drawLine(tx1 - sin*tLen, ty1 + cos*tLen, tx1 + sin*tLen, ty1 - cos*tLen, paint)
                        canvas.drawLine(tx2 - sin*tLen, ty2 + cos*tLen, tx2 + sin*tLen, ty2 - cos*tLen, paint)

                        // Draw dimension value (ruler measurement) - ONLY distance and unit of measure!
                        val physicalLen = d / (100f * scale)
                        val unitStr = if (project.unitOfMeasure == "ft") "ft" else "m"
                        val valStr = String.format(Locale.US, "%.2f %s", physicalLen, unitStr)

                        val textPaint = android.graphics.Paint().apply {
                            color = paint.color
                            textSize = 9f * scale
                            isAntiAlias = true
                            textAlign = android.graphics.Paint.Align.CENTER
                        }
                        canvas.save()
                        val textCenterX = (tx1 + tx2) / 2f
                        val textCenterY = (ty1 + ty2) / 2f
                        var textAngleDegrees = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
                        if (textAngleDegrees > 90f || textAngleDegrees < -90f) {
                            textAngleDegrees += 180f
                        }
                        canvas.rotate(textAngleDegrees, textCenterX, textCenterY)
                        canvas.drawText(
                            valStr,
                            textCenterX,
                            textCenterY - 4f * scale,
                            textPaint
                        )
                        canvas.restore()
                    }
                }
                "CONDUIT" -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = rawThick * 1.5f * scale * CadConfig.lineThickness * CadConfig.conduitThickness
                    // Simply draw arc or bezier
                    val dx = tx2 - tx1
                    val dy = ty2 - ty1
                    val dist = sqrt(dx * dx + dy * dy)
                    val angle = atan2(dy, dx)
                    
                    if (dist > 1f) {
                        val midX = (tx1 + tx2) / 2f
                        val midY = (ty1 + ty2) / 2f
                        val perpX = -dy / dist
                        val perpY = dx / dist
                        val deflection = dist * 0.2f
                        val ctrlX = midX + perpX * deflection
                        val ctrlY = midY + perpY * deflection

                        val path = android.graphics.Path().apply {
                            moveTo(tx1, ty1)
                            quadTo(ctrlX, ctrlY, tx2, ty2)
                        }
                        canvas.drawPath(path, paint)

                        val midPointX = 0.25f * tx1 + 0.5f * ctrlX + 0.25f * tx2
                        val midPointY = 0.25f * ty1 + 0.5f * ctrlY + 0.25f * ty2

                        // Draw tick marks for wire quantity count
                        val numCables = if (elem.conduitCables.isNotEmpty()) {
                            elem.conduitCables.split(";").filter { it.isNotBlank() }.size
                        } else 0

                        if (numCables > 0) {
                            val pX = -sin(angle)
                            val pY = cos(angle)
                            val spacing = 8f * scale
                            val tickLength = 12f * scale
                            val halfWidth = (numCables - 1) * spacing / 2f

                            val tickPaint = Paint().apply {
                                color = cInt
                                strokeWidth = 2f * scale
                                style = Paint.Style.STROKE
                            }

                            for (i in 0 until numCables) {
                                val offsetFactor = -halfWidth + i * spacing
                                val tX = midPointX + cos(angle) * offsetFactor
                                val tY = midPointY + sin(angle) * offsetFactor
                                canvas.drawLine(
                                    tX - pX * tickLength / 2f,
                                    tY - pY * tickLength / 2f,
                                    tX + pX * tickLength / 2f,
                                    tY + pY * tickLength / 2f,
                                    tickPaint
                                )
                            }
                        }

                        // Draw alphabetical configuration label (e.g. A, B, C...)
                        val conduitLabels = CadCanvasDrawer.getConduitLabels(elements)
                        val label = conduitLabels[elem.id] ?: ""
                        if (label.isNotEmpty()) {
                            val shieldPaint = Paint().apply {
                                color = if (isDarkMode) 0xFF1E1E24.toInt() else 0xFFECEFF1.toInt()
                                style = Paint.Style.FILL
                            }
                            val borderPaint = Paint().apply {
                                color = cInt
                                strokeWidth = 1f * scale
                                style = Paint.Style.STROKE
                            }
                            val textPaint = android.graphics.Paint().apply {
                                color = if (isDarkMode) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                                textSize = 10f * scale * elem.scale
                                isAntiAlias = true
                                typeface = android.graphics.Typeface.DEFAULT_BOLD
                                textAlign = android.graphics.Paint.Align.CENTER
                            }
                            val r = 9f * scale * elem.scale
                            canvas.drawCircle(midPointX, midPointY, r, shieldPaint)
                            canvas.drawCircle(midPointX, midPointY, r, borderPaint)
                            canvas.drawText(label, midPointX, midPointY + 3.5f * scale * elem.scale, textPaint)
                        }
                    } else {
                        canvas.drawLine(tx1, ty1, tx2, ty2, paint)
                    }
                }
                "SYMBOL" -> {
                    val symbolColor = getSymbolCategoryColorInt(elem.symbolType, isDarkMode)
                    val r = 16f * scale * elem.scale * CadConfig.symbolScale
                    drawNativeSymbol(
                        canvas = canvas,
                        symbolType = elem.symbolType,
                        cx = tx1,
                        cy = ty1,
                        r = r,
                        rotation = elem.rotation,
                        colorInt = symbolColor,
                        switchPositions = elem.switchPositions,
                        isDarkMode = isDarkMode
                    )
                }
            }
        }
    }

    private fun drawTitleBlock(
        canvas: Canvas,
        project: Project,
        pageWidth: Float,
        pageHeight: Float,
        isDarkMode: Boolean
    ) {
        val paint = Paint().apply { isAntiAlias = true }
        
        // Professional Title Block boundaries: e.g., 220 wide x 120 tall at bottom right
        val blockW = 220f
        val blockH = 125f
        val left = pageWidth - blockW - 15f
        val top = pageHeight - blockH - 15f
        val right = pageWidth - 15f
        val bottom = pageHeight - 15f

        // Draw solid background
        paint.color = if (isDarkMode) 0xFF1C1B1F.toInt() else 0xFFFFFFFF.toInt()
        paint.style = Paint.Style.FILL
        canvas.drawRect(left, top, right, bottom, paint)

        // Draw outer borders
        paint.color = if (isDarkMode) 0xFF44474E.toInt() else 0xFF000000.toInt()
        paint.strokeWidth = 1.5f
        paint.style = Paint.Style.STROKE
        canvas.drawRect(left, top, right, bottom, paint)

        // Draw interior dividers
        canvas.drawLine(left, top + 25f, right, top + 25f, paint) // title separator
        canvas.drawLine(left, top + 50f, right, top + 50f, paint) // client separator
        canvas.drawLine(left, top + 75f, right, top + 75f, paint) // location separator
        canvas.drawLine(left + 110f, top + 75f, left + 110f, bottom, paint) // middle vertical divider

        // Draw Labels
        paint.style = Paint.Style.FILL
        paint.color = if (isDarkMode) 0xFF939099.toInt() else 0xFF666666.toInt()
        paint.textSize = 7f

        // Rows texts
        canvas.drawText("PROYECTO:", left + 6f, top + 9f, paint)
        canvas.drawText("CLIENTE:", left + 6f, top + 34f, paint)
        canvas.drawText("UBICACIÓN:", left + 6f, top + 59f, paint)
        canvas.drawText("FECHA / ESCALA:", left + 6f, top + 84f, paint)
        canvas.drawText("PROYECTISTA:", left + 116f, top + 84f, paint)

        // Draw Values
        paint.color = if (isDarkMode) 0xFFE2E2E6.toInt() else 0xFF111111.toInt()
        paint.textSize = 10f
        paint.isFakeBoldText = true

        canvas.drawText(project.name.take(30), left + 6f, top + 21f, paint)
        canvas.drawText(project.client.take(30), left + 6f, top + 46f, paint)
        canvas.drawText("${project.city}, ${project.country}".take(30), left + 6f, top + 71f, paint)

        paint.textSize = 8f
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        canvas.drawText("$dateStr  /  ${project.scale}", left + 6f, top + 96f, paint)
        val designerName = if (project.designer.isNotEmpty()) project.designer else "Instalador ElectroCAD"
        canvas.drawText(designerName.take(18), left + 116f, top + 96f, paint)
    }

    private fun getDefaultColorInt(layer: String, isDarkMode: Boolean): Int {
        val col = when (layer) {
            "Architecture", "Arquitectura" -> if (isDarkMode) 0xFF90A4AE else 0xFF455A64 // Slate Grey
            "Conduit", "Canalización" -> if (isDarkMode) 0xFF4CAF50 else 0xFF2E7D32 // Green
            "Lighting", "Iluminación" -> if (isDarkMode) 0xFFFFEB3B else 0xFFF57F17 // Yellow
            "Outlets", "Tomacorrientes" -> if (isDarkMode) 0xFF03A9F4 else 0xFF1565C0 // Light Blue
            "Switches", "Interruptores" -> if (isDarkMode) 0xFFFF9800 else 0xFFE65100 // Orange
            "Text", "Texto" -> if (isDarkMode) 0xFFEEEEEE else 0xFF212121 // White/Black
            "Dimensions", "Cotas" -> if (isDarkMode) 0xFFE0E0E0 else 0xFF37474F // Light Grey
            "References", "Referencias" -> if (isDarkMode) 0xFF9C27B0 else 0xFF6A1B9A // Purple
            else -> if (isDarkMode) 0xFFFFFFFF else 0xFF000000
        }
        return col.toInt()
    }

    private fun getLayerDefaultColorHex(layer: String, isDarkMode: Boolean): String {
        return when (layer) {
            "Architecture", "Arquitectura" -> if (isDarkMode) "#90A4AE" else "#455A64"
            "Conduit", "Canalización" -> if (isDarkMode) "#4CAF50" else "#2E7D32"
            "Lighting", "Iluminación" -> if (isDarkMode) "#FFEB3B" else "#F57F17"
            "Outlets", "Tomacorrientes" -> if (isDarkMode) "#03A9F4" else "#1565C0"
            "Switches", "Interruptores" -> if (isDarkMode) "#FFFF9800" else "#E65100"
            "Text", "Texto" -> if (isDarkMode) "#EEEEEE" else "#212121"
            "Dimensions", "Cotas" -> if (isDarkMode) "#E0E0E0" else "#37474F"
            "References", "Referencias" -> if (isDarkMode) "#9C27B0" else "#6A1B9A"
            else -> if (isDarkMode) "#FFFFFF" else "#000000"
        }
    }

    private fun getSymbolCategoryColorInt(symbolType: String, isDarkMode: Boolean): Int {
        val type = symbolType.uppercase(Locale.ROOT)
        val col = when {
            type in listOf("LAMP", "LED_LAMP", "REFLECTOR", "EMERGENCY_LAMP", "CEILING_FAN", "WALL_FAN", "EXTRACTOR", "MAIN_PANEL") -> {
                if (isDarkMode) 0xFFFFEB3B else 0xFFF57F17
            }
            type in listOf("OUTLET_SIMPLE", "OUTLET_DOUBLE", "OUTLET_GFCI", "OUTLET_EXTERIOR") -> {
                if (isDarkMode) 0xFF29B6F6 else 0xFF0288D1
            }
            type == "OUTLET_240V" -> {
                if (isDarkMode) 0xFFFF4081 else 0xFFC2185B
            }
            type.startsWith("SWITCH") -> {
                if (isDarkMode) 0xFF4CAF50 else 0xFF2E7D32
            }
            type == "METER" -> {
                if (isDarkMode) 0xFFFF9800 else 0xFFE65100
            }
            else -> {
                if (isDarkMode) 0xFFFFFFFF else 0xFF000000
            }
        }
        return col.toInt()
    }

    private fun drawNativeSymbol(
        canvas: Canvas,
        symbolType: String,
        cx: Float,
        cy: Float,
        r: Float,
        rotation: Float,
        colorInt: Int,
        switchPositions: String,
        isDarkMode: Boolean
    ) {
        canvas.save()
        canvas.rotate(rotation, cx, cy)

        // Mask background circle
        val bgPaint = Paint().apply {
            color = if (isDarkMode) 0xFF121316.toInt() else 0xFFECEFF1.toInt()
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawCircle(cx, cy, r, bgPaint)

        val paint = Paint().apply {
            color = colorInt
            isAntiAlias = true
        }

        when (symbolType.uppercase(Locale.ROOT)) {
            "LAMP" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r, paint)
                canvas.drawLine(cx - r * 0.707f, cy - r * 0.707f, cx + r * 0.707f, cy + r * 0.707f, paint)
                canvas.drawLine(cx + r * 0.707f, cy - r * 0.707f, cx - r * 0.707f, cy + r * 0.707f, paint)
            }
            "LED_LAMP" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.5f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r, paint)
                canvas.drawLine(cx - r * 0.707f, cy - r * 0.707f, cx + r * 0.707f, cy + r * 0.707f, paint)
                canvas.drawLine(cx + r * 0.707f, cy - r * 0.707f, cx - r * 0.707f, cy + r * 0.707f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r * 0.35f, paint)
            }
            "REFLECTOR" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                val path = android.graphics.Path().apply {
                    moveTo(cx - r, cy + r)
                    lineTo(cx + r, cy + r)
                    lineTo(cx, cy - r)
                    close()
                }
                canvas.drawPath(path, paint)
                canvas.drawLine(cx, cy, cx, cy + r * 1.5f, paint)
            }
            "EMERGENCY_LAMP" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.3f, paint)
                canvas.drawLine(cx - r * 0.8f, cy, cx + r * 0.8f, cy, paint)
                paint.style = Paint.Style.FILL
                canvas.drawRect(cx - r * 0.9f, cy - r * 0.4f, cx - r * 0.5f, cy + r * 0.4f, paint)
                canvas.drawRect(cx + r * 0.5f, cy - r * 0.4f, cx + r * 0.9f, cy + r * 0.4f, paint)
            }
            "CEILING_FAN" -> {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r * 0.25f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                for (i in 0..3) {
                    val angle = i * Math.PI / 2
                    val endX = cx + r * cos(angle).toFloat()
                    val endY = cy + r * sin(angle).toFloat()
                    canvas.drawLine(cx, cy, endX, endY, paint)
                }
            }
            "WALL_FAN" -> {
                paint.style = Paint.Style.FILL
                canvas.drawRect(cx - r, cy - r * 0.2f, cx - r * 0.6f, cy + r * 0.2f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx + r * 0.2f, cy, r * 0.5f, paint)
                canvas.drawLine(cx + r * 0.2f, cy, cx + r * 0.2f, cy - r * 0.4f, paint)
                canvas.drawLine(cx + r * 0.2f, cy, cx + r * 0.2f, cy + r * 0.4f, paint)
            }
            "EXTRACTOR" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r, paint)
                paint.strokeWidth = 1.5f * (r / 16f).coerceAtLeast(1f)
                val path = android.graphics.Path().apply {
                    moveTo(cx - r * 0.7f, cy - r * 0.7f)
                    quadTo(cx, cy, cx + r * 0.7f, cy + r * 0.7f)
                    moveTo(cx + r * 0.7f, cy - r * 0.7f)
                    quadTo(cx, cy, cx - r * 0.7f, cy + r * 0.7f)
                }
                canvas.drawPath(path, paint)
            }
            "SWITCH_BOX", "SWITCH_SIMPLE", "SWITCH_DOUBLE", "SWITCH_TRIPLE", "SWITCH_3WAY", "SWITCH_4WAY" -> {
                val positions = switchPositions.split(",")
                val activeConfigs = positions.filter { it != "EMPTY" && it.isNotEmpty() }
                
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                
                if (activeConfigs.isEmpty()) {
                    canvas.drawCircle(cx, cy, r * 0.4f, paint)
                    canvas.drawLine(cx, cy - r * 0.4f, cx, cy - r * 1.2f, paint)
                    canvas.drawLine(cx, cy - r * 1.2f, cx + r * 0.4f, cy - r * 1.4f, paint)
                } else {
                    canvas.drawCircle(cx, cy, r * 0.4f, paint)
                    canvas.drawLine(cx, cy, cx, cy - r * 1.2f, paint)
                    activeConfigs.forEachIndexed { index, type ->
                        val yOffset = -r * (0.6f + index * 0.3f)
                        canvas.drawLine(cx, cy + yOffset, cx + r * 0.4f, cy + yOffset - r * 0.2f, paint)
                        val tickEndX = cx + r * 0.4f
                        val tickEndY = cy + yOffset - r * 0.2f
                        when (type) {
                            "THREE_WAY", "3_WAY" -> {
                                canvas.drawLine(tickEndX, tickEndY, tickEndX + r * 0.2f, tickEndY, paint)
                            }
                            "FOUR_WAY", "4_WAY" -> {
                                canvas.drawLine(tickEndX, tickEndY, tickEndX + r * 0.2f, tickEndY, paint)
                                canvas.drawLine(tickEndX + r * 0.1f, tickEndY - r * 0.1f, tickEndX + r * 0.1f, tickEndY + r * 0.1f, paint)
                            }
                        }
                    }
                }
            }
            "OUTLET_SIMPLE" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.5f, paint)
                canvas.drawLine(cx - r * 0.8f, cy - r * 0.15f, cx + r * 0.8f, cy - r * 0.15f, paint)
                canvas.drawLine(cx - r * 0.8f, cy + r * 0.15f, cx + r * 0.8f, cy + r * 0.15f, paint)
            }
            "OUTLET_DOUBLE" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.5f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.5f, paint)
                canvas.drawLine(cx - r * 0.8f, cy - r * 0.25f, cx + r * 0.8f, cy - r * 0.25f, paint)
                canvas.drawLine(cx - r * 0.8f, cy, cx + r * 0.8f, cy, paint)
                canvas.drawLine(cx - r * 0.8f, cy + r * 0.25f, cx + r * 0.8f, cy + r * 0.25f, paint)
            }
            "OUTLET_GFCI" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.5f, paint)
                canvas.drawLine(cx - r * 0.8f, cy - r * 0.15f, cx + r * 0.8f, cy - r * 0.15f, paint)
                canvas.drawLine(cx - r * 0.8f, cy + r * 0.15f, cx + r * 0.8f, cy + r * 0.15f, paint)
                
                paint.strokeWidth = 1.5f * (r / 16f).coerceAtLeast(1f)
                canvas.drawLine(cx - r * 0.15f, cy - r * 0.2f, cx + r * 0.15f, cy - r * 0.2f, paint)
                canvas.drawLine(cx - r * 0.15f, cy - r * 0.2f, cx - r * 0.15f, cy + r * 0.2f, paint)
                canvas.drawLine(cx - r * 0.15f, cy + r * 0.2f, cx + r * 0.15f, cy + r * 0.2f, paint)
                canvas.drawLine(cx + r * 0.15f, cy, cx + r * 0.15f, cy + r * 0.2f, paint)
            }
            "OUTLET_240V" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.5f, paint)
                paint.strokeWidth = 1.5f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.2f, paint)
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawLine(cx - r * 0.8f, cy, cx + r * 0.8f, cy, paint)
                canvas.drawLine(cx, cy - r * 0.8f, cx, cy + r * 0.8f, paint)
            }
            "OUTLET_FLOOR" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawRect(cx - r * 0.6f, cy - r * 0.6f, cx + r * 0.6f, cy + r * 0.6f, paint)
                canvas.drawCircle(cx, cy, r * 0.4f, paint)
                canvas.drawLine(cx - r * 0.6f, cy, cx + r * 0.6f, cy, paint)
            }
            "OUTLET_EXTERIOR" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.5f, paint)
                canvas.drawLine(cx - r * 0.8f, cy - r * 0.15f, cx + r * 0.8f, cy - r * 0.15f, paint)
                canvas.drawLine(cx - r * 0.8f, cy + r * 0.15f, cx + r * 0.8f, cy + r * 0.15f, paint)
                paint.strokeWidth = 1f * (r / 16f).coerceAtLeast(1f)
                canvas.drawRect(cx - r * 0.6f, cy - r * 0.9f, cx + r * 0.6f, cy - r * 0.5f, paint)
            }
            "OUTLET_KITCHEN", "OUTLET_LAUNDRY", "OUTLET_AC", "OUTLET_REFRIGERATOR", "OUTLET_OVEN" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.5f, paint)
                canvas.drawLine(cx - r * 0.8f, cy - r * 0.15f, cx + r * 0.8f, cy - r * 0.15f, paint)
                canvas.drawLine(cx - r * 0.8f, cy + r * 0.15f, cx + r * 0.8f, cy + r * 0.15f, paint)
                paint.strokeWidth = 1f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx + r * 0.4f, cy - r * 0.4f, r * 0.2f, paint)
            }
            "BELL" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                val path = android.graphics.Path().apply {
                    arcTo(android.graphics.RectF(cx - r * 0.7f, cy - r * 0.7f, cx + r * 0.7f, cy + r * 0.7f), 180f, 180f, true)
                    lineTo(cx + r * 0.7f, cy + r * 0.2f)
                    lineTo(cx - r * 0.7f, cy + r * 0.2f)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            "MOTION_SENSOR" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r, paint)
                canvas.drawLine(cx - r * 0.5f, cy, cx + r * 0.5f, cy, paint)
                canvas.drawLine(cx - r * 0.3f, cy - r * 0.4f, cx + r * 0.3f, cy - r * 0.4f, paint)
                canvas.drawLine(cx - r * 0.3f, cy + r * 0.4f, cx + r * 0.3f, cy + r * 0.4f, paint)
            }
            "PHOTOCELL" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r, paint)
                canvas.drawLine(cx - r * 0.5f, cy - r * 0.5f, cx + r * 0.5f, cy + r * 0.5f, paint)
                canvas.drawLine(cx + r * 0.5f, cy + r * 0.5f, cx + r * 0.2f, cy + r * 0.5f, paint)
                canvas.drawLine(cx + r * 0.5f, cy + r * 0.5f, cx + r * 0.5f, cy + r * 0.2f, paint)
            }
            "TIMER" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r, paint)
                canvas.drawLine(cx, cy, cx, cy - r * 0.7f, paint)
                canvas.drawLine(cx, cy, cx + r * 0.4f, cy + r * 0.2f, paint)
            }
            "SMOKE_DETECTOR" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r, paint)
                paint.strokeWidth = 1.5f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.6f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r * 0.2f, paint)
            }
            "GAS_DETECTOR" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r, paint)
                val path = android.graphics.Path().apply {
                    arcTo(android.graphics.RectF(cx - r * 0.5f, cy - r * 0.5f, cx + r * 0.5f, cy + r * 0.5f), 45f, 270f, true)
                    lineTo(cx + r * 0.2f, cy)
                    lineTo(cx, cy)
                }
                canvas.drawPath(path, paint)
            }
            "BOX_RECT" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawRect(cx - r, cy - r * 0.6f, cx + r, cy + r * 0.6f, paint)
            }
            "BOX_SQ" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawRect(cx - r * 0.8f, cy - r * 0.8f, cx + r * 0.8f, cy + r * 0.8f, paint)
            }
            "BOX_OCT" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                val path = android.graphics.Path()
                val s = r * 0.8f
                val o = s * 0.414f
                path.moveTo(cx - o, cy - s)
                path.lineTo(cx + o, cy - s)
                path.lineTo(cx + s, cy - o)
                path.lineTo(cx + s, cy + o)
                path.lineTo(cx + o, cy + s)
                path.lineTo(cx - o, cy + s)
                path.lineTo(cx - s, cy + o)
                path.lineTo(cx - s, cy - o)
                path.close()
                canvas.drawPath(path, paint)
            }
            "BOX_REG" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.7f, paint)
                canvas.drawLine(cx - r * 0.7f, cy, cx + r * 0.7f, cy, paint)
                canvas.drawLine(cx, cy - r * 0.7f, cx, cy + r * 0.7f, paint)
            }
            "CONDUIT_UP" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.5f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r * 0.15f, paint)
            }
            "CONDUIT_DOWN" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.5f, paint)
                canvas.drawLine(cx - r * 0.35f, cy - r * 0.35f, cx + r * 0.35f, cy + r * 0.35f, paint)
                canvas.drawLine(cx - r * 0.35f, cy + r * 0.35f, cx + r * 0.35f, cy - r * 0.35f, paint)
            }
            "CONDUIT_CROSS" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawLine(cx - r, cy, cx - r * 0.2f, cy, paint)
                canvas.drawLine(cx + r * 0.2f, cy, cx + r, cy, paint)
                canvas.drawArc(android.graphics.RectF(cx - r * 0.2f, cy - r * 0.2f, cx + r * 0.2f, cy + r * 0.2f), 180f, 180f, false, paint)
            }
            "METER" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r, paint)
                val path = android.graphics.Path().apply {
                    moveTo(cx - r * 0.5f, cy + r * 0.4f)
                    lineTo(cx - r * 0.5f, cy - r * 0.4f)
                    lineTo(cx, cy + r * 0.1f)
                    lineTo(cx + r * 0.5f, cy - r * 0.4f)
                    lineTo(cx + r * 0.5f, cy + r * 0.4f)
                }
                canvas.drawPath(path, paint)
            }
            "SERVICE_ENTRANCE" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r * 0.8f, paint)
                canvas.drawLine(cx - r * 1.5f, cy, cx - r * 0.8f, cy, paint)
                paint.style = Paint.Style.FILL
                val path = android.graphics.Path().apply {
                    moveTo(cx - r * 1.0f, cy - r * 0.2f)
                    lineTo(cx - r * 0.8f, cy)
                    lineTo(cx - r * 1.0f, cy + r * 0.2f)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            "MAIN_PANEL" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawRect(cx - r, cy - r * 0.5f, cx + r, cy + r * 0.5f, paint)
                paint.style = Paint.Style.FILL
                val path = android.graphics.Path().apply {
                    moveTo(cx - r, cy + r * 0.5f)
                    lineTo(cx + r, cy - r * 0.5f)
                    lineTo(cx + r, cy + r * 0.5f)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            "SUB_PANEL" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * (r / 16f).coerceAtLeast(1f)
                canvas.drawRect(cx - r, cy - r * 0.5f, cx + r, cy + r * 0.5f, paint)
                paint.strokeWidth = 1.5f * (r / 16f).coerceAtLeast(1f)
                for (i in 0..4) {
                    val offsetMultiplier = i / 4f
                    val startX = cx - r + r * offsetMultiplier
                    val startY = cy + r * 0.5f
                    val endX = cx + r * offsetMultiplier
                    val endY = cy - r * 0.5f
                    canvas.drawLine(startX, startY, endX, endY, paint)
                }
            }
            else -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f * (r / 16f).coerceAtLeast(1f)
                canvas.drawCircle(cx, cy, r, paint)
                canvas.drawLine(cx - r * 0.5f, cy, cx + r * 0.5f, cy, paint)
                canvas.drawLine(cx, cy - r * 0.5f, cx, cy + r * 0.5f, paint)
            }
        }
        canvas.restore()
    }

    private data class LocalConduitCable(
        val type: String,
        val size: String,
        val color: String,
        val use: String,
        val material: String
    )
}
