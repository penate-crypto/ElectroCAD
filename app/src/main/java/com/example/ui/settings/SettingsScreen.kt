package com.example.ui.settings

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppSettings
import com.example.data.AppSettingsRepository
import com.example.data.SwitchNotationMode
import com.example.data.ThemeMode
import com.example.ui.pdf.CreatorProfile
import com.example.ui.pdf.PdfCustomizationDialog
import com.example.ui.theme.DarkElectroColors
import com.example.ui.theme.ElectroCard
import com.example.ui.theme.ElectroTheme
import com.example.ui.theme.ElectroTitle
import com.example.ui.theme.LightElectroColors
import com.example.ui.theme.TechnicalTagStyle
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsRepo = remember { AppSettingsRepository.getInstance(context) }
    val settings by settingsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
    val eStyle = ElectroTheme.style

    var fullName by remember(settings.creatorProfile.fullName) { mutableStateOf(settings.creatorProfile.fullName) }
    var titleRole by remember(settings.creatorProfile.title) { mutableStateOf(settings.creatorProfile.title) }
    var company by remember(settings.creatorProfile.company) { mutableStateOf(settings.creatorProfile.company) }
    var phone by remember(settings.creatorProfile.phone) { mutableStateOf(settings.creatorProfile.phone) }
    var email by remember(settings.creatorProfile.email) { mutableStateOf(settings.creatorProfile.email) }
    var license by remember(settings.creatorProfile.licenseNumber) { mutableStateOf(settings.creatorProfile.licenseNumber) }
    var logoPath by remember(settings.creatorProfile.logoPath) { mutableStateOf(settings.creatorProfile.logoPath) }
    var signaturePath by remember(settings.creatorProfile.signaturePath) { mutableStateOf(settings.creatorProfile.signaturePath) }

    var showDefaultPdfDialog by remember { mutableStateOf(false) }

    fun copyPickedImage(uri: android.net.Uri, prefix: String): String? {
        return try {
            val dir = File(context.filesDir, "branding").apply { if (!exists()) mkdirs() }
            val target = File(dir, "${prefix}_${System.currentTimeMillis()}.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            target.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            copyPickedImage(uri, "creator_logo")?.let { logoPath = it }
        }
    }

    val signaturePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            copyPickedImage(uri, "creator_sig")?.let { signaturePath = it }
        }
    }

    val logoBitmap = remember(logoPath) {
        if (logoPath.isNotBlank() && File(logoPath).exists()) BitmapFactory.decodeFile(logoPath)?.asImageBitmap() else null
    }
    val signatureBitmap = remember(signaturePath) {
        if (signaturePath.isNotBlank() && File(signaturePath).exists()) BitmapFactory.decodeFile(signaturePath)?.asImageBitmap() else null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { ElectroTitle("Ajustes", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Regresar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Apariencia (Claro Profesional / Industrial Voltaje / Según el sistema)
                ElectroCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "APARIENCIA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Elige entre Claro Profesional (alta legibilidad al sol) o Industrial Voltaje (alto contraste).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemePreviewOptionCard(
                                mode = ThemeMode.LIGHT,
                                label = "Claro",
                                subtitle = "Profesional",
                                selected = settings.themeMode == ThemeMode.LIGHT,
                                onClick = { scope.launch { settingsRepo.updateThemeMode(ThemeMode.LIGHT) } },
                                modifier = Modifier.weight(1f)
                            )
                            ThemePreviewOptionCard(
                                mode = ThemeMode.DARK,
                                label = "Oscuro",
                                subtitle = "Industrial",
                                selected = settings.themeMode == ThemeMode.DARK,
                                onClick = { scope.launch { settingsRepo.updateThemeMode(ThemeMode.DARK) } },
                                modifier = Modifier.weight(1f)
                            )
                            ThemePreviewOptionCard(
                                mode = ThemeMode.SYSTEM,
                                label = "Sistema",
                                subtitle = "Automático",
                                selected = settings.themeMode == ThemeMode.SYSTEM,
                                onClick = { scope.launch { settingsRepo.updateThemeMode(ThemeMode.SYSTEM) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 2. Perfil del creador (PDFs)
                ElectroCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "PERFIL DEL CREADOR (PDFS)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val fieldShape = RoundedCornerShape(eStyle.fieldRadius)
                        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Nombre completo") }, singleLine = true, shape = fieldShape, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = titleRole, onValueChange = { titleRole = it }, label = { Text("Título / Cargo") }, singleLine = true, shape = fieldShape, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Empresa / Estudio") }, singleLine = true, shape = fieldShape, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Teléfono") }, singleLine = true, shape = fieldShape, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = license, onValueChange = { license = it }, label = { Text("Registro / Carnet") }, singleLine = true, shape = fieldShape, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Correo electrónico") }, singleLine = true, shape = fieldShape, modifier = Modifier.fillMaxWidth())

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                shape = RoundedCornerShape(eStyle.fieldRadius),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (logoBitmap != null) "Cambiar logo" else "Subir logo")
                            }
                            OutlinedButton(
                                onClick = { signaturePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                shape = RoundedCornerShape(eStyle.fieldRadius),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (signatureBitmap != null) "Cambiar firma" else "Subir firma")
                            }
                        }

                        if (logoBitmap != null || signatureBitmap != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                logoBitmap?.let {
                                    Image(bitmap = it, contentDescription = "Logo", contentScale = ContentScale.Fit, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(eStyle.iconBoxRadius)))
                                }
                                signatureBitmap?.let {
                                    Image(bitmap = it, contentDescription = "Firma", contentScale = ContentScale.Fit, modifier = Modifier.height(44.dp).width(96.dp).clip(RoundedCornerShape(eStyle.iconBoxRadius)))
                                }
                            }
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    settingsRepo.saveCreatorProfile(
                                        CreatorProfile(
                                            fullName = fullName.trim(),
                                            title = titleRole.trim(),
                                            company = company.trim(),
                                            phone = phone.trim(),
                                            email = email.trim(),
                                            licenseNumber = license.trim(),
                                            logoPath = logoPath,
                                            signaturePath = signaturePath
                                        ),
                                        markOnboardingDone = true
                                    )
                                    Toast.makeText(context, "Perfil profesional guardado", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(eStyle.buttonRadius),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("settings_save_profile_btn")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Guardar perfil", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // 3. Estilo PDF predeterminado
                ElectroCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ESTILO PDF PREDETERMINADO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Plantilla actual: ${settings.defaultPdfStyle.template.title} · ${settings.defaultPdfStyle.pageSize.title} (${settings.defaultPdfStyle.orientation.title})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showDefaultPdfDialog = true },
                            shape = RoundedCornerShape(eStyle.buttonRadius),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("settings_edit_pdf_style_btn")
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Editar estilo PDF", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // 4. Simbología eléctrica
                ElectroCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "SIMBOLOGÍA DE INTERRUPTORES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        SwitchNotationMode.entries.forEach { mode ->
                            val selected = settings.switchNotationMode == mode
                            val rowShape = RoundedCornerShape(eStyle.fieldRadius)
                            Surface(
                                shape = rowShape,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .clickable { scope.launch { settingsRepo.updateSwitchNotationMode(mode) } }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = selected, onClick = { scope.launch { settingsRepo.updateSwitchNotationMode(mode) } })
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text(mode.title, style = MaterialTheme.typography.titleSmall)
                                        Text(mode.subtitle, style = TechnicalTagStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Interruptores con círculo", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (settings.switchWithCircle) "Letra S dentro de círculo unifilar" else "Solo letra S sin círculo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.switchWithCircle,
                                onCheckedChange = { scope.launch { settingsRepo.updateSwitchWithCircle(it) } }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showDefaultPdfDialog) {
        PdfCustomizationDialog(
            initialStyle = settings.defaultPdfStyle.withCreatorFallback(settings.creatorProfile),
            documentTitle = "Documento de Ejemplo",
            documentSubtitle = "Estilo PDF predeterminado para ElectroCAD",
            documentTypeLabel = "PLANTILLA PREDETERMINADA",
            confirmLabel = "Guardar estilo predeterminado",
            onDismiss = { showDefaultPdfDialog = false },
            onConfirm = { newStyle, _ ->
                scope.launch {
                    settingsRepo.updateDefaultPdfStyle(newStyle)
                    Toast.makeText(context, "Estilo PDF predeterminado guardado", Toast.LENGTH_SHORT).show()
                }
                showDefaultPdfDialog = false
            }
        )
    }
}

@Composable
private fun ThemePreviewOptionCard(
    mode: ThemeMode,
    label: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val eStyle = ElectroTheme.style
    val shape = RoundedCornerShape(eStyle.fieldRadius)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("settings_theme_${mode.name}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Miniatura visual del tema
            when (mode) {
                ThemeMode.LIGHT -> MiniThemeThumbnail(
                    bg = LightElectroColors.background,
                    surface = LightElectroColors.surface,
                    primary = LightElectroColors.primary,
                    outline = LightElectroColors.outline
                )
                ThemeMode.DARK -> MiniThemeThumbnail(
                    bg = DarkElectroColors.background,
                    surface = DarkElectroColors.surface,
                    primary = DarkElectroColors.primary,
                    outline = DarkElectroColors.outline
                )
                ThemeMode.SYSTEM -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        MiniThemeThumbnail(
                            bg = LightElectroColors.background,
                            surface = LightElectroColors.surface,
                            primary = LightElectroColors.primary,
                            outline = LightElectroColors.outline,
                            fillHeight = true
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        MiniThemeThumbnail(
                            bg = DarkElectroColors.background,
                            surface = DarkElectroColors.surface,
                            primary = DarkElectroColors.primary,
                            outline = DarkElectroColors.outline,
                            fillHeight = true
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun MiniThemeThumbnail(
    bg: Color,
    surface: Color,
    primary: Color,
    outline: Color,
    fillHeight: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, outline),
        modifier = if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(54.dp)
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(primary)
            )
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(surface)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(surface)
                )
            }
        }
    }
}
