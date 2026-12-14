package com.example.ui.cad

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.Project
import com.example.ui.theme.ElectroTheme
import com.example.ui.theme.ElectroTitle
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadEditorTopBar(
    project: Project?,
    canUndo: Boolean,
    canRedo: Boolean,
    showGrid: Boolean,
    snapToGrid: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleSnap: () -> Unit,
    onOpenLayers: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val eStyle = ElectroTheme.style
    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = {
                Column {
                    ElectroTitle(
                        text = project?.name ?: "Editor CAD",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Nivel 1 · ESC ${project?.scale ?: "1:50"} · ${project?.unitOfMeasure ?: "m"}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Regresar")
                }
            },
            actions = {
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.width(36.dp).testTag("editor_undo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Deshacer", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.width(36.dp).testTag("editor_redo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Rehacer", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.width(36.dp).testTag("editor_settings_btn")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Configuración", modifier = Modifier.size(18.dp))
                }
                Button(
                    onClick = onOpenExport,
                    shape = RoundedCornerShape(eStyle.fieldRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .padding(start = 4.dp, end = 8.dp)
                        .height(36.dp)
                        .testTag("editor_export_btn")
                ) {
                    Icon(Icons.Rounded.IosShare, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (eStyle.uppercaseTitles) "EXPORTAR" else "Exportar",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}

private data class CadToolItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val opensLayers: Boolean = false
)

@Composable
fun CadFloatingToolRail(
    activeTool: String,
    selectedSymbolType: String,
    settings: AppSettings,
    onSelectTool: (String) -> Unit,
    onOpenSymbolPalette: () -> Unit,
    onOpenLayers: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val eStyle = ElectroTheme.style
    val tools = listOf(
        CadToolItem("SELECT", "Sel.", Icons.Rounded.NearMe),
        CadToolItem("WALL", "Muro", Icons.Rounded.HorizontalRule),
        CadToolItem("CONDUIT", "Tubo", Icons.Rounded.Timeline),
        CadToolItem("ROOM_LABEL", "Texto", Icons.Rounded.Title),
        CadToolItem("LAYERS", "Capas", Icons.Rounded.Layers, opensLayers = true)
    )

    Surface(
        shape = RoundedCornerShape(eStyle.cardRadius.coerceAtMost(16.dp)),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = eStyle.cardElevation,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .padding(vertical = 6.dp, horizontal = 5.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            tools.forEach { tool ->
                val isSelected = activeTool == tool.id
                CadToolRailButton(
                    icon = tool.icon,
                    label = tool.label,
                    isSelected = isSelected,
                    iconSizeDp = settings.iconSize,
                    onClick = {
                        if (tool.opensLayers) {
                            onOpenLayers()
                        } else {
                            onSelectTool(tool.id)
                        }
                    },
                    testTag = "tool_btn_${tool.id.lowercase()}"
                )
            }
        }
    }
}

@Composable
private fun CadToolRailButton(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    iconSizeDp: Float,
    onClick: () -> Unit,
    testTag: String
) {
    val eStyle = ElectroTheme.style
    val bgColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fgColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .width(48.dp)
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(eStyle.iconBoxRadius))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fgColor,
            modifier = Modifier.size(iconSizeDp.coerceIn(18f, 22f).dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}
