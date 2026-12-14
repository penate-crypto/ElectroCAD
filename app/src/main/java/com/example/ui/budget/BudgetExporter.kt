package com.example.ui.budget

import android.content.Context
import android.widget.Toast
import com.example.data.*
import com.example.ui.cad.CadExporter
import com.example.ui.pdf.PdfStyle
import com.example.ui.pdf.UnifiedPdfRenderer
import java.io.File
import java.io.FileWriter
import java.util.Locale

object BudgetExporter {

    fun exportBudget(
        context: Context,
        budget: Budget,
        materials: List<ProjectMaterial>,
        labors: List<ProjectLabor>,
        format: String,
        pdfStyle: PdfStyle = PdfStyle()
    ) {
        try {
            val file = when (format.uppercase(Locale.ROOT)) {
                "PDF" -> UnifiedPdfRenderer.generateBudgetPdf(
                    context = context,
                    budget = budget,
                    materials = materials,
                    labors = labors,
                    style = pdfStyle
                )
                "CSV" -> generateBudgetCsv(context, budget, materials, labors)
                else -> {
                    Toast.makeText(context, "Formato no soportado", Toast.LENGTH_SHORT).show()
                    return
                }
            }

            if (file.exists()) {
                CadExporter.shareFile(context, file, format)
            } else {
                Toast.makeText(context, "Error al generar el archivo", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun generateBudgetCsv(
        context: Context,
        budget: Budget,
        materials: List<ProjectMaterial>,
        labors: List<ProjectLabor>
    ): File {
        val cacheDir = File(context.cacheDir, "exports")
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val cleanName = budget.name.ifBlank { "Presupuesto" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(cacheDir, "Presupuesto_${cleanName}.csv")

        FileWriter(file).use { writer ->
            writer.append("Tipo,Código,Descripción,Categoría,Unidad,Cantidad,Precio Unitario,Subtotal\n")
            materials.forEach { m ->
                val sub = m.quantity * m.priceUnit
                writer.append("Material,\"${m.code}\",\"${m.description}\",\"${m.category}\",\"${m.unit}\",${m.quantity},${m.priceUnit},$sub\n")
            }
            labors.forEach { l ->
                val sub = l.quantity * l.rateUnit
                writer.append("Mano de Obra,\"${l.code}\",\"${l.description}\",\"${l.category}\",\"${l.unit}\",${l.quantity},${l.rateUnit},$sub\n")
            }
        }
        return file
    }
}
