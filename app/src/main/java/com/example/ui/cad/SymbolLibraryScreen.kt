package com.example.ui.cad

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppSettings
import com.example.data.AppSettingsRepository
import com.example.data.SwitchNotationMode
import com.example.ui.theme.ElectroTitle
import com.example.ui.theme.LocalBlueprintColors
import com.example.ui.theme.TechnicalTagStyle
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SymbolLibraryScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settingsRepo = remember { AppSettingsRepository.getInstance(context) }
    val settings by settingsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()

    SymbolLibraryContent(
        settings = settings,
        onBack = onBack,
        onToggleNotationMode = { nextMode ->
            scope.launch { settingsRepo.updateSwitchNotationMode(nextMode) }
        },
        onToggleSwitchCircle = { withCircle ->
            scope.launch { settingsRepo.updateSwitchWithCircle(withCircle) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SymbolLibraryContent(
    settings: AppSettings,
    onBack: () -> Unit,
    onToggleNotationMode: (SwitchNotationMode) -> Unit = {},
    onToggleSwitchCircle: (Boolean) -> Unit = {}
) {
    val bpColors = LocalBlueprintColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<SymbolCategory?>(null) }

    val filteredSymbols = remember(searchQuery, selectedCategory, settings.switchNotationMode) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        ElectricalSymbols.allSymbols.filter { spec ->
            val catMatch = selectedCategory == null || spec.category == selectedCategory
            val code = ElectricalSymbols.getShortCode(spec.type, settings.switchNotationMode).lowercase(Locale.ROOT)
            val textMatch = q.isEmpty() ||
                spec.name.lowercase(Locale.ROOT).contains(q) ||
                spec.description.lowercase(Locale.ROOT).contains(q) ||
                code.contains(q)
            catMatch && textMatch
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        ElectroTitle("Librería de Símbolos", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "${ElectricalSymbols.allSymbols.size} símbolos unifilares · ${settings.switchNotationMode.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("symbol_library_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search & Notation quick strip
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, bpColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar por nombre, sigla (S3V, GFCI, TP)...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Limpiar")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("symbol_library_search")
                    )

                    // Notation & Style Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isCountMode = settings.switchNotationMode == SwitchNotationMode.COUNT_BASED
                        FilterChip(
                            selected = isCountMode,
                            onClick = {
                                onToggleNotationMode(
                                    if (isCountMode) SwitchNotationMode.WAYS_BASED else SwitchNotationMode.COUNT_BASED
                                )
                            },
                            label = {
                                Text(
                                    if (isCountMode) "Norma: S, S2, S3V" else "Norma: S, 2S, S3",
                                    style = TechnicalTagStyle
                                )
                            }
                        )
                        FilterChip(
                            selected = settings.switchWithCircle,
                            onClick = { onToggleSwitchCircle(!settings.switchWithCircle) },
                            label = {
                                Text(if (settings.switchWithCircle) "Interruptor: Con círculo" else "Interruptor: Sin círculo")
                            }
                        )
                    }

                    // Category Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("Todos (${ElectricalSymbols.allSymbols.size})") }
                        )
                        SymbolCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(cat.displayName) }
                            )
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 165.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredSymbols, key = { it.type }) { spec ->
                    SymbolLibraryCard(
                        spec = spec,
                        settings = settings
                    )
                }
            }
        }
    }
}

@Composable
private fun SymbolLibraryCard(
    spec: SymbolSpec,
    settings: AppSettings
) {
    val bpColors = LocalBlueprintColors.current
    val symbolColor = spec.category.colorForTheme(bpColors.isDark)
    val code = ElectricalSymbols.getShortCode(spec.type, settings.switchNotationMode)
    val renderCache = remember { SymbolRenderCache() }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bpColors.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("symbol_card_${spec.type}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top code + category badge row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = symbolColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = code,
                        style = TechnicalTagStyle.copy(fontWeight = FontWeight.Bold),
                        color = symbolColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (spec.defaultWatts > 0f) {
                    Text(
                        text = "${spec.defaultWatts.toInt()} W",
                        style = TechnicalTagStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Large live Canvas preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sampleControl = if (spec.supportsControlLetter) "a" else ""
                    ElectricalSymbols.drawToCompose(
                        drawScope = this,
                        symbolType = spec.type,
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = minOf(size.width, size.height) * 0.28f,
                        color = symbolColor,
                        settings = settings,
                        controlLetters = sampleControl,
                        cache = renderCache
                    )
                }
            }

            Text(
                text = spec.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = spec.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
