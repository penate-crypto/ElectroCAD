package com.example.ui.cad

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.*
import com.example.ui.pdf.PdfStyle
import com.example.ui.pdf.UnifiedPdfRenderer
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object CadExporter {

    fun exportPlan(
        context: Context,
        project: Project,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        isDarkMode: Boolean,
        format: String,
        settings: AppSettings? = null,
        pdfStyle: PdfStyle? = null
    ) {
        try {
            val resolvedSettings = settings ?: runBlocking {
                try {
                    AppSettingsRepository.getInstance(context).settingsFlow.firstOrNull()
                } catch (_: Exception) {
                    null
                }
            } ?: AppSettings()

            val resolvedPdfStyle = pdfStyle
                ?: PdfStyle.fromJson(project.pdfStyleJson, resolvedSettings.defaultPdfStyle)
                    .withCreatorFallback(resolvedSettings.creatorProfile)

            val file = when (format.uppercase(Locale.ROOT)) {
                "PDF" -> UnifiedPdfRenderer.generatePlanPdf(
                    context = context,
                    plan = project,
                    elements = elements,
                    layerSettings = layerSettings,
                    settings = resolvedSettings,
                    style = resolvedPdfStyle
                )
                "PNG" -> generatePng(context, project, elements, layerSettings, isDarkMode, resolvedSettings)
                "SVG" -> CadPlanRenderer.generateSvg(context, project, elements, layerSettings, isDarkMode, resolvedSettings)
                else -> {
                    Toast.makeText(context, "Formato no soportado", Toast.LENGTH_SHORT).show()
                    return
                }
            }

            if (file.exists()) {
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
            "CSV" -> "text/csv"
            else -> "*/*"
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "ElectroCAD: ${file.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir documento ($format)"))
    }

    private fun generatePng(
        context: Context,
        project: Project,
        elements: List<CadElement>,
        layerSettings: Map<String, LayerState>,
        isDarkMode: Boolean,
        settings: AppSettings
    ): File {
        val width = 2200
        val height = 1550
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(if (isDarkMode) 0xFF0B1220.toInt() else 0xFFFFFFFF.toInt())

        val legendW = 460f
        val tbH = 140f
        val planRect = Rect(36, 36, (width - legendW - 44).toInt(), (height - tbH - 48).toInt())
        CadPlanRenderer.drawPlanToNativeCanvas(canvas, planRect, elements, layerSettings, isDarkMode, settings, project)

        val legendRect = RectF(planRect.right + 16f, 36f, width - 36f, height - tbH - 48f)
        CadPlanRenderer.drawSymbolLegend(canvas, legendRect, elements, isDarkMode, settings)

        val tbRect = RectF(36f, height - tbH - 36f, width - 36f, height - 36f)
        CadPlanRenderer.drawTitleBlock(canvas, tbRect, project, isDarkMode)

        val cacheDir = File(context.cacheDir, "exports")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val safeName = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(cacheDir, "Plano_${safeName}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()
        return file
    }
}
