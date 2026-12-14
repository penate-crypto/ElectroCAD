package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ThemeMode
import com.example.ui.theme.ElectroCADTheme
import com.example.ui.theme.ElectroCard
import com.example.ui.theme.ElectroSectionIconBox
import com.example.ui.theme.ElectroTheme
import com.example.ui.theme.ElectroTitle
import com.example.ui.theme.HazardStripesCanvas
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Calendar
import java.util.Locale

private data class HomeSectionSpec(
    val id: String,
    val title: String,
    val description: String,
    val counterText: String,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit
)

private fun currentGreetingByHour(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Buenos días 👋"
        hour < 19 -> "Buenas tardes 👋"
        else -> "Buenas noches 👋"
    }
}

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenPlans: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenLoadSchedules: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenSymbols: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecent: (RecentDocumentItem) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val greeting = remember { currentGreetingByHour() }
    HomeScreenContent(
        state = state,
        greeting = greeting,
        onOpenPlans = onOpenPlans,
        onOpenCalculator = onOpenCalculator,
        onOpenLoadSchedules = onOpenLoadSchedules,
        onOpenBudgets = onOpenBudgets,
        onOpenProjects = onOpenProjects,
        onOpenSymbols = onOpenSymbols,
        onOpenSettings = onOpenSettings,
        onOpenRecent = onOpenRecent
    )
}

@Composable
fun HomeScreenContent(
    state: HomeUiState,
    greeting: String = "Buenos días 👋",
    onOpenPlans: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenLoadSchedules: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenSymbols: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecent: (RecentDocumentItem) -> Unit
) {
    val eColors = ElectroTheme.colors
    val eStyle = ElectroTheme.style

    val sections = listOf(
        HomeSectionSpec(
            id = "plans",
            title = "Planos eléctricos",
            description = "Lienzo CAD unifilar",
            counterText = "${state.plansCount} ${if (state.plansCount == 1) "plano" else "planos"}",
            icon = Icons.Rounded.Architecture,
            accent = eColors.sections.plans,
            onClick = onOpenPlans
        ),
        HomeSectionSpec(
            id = "calculator",
            title = "Calculadora eléctrica",
            description = "Fórmulas paso a paso",
            counterText = "15 fórmulas",
            icon = Icons.Rounded.Calculate,
            accent = eColors.sections.calculator,
            onClick = onOpenCalculator
        ),
        HomeSectionSpec(
            id = "loads",
            title = "Cuadro de carga",
            description = "Balance y protección NEC",
            counterText = "${state.loadSchedulesCount} ${if (state.loadSchedulesCount == 1) "cuadro" else "cuadros"}",
            icon = Icons.Rounded.TableChart,
            accent = eColors.sections.loads,
            onClick = onOpenLoadSchedules
        ),
        HomeSectionSpec(
            id = "budgets",
            title = "Presupuestos",
            description = "Materiales y mano de obra",
            counterText = "${state.budgetsCount} ${if (state.budgetsCount == 1) "cotiz." else "cotiz."}",
            icon = Icons.Rounded.RequestQuote,
            accent = eColors.sections.budgets,
            onClick = onOpenBudgets
        )
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isTablet = maxWidth >= 700.dp
            val columns = if (isTablet) 3 else 2

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .widthIn(max = 840.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header: Saludo + "¿Qué vamos a crear?" + Botones Librería y Ajustes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.userName.isNotBlank() && state.userName != "Electricista") {
                                "$greeting · ${state.userName}"
                            } else {
                                greeting
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        ElectroTitle(
                            text = "¿Qué vamos a crear?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(eStyle.fieldRadius),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(eStyle.fieldRadius))
                                .clickable(onClick = onOpenSymbols)
                                .testTag("home_symbols_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = "Librería de símbolos",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(eStyle.fieldRadius),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(eStyle.fieldRadius))
                                .clickable(onClick = onOpenSettings)
                                .testTag("home_settings_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Ajustes",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Bloque destacado "Proyecto completo" a todo el ancho
                FeaturedProjectHeroCard(
                    projectsCount = state.projectsCount,
                    onClick = onOpenProjects
                )

                // Cuadrícula de herramientas (2 cols móvil, 3 cols tablet)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sections.chunked(columns).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { spec ->
                                HomeSectionCard(
                                    spec = spec,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Sección RECIENTES
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECIENTES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Ver todo",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenProjects)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("home_recents_view_all")
                    )
                }

                if (state.recentDocs.isEmpty()) {
                    ElectroCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ElectroSectionIconBox(
                                icon = Icons.Rounded.History,
                                sectionColor = MaterialTheme.colorScheme.primary,
                                boxSize = 40.dp,
                                iconSize = 20.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                ElectroTitle(
                                    text = "Sin documentos recientes",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Crea tu primer plano, cuadro de carga o proyecto completo.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.recentDocs.forEach { doc ->
                            RecentDocumentRow(
                                item = doc,
                                onClick = { onOpenRecent(doc) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun FeaturedProjectHeroCard(
    projectsCount: Int,
    onClick: () -> Unit
) {
    val eColors = ElectroTheme.colors
    val eStyle = ElectroTheme.style
    val shape = RoundedCornerShape(eStyle.cardRadius)
    val contentColor = if (eStyle.isIndustrial) eColors.hazardText else eColors.onPrimary

    val shadowMod = if (eStyle.cardElevation > 0.dp) {
        Modifier.shadow(
            elevation = 10.dp,
            shape = shape,
            ambientColor = eColors.primary.copy(alpha = 0.25f),
            spotColor = eColors.primary.copy(alpha = 0.25f)
        )
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(shadowMod)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("home_card_projects")
    ) {
        if (eStyle.isIndustrial) {
            HazardStripesCanvas(
                colorA = eColors.hazardStripePrimary,
                colorB = eColors.hazardStripeSecondary,
                stripeWidth = 14.dp,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(eColors.heroGradientStart, eColors.heroGradientEnd),
                            start = Offset(0f, 0f),
                            end = Offset(900f, 600f)
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(eStyle.iconBoxRadius))
                            .background(contentColor.copy(alpha = if (eStyle.isIndustrial) 0.14f else 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderSpecial,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        ElectroTitle(
                            text = "Proyecto completo",
                            style = MaterialTheme.typography.titleLarge,
                            color = contentColor
                        )
                        Text(
                            text = "Todo junto, listo para entregar",
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor.copy(alpha = 0.86f)
                        )
                    }
                }

                if (projectsCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(eStyle.chipRadius),
                        color = contentColor.copy(alpha = if (eStyle.isIndustrial) 0.16f else 0.20f)
                    ) {
                        Text(
                            text = "$projectsCount ${if (projectsCount == 1) "proy." else "proy."}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = contentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 3 píldoras de pasos: 1 Plano › 2 Cuadro de carga › 3 Presupuesto
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HeroStepPill("1 Plano", contentColor, eStyle.chipRadius)
                Text("›", color = contentColor.copy(alpha = 0.8f), fontWeight = FontWeight.Bold)
                HeroStepPill("2 Cuadro de carga", contentColor, eStyle.chipRadius)
                Text("›", color = contentColor.copy(alpha = 0.8f), fontWeight = FontWeight.Bold)
                HeroStepPill("3 Presupuesto", contentColor, eStyle.chipRadius)
            }
        }
    }
}

@Composable
private fun HeroStepPill(
    label: String,
    contentColor: Color,
    radius: androidx.compose.ui.unit.Dp
) {
    Surface(
        shape = RoundedCornerShape(radius),
        color = contentColor.copy(alpha = 0.16f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun HomeSectionCard(
    spec: HomeSectionSpec,
    modifier: Modifier = Modifier
) {
    ElectroCard(
        topAccentColor = spec.accent,
        onClick = spec.onClick,
        modifier = modifier.testTag("home_card_${spec.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                ElectroSectionIconBox(
                    icon = spec.icon,
                    sectionColor = spec.accent,
                    boxSize = 42.dp,
                    iconSize = 22.dp
                )
                Text(
                    text = spec.counterText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ElectroTitle(
                    text = spec.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = spec.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecentDocumentRow(
    item: RecentDocumentItem,
    onClick: () -> Unit
) {
    val eColors = ElectroTheme.colors
    val eStyle = ElectroTheme.style
    val (accent, icon) = when (item.type) {
        RecentDocType.PLAN -> eColors.sections.plans to Icons.Rounded.Architecture
        RecentDocType.LOAD_SCHEDULE -> eColors.sections.loads to Icons.Rounded.TableChart
        RecentDocType.BUDGET -> eColors.sections.budgets to Icons.Rounded.RequestQuote
        RecentDocType.PROJECT -> eColors.sections.projects to Icons.Rounded.FolderSpecial
    }

    val shape = RoundedCornerShape(eStyle.fieldRadius)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("home_recent_${item.type.name}_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ElectroSectionIconBox(
                icon = icon,
                sectionColor = accent,
                boxSize = 40.dp,
                iconSize = 20.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.type.label} · ${item.subtitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Abrir",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private val previewHomeState = HomeUiState(
    userName = "Ing. M. Torres",
    plansCount = 8,
    calculationsCount = 15,
    loadSchedulesCount = 3,
    budgetsCount = 4,
    projectsCount = 2,
    recentDocs = listOf(
        RecentDocumentItem(1L, "Residencia Los Robles", "Familia Gómez · 1:50", RecentDocType.PROJECT, 1734130000000L),
        RecentDocumentItem(2L, "Plano Planta Baja", "Escala 1:50 · 24 elementos", RecentDocType.PLAN, 1734120000000L),
        RecentDocumentItem(3L, "Cuadro Principal TP-1", "120/240 V · 12 espacios", RecentDocType.LOAD_SCHEDULE, 1734110000000L),
        RecentDocumentItem(4L, "Cotización Local Comercial", "USD · Vigencia 30 días", RecentDocType.BUDGET, 1734100000000L)
    )
)

@Preview(name = "Inicio - Claro Profesional", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun PreviewHomeLight() {
    ElectroCADTheme(themeMode = ThemeMode.LIGHT) {
        HomeScreenContent(
            state = previewHomeState,
            greeting = "Buenos días 👋",
            onOpenPlans = {}, onOpenCalculator = {}, onOpenLoadSchedules = {},
            onOpenBudgets = {}, onOpenProjects = {}, onOpenSymbols = {},
            onOpenSettings = {}, onOpenRecent = {}
        )
    }
}

@Preview(name = "Inicio - Industrial Voltaje", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun PreviewHomeDark() {
    ElectroCADTheme(themeMode = ThemeMode.DARK) {
        HomeScreenContent(
            state = previewHomeState,
            greeting = "Buenos días 👋",
            onOpenPlans = {}, onOpenCalculator = {}, onOpenLoadSchedules = {},
            onOpenBudgets = {}, onOpenProjects = {}, onOpenSymbols = {},
            onOpenSettings = {}, onOpenRecent = {}
        )
    }
}
