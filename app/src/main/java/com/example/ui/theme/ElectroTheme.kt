package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale

@Immutable
data class ElectroSectionColors(
    val plans: Color,
    val calculator: Color,
    val loads: Color,
    val budgets: Color,
    val projects: Color
)

@Immutable
data class ElectroPlanColors(
    val canvasBackground: Color,
    val walls: Color,
    val lamps: Color,
    val switches: Color,
    val outlets: Color,
    val panel: Color,
    val conduit: Color,
    val roomLabels: Color,
    val selection: Color,
    val selectionHalo: Color,
    val gridLine: Color,
    val gridMajor: Color,
    val labelBackdrop: Color
)

@Immutable
data class ElectroColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val outline: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val error: Color,
    val success: Color,
    val warning: Color,
    val sections: ElectroSectionColors,
    val plan: ElectroPlanColors,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val hazardStripePrimary: Color,
    val hazardStripeSecondary: Color,
    val hazardFooterDark: Color,
    val hazardText: Color,
    val cardShadow: Color,
    val welcomeLogoStart: Color,
    val welcomeLogoEnd: Color,
    val welcomeLogoShadow: Color
)

@Immutable
data class ElectroStyle(
    val isIndustrial: Boolean,
    val uppercaseTitles: Boolean,
    val appDisplayName: String,
    val buttonRadius: Dp,
    val cardRadius: Dp,
    val fieldRadius: Dp,
    val iconBoxRadius: Dp,
    val logoRadius: Dp,
    val chipRadius: Dp,
    val cardElevation: Dp,
    val cardTopBorderWidth: Dp,
    val filledSectionIcons: Boolean,
    val showHazardFooter: Boolean,
    val showLogoOffsetShadow: Boolean
)

val LightElectroColors = ElectroColors(
    isDark = false,
    background = LightBackground,
    surface = LightSurface,
    surfaceVariant = LightSurfaceVariant,
    outline = LightOutline,
    onSurface = LightOnSurface,
    onSurfaceVariant = LightOnSurfaceVariant,
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    error = LightError,
    success = LightSuccess,
    warning = LightWarning,
    sections = ElectroSectionColors(
        plans = LightSectionPlans,
        calculator = LightSectionCalculator,
        loads = LightSectionLoads,
        budgets = LightSectionBudgets,
        projects = LightSectionProjects
    ),
    plan = ElectroPlanColors(
        canvasBackground = LightPlanCanvas,
        walls = LightPlanWalls,
        lamps = LightPlanLamps,
        switches = LightPlanSwitches,
        outlets = LightPlanOutlets,
        panel = LightPlanPanel,
        conduit = LightPlanConduit,
        roomLabels = LightPlanRoomLabels,
        selection = LightPrimary,
        selectionHalo = LightPrimary.copy(alpha = 0.25f),
        gridLine = LightPrimary.copy(alpha = 0.05f),
        gridMajor = LightPrimary.copy(alpha = 0.11f),
        labelBackdrop = LightSurface.copy(alpha = 0.90f)
    ),
    heroGradientStart = LightHeroGradientStart,
    heroGradientEnd = LightHeroGradientEnd,
    hazardStripePrimary = LightPrimary,
    hazardStripeSecondary = LightHeroGradientEnd,
    hazardFooterDark = LightOnSurface,
    hazardText = LightOnPrimary,
    cardShadow = LightCardShadow.copy(alpha = 0.06f),
    welcomeLogoStart = LightLogoGradientStart,
    welcomeLogoEnd = LightLogoGradientEnd,
    welcomeLogoShadow = LightPrimary.copy(alpha = 0.28f)
)

val DarkElectroColors = ElectroColors(
    isDark = true,
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    outline = DarkOutline,
    onSurface = DarkOnSurface,
    onSurfaceVariant = DarkOnSurfaceVariant,
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    error = DarkError,
    success = DarkSuccess,
    warning = DarkWarning,
    sections = ElectroSectionColors(
        plans = DarkSectionPlans,
        calculator = DarkSectionCalculator,
        loads = DarkSectionLoads,
        budgets = DarkSectionBudgets,
        projects = DarkSectionProjects
    ),
    plan = ElectroPlanColors(
        canvasBackground = DarkPlanCanvas,
        walls = DarkPlanWalls,
        lamps = DarkPlanLamps,
        switches = DarkPlanSwitches,
        outlets = DarkPlanOutlets,
        panel = DarkPlanPanel,
        conduit = DarkPlanConduit,
        roomLabels = DarkPlanRoomLabels,
        selection = DarkPrimary,
        selectionHalo = DarkPrimary.copy(alpha = 0.25f),
        gridLine = DarkPrimary.copy(alpha = 0.05f),
        gridMajor = DarkPrimary.copy(alpha = 0.11f),
        labelBackdrop = DarkPlanCanvas.copy(alpha = 0.88f)
    ),
    heroGradientStart = DarkHazardStripePrimary,
    heroGradientEnd = DarkHazardStripeSecondary,
    hazardStripePrimary = DarkHazardStripePrimary,
    hazardStripeSecondary = DarkHazardStripeSecondary,
    hazardFooterDark = DarkHazardFooterDark,
    hazardText = DarkOnPrimary,
    cardShadow = Color.Transparent,
    welcomeLogoStart = DarkPrimary,
    welcomeLogoEnd = DarkPrimary,
    welcomeLogoShadow = DarkLogoOffsetShadow
)

val LightElectroStyle = ElectroStyle(
    isIndustrial = false,
    uppercaseTitles = false,
    appDisplayName = "ElectroCAD",
    buttonRadius = 16.dp,
    cardRadius = 22.dp,
    fieldRadius = 14.dp,
    iconBoxRadius = 14.dp,
    logoRadius = 32.dp,
    chipRadius = 99.dp,
    cardElevation = 4.dp,
    cardTopBorderWidth = 0.dp,
    filledSectionIcons = false,
    showHazardFooter = false,
    showLogoOffsetShadow = false
)

val DarkElectroStyle = ElectroStyle(
    isIndustrial = true,
    uppercaseTitles = true,
    appDisplayName = "ELECTROCAD",
    buttonRadius = 8.dp,
    cardRadius = 10.dp,
    fieldRadius = 8.dp,
    iconBoxRadius = 6.dp,
    logoRadius = 14.dp,
    chipRadius = 8.dp,
    cardElevation = 0.dp,
    cardTopBorderWidth = 3.dp,
    filledSectionIcons = true,
    showHazardFooter = true,
    showLogoOffsetShadow = true
)

val LocalElectroColors = staticCompositionLocalOf { LightElectroColors }
val LocalElectroStyle = staticCompositionLocalOf { LightElectroStyle }

object ElectroTheme {
    val colors: ElectroColors
        @Composable
        @ReadOnlyComposable
        get() = LocalElectroColors.current

    val style: ElectroStyle
        @Composable
        @ReadOnlyComposable
        get() = LocalElectroStyle.current
}

/**
 * Título adaptativo al sistema de diseño: normal en Claro Profesional y en MAYÚSCULAS en Industrial Voltaje.
 */
@Composable
fun ElectroTitle(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null
) {
    val displayText = if (ElectroTheme.style.uppercaseTitles) {
        text.uppercase(Locale.getDefault())
    } else {
        text
    }
    Text(
        text = displayText,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
        modifier = modifier
    )
}

/**
 * Contenedor de ícono de sección:
 * - Claro Profesional: ícono del color de sección sobre fondo al 8 % de opacidad.
 * - Industrial Voltaje: cuadro relleno del color de sección con ícono oscuro (#141414).
 */
@Composable
fun ElectroSectionIconBox(
    icon: ImageVector,
    sectionColor: Color,
    modifier: Modifier = Modifier,
    boxSize: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    contentDescription: String? = null
) {
    val eStyle = ElectroTheme.style
    val eColors = ElectroTheme.colors
    val containerColor = if (eStyle.filledSectionIcons) sectionColor else sectionColor.copy(alpha = 0.08f)
    val iconTint = if (eStyle.filledSectionIcons) eColors.onPrimary else sectionColor

    Box(
        modifier = modifier
            .size(boxSize)
            .clip(RoundedCornerShape(eStyle.iconBoxRadius))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Tarjeta base ElectroCAD:
 * - Claro Profesional: radio 22 dp, borde 1 dp y sombra suave (#0F172A al 6 %).
 * - Industrial Voltaje: radio 10 dp, borde 1 dp sin sombra y opcionalmente borde superior de 3 dp del color de sección.
 */
@Composable
fun ElectroCard(
    modifier: Modifier = Modifier,
    topAccentColor: Color? = null,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    content: @Composable ColumnScope.() -> Unit
) {
    val eStyle = ElectroTheme.style
    val eColors = ElectroTheme.colors
    val shape = RoundedCornerShape(eStyle.cardRadius)

    val shadowMod = if (eStyle.cardElevation > 0.dp) {
        Modifier.shadow(
            elevation = 8.dp,
            shape = shape,
            ambientColor = eColors.cardShadow,
            spotColor = eColors.cardShadow
        )
    } else {
        Modifier
    }

    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .then(shadowMod)
            .clip(shape)
            .then(clickMod)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (eStyle.cardTopBorderWidth > 0.dp && topAccentColor != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(eStyle.cardTopBorderWidth)
                        .background(topAccentColor)
                )
            }
            content()
        }
    }
}

/**
 * Fondo de franjas diagonales de advertencia a −45° (14 dp cada una) usado en Industrial Voltaje.
 */
@Composable
fun HazardStripesCanvas(
    colorA: Color,
    colorB: Color,
    modifier: Modifier = Modifier,
    stripeWidth: Dp = 14.dp
) {
    Canvas(modifier = modifier) {
        drawRect(color = colorA)
        val stepPx = stripeWidth.toPx().coerceAtLeast(4f)
        val period = stepPx * 2f
        val diag = size.width + size.height
        val path = Path()
        var x = -size.height
        while (x < diag) {
            path.reset()
            path.moveTo(x, 0f)
            path.lineTo(x + stepPx, 0f)
            path.lineTo(x + stepPx - size.height, size.height)
            path.lineTo(x - size.height, size.height)
            path.close()
            drawPath(path = path, color = colorB)
            x += period
        }
    }
}

/**
 * Franja de advertencia amarilla y negra de 14 dp al pie de la pantalla de Bienvenida en modo oscuro.
 */
@Composable
fun IndustrialHazardFooterBar(
    modifier: Modifier = Modifier,
    height: Dp = 14.dp
) {
    val eColors = ElectroTheme.colors
    HazardStripesCanvas(
        colorA = eColors.hazardStripePrimary,
        colorB = eColors.hazardFooterDark,
        stripeWidth = 14.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    )
}
