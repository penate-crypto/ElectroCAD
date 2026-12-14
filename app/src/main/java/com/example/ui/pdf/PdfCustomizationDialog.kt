package com.example.ui.pdf

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalBlueprintColors
import com.example.ui.theme.TechnicalMonoFontFamily
import java.io.File
import java.io.FileOutputStream

/**
 * Copies a picked photo from Android Photo Picker into app-internal branding storage
 * (zero storage permissions needed, Play Policy compliant).
 */
fun copyPickedImageToInternal(context: Context, uri: Uri, filename: String): String {
    return try {
        val dir = File(context.filesDir, "branding")
        if (!dir.exists()) dir.mkdirs()
        val dest = File(dir, filename)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        }
        dest.absolutePath
    } catch (_: Exception) {
        ""
    }
}

@Composable
fun PdfCustomizationDialog(
    initialStyle: PdfStyle,
    documentTitle: String,
    documentSubtitle: String = "",
    documentTypeLabel: String = "",
    clientName: String = "",
    confirmLabel: String = "Exportar PDF",
    onConfirm: (style: PdfStyle, saveAsDefault: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        PdfCustomizationDialogContent(
            initialStyle = initialStyle,
            documentTitle = documentTitle,
            documentSubtitle = documentSubtitle,
            documentTypeLabel = documentTypeLabel,
            clientName = clientName,
            confirmLabel = confirmLabel,
            onConfirm = onConfirm,
            onDismiss = onDismiss
        )
    }
}

@Composable
fun PdfCustomizationDialogContent(
    initialStyle: PdfStyle,
    documentTitle: String,
    documentSubtitle: String = "",
    documentTypeLabel: String = "",
    clientName: String = "",
    confirmLabel: String = "Exportar PDF",
    onConfirm: (style: PdfStyle, saveAsDefault: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val bpColors = LocalBlueprintColors.current
    var style by remember(initialStyle) { mutableStateOf(initialStyle) }
    var saveAsDefault by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val path = copyPickedImageToInternal(context, uri, "pdf_logo_${System.currentTimeMillis()}.png")
            if (path.isNotBlank()) style = style.copy(creatorLogoPath = path)
        }
    }
    val sigPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val path = copyPickedImageToInternal(context, uri, "pdf_sig_${System.currentTimeMillis()}.png")
            if (path.isNotBlank()) style = style.copy(creatorSignaturePath = path)
        }
    }

    val effectiveSubtitle = documentSubtitle.ifBlank { documentTypeLabel }
    val previewBitmap = remember(style, documentTitle, effectiveSubtitle, clientName) {
        UnifiedPdfRenderer.renderPreviewBitmap(
            style = style,
            documentTitle = documentTitle,
            documentSubtitle = effectiveSubtitle,
            clientName = clientName.ifBlank { "Cliente" }
        )
    }

    val customColorChoices = remember {
        listOf("#0E7490", "#1D4ED8", "#047857", "#B45309", "#B91C1C", "#6D28D9", "#334155", "#0F766E")
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, bpColors.border),
        modifier = Modifier
            .fillMaxWidth(0.95f)
            .fillMaxHeight(0.92f)
            .testTag("pdf_customization_dialog")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Personalizar PDF", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Vista previa en vivo · ${style.template.title} · ${style.pageSize.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar")
                }
            }

            HorizontalDivider(color = bpColors.border)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live Preview Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, bpColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Vista previa — Página 1",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "Vista previa de la primera página PDF",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(185.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, bpColors.border, RoundedCornerShape(8.dp))
                        )
                    }
                }

                // 1. Template / Style
                Text("Plantilla / Estilo", style = MaterialTheme.typography.titleSmall)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PdfTemplate.entries.chunked(2).forEach { rowTemplates ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowTemplates.forEach { tpl ->
                                FilterChip(
                                    selected = style.template == tpl,
                                    onClick = { style = style.copy(template = tpl) },
                                    label = { Text(tpl.title, maxLines = 1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pdf_tpl_${tpl.name}")
                                )
                            }
                        }
                    }
                }

                // 2. Color Palette
                Text("Paleta de colores", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PdfColorPalette.presets.forEach { pal ->
                        val selected = style.paletteId == pal.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { style = style.copy(paletteId = pal.id) }
                                .padding(4.dp)
                                .testTag("pdf_pal_${pal.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(pal.primaryCompose)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else bpColors.border,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(pal.secondaryCompose)
                                )
                            }
                            Text(
                                pal.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                    FilterChip(
                        selected = style.paletteId == "CUSTOM",
                        onClick = { style = style.copy(paletteId = "CUSTOM") },
                        label = { Text("Personalizada") }
                    )
                }

                if (style.paletteId == "CUSTOM") {
                    Text("Color primario personalizado", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        customColorChoices.forEach { hex ->
                            val c = Color(PdfColorPalette.parseHexColor(hex, 0xFF0E7490.toInt()))
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        if (style.customPrimaryHex.equals(hex, true)) 3.dp else 1.dp,
                                        Color.White,
                                        CircleShape
                                    )
                                    .clickable { style = style.copy(customPrimaryHex = hex) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = style.customPrimaryHex,
                            onValueChange = { style = style.copy(customPrimaryHex = it) },
                            label = { Text("Hex primario") },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(fontFamily = TechnicalMonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = style.customSecondaryHex,
                            onValueChange = { style = style.copy(customSecondaryHex = it) },
                            label = { Text("Hex secundario") },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(fontFamily = TechnicalMonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 3. Creator Details
                Text("Datos del creador", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = style.creatorName,
                    onValueChange = { style = style.copy(creatorName = it) },
                    label = { Text("Nombre del creador") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("pdf_creator_name")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = style.creatorTitle,
                        onValueChange = { style = style.copy(creatorTitle = it) },
                        label = { Text("Título / Cargo") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = style.creatorLicense,
                        onValueChange = { style = style.copy(creatorLicense = it) },
                        label = { Text("Registro / Carnet") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = style.creatorCompany,
                        onValueChange = { style = style.copy(creatorCompany = it) },
                        label = { Text("Empresa") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = style.creatorContact,
                        onValueChange = { style = style.copy(creatorContact = it) },
                        label = { Text("Contacto") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (style.creatorLogoPath.isNotBlank()) "Cambiar logo" else "Agregar logo")
                    }
                    OutlinedButton(
                        onClick = {
                            sigPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (style.creatorSignaturePath.isNotBlank()) "Cambiar firma" else "Agregar firma")
                    }
                }

                // 4. Page & Orientation & Margins
                Text("Configuración de hoja", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PdfPageSize.entries.forEach { size ->
                        FilterChip(
                            selected = style.pageSize == size,
                            onClick = { style = style.copy(pageSize = size) },
                            label = { Text(size.title) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PdfOrientation.entries.forEach { ori ->
                        FilterChip(
                            selected = style.orientation == ori,
                            onClick = { style = style.copy(orientation = ori) },
                            label = { Text(ori.title) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PdfMargins.entries.forEach { m ->
                        FilterChip(
                            selected = style.margins == m,
                            onClick = { style = style.copy(margins = m) },
                            label = { Text(m.title) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { saveAsDefault = !saveAsDefault }
                        .padding(vertical = 4.dp)
                ) {
                    Checkbox(
                        checked = saveAsDefault,
                        onCheckedChange = { saveAsDefault = it },
                        modifier = Modifier.testTag("pdf_save_default_checkbox")
                    )
                    Text("Guardar como predeterminado", style = MaterialTheme.typography.bodyMedium)
                }
            }

            HorizontalDivider(color = bpColors.border)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = { onConfirm(style, saveAsDefault) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.4f).testTag("pdf_confirm_export_btn")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(confirmLabel)
                }
            }
        }
    }
}
