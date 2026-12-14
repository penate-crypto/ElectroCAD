package com.example.ui.theme

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.data.ThemeMode

private const val THEME_ANIM_DURATION_MS = 300

@Immutable
data class BlueprintExtendedColors(
    val isDark: Boolean,
    val surfaceElevated: Color,
    val border: Color,
    val lighting: Color,
    val outlet: Color,
    val switches: Color,
    val panel: Color,
    val conduit: Color,
    val gridMinor: Color,
    val gridMajor: Color
)

val LocalBlueprintColors = staticCompositionLocalOf {
    BlueprintExtendedColors(
        isDark = false,
        surfaceElevated = LightSurfaceVariant,
        border = LightOutline,
        lighting = LightPlanLamps,
        outlet = LightPlanOutlets,
        switches = LightPlanSwitches,
        panel = LightPlanPanel,
        conduit = LightPlanConduit,
        gridMinor = LightPrimary.copy(alpha = 0.05f),
        gridMajor = LightPrimary.copy(alpha = 0.11f)
    )
}

val ClaroProfesionalColorScheme: ColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSectionCalculator,
    onSecondary = LightOnPrimary,
    secondaryContainer = LightSectionCalculator.copy(alpha = 0.10f),
    onSecondaryContainer = LightSectionCalculator,
    tertiary = LightSectionBudgets,
    onTertiary = LightOnPrimary,
    tertiaryContainer = LightSectionBudgets.copy(alpha = 0.10f),
    onTertiaryContainer = LightSectionBudgets,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = LightOutline,
    outline = LightOutline,
    outlineVariant = LightOutline,
    error = LightError,
    onError = LightOnPrimary,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer
)

val IndustrialVoltajeColorScheme: ColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSectionCalculator,
    onSecondary = DarkOnPrimary,
    secondaryContainer = DarkSectionCalculator.copy(alpha = 0.14f),
    onSecondaryContainer = DarkSectionCalculator,
    tertiary = DarkSectionBudgets,
    onTertiary = DarkOnPrimary,
    tertiaryContainer = DarkSectionBudgets.copy(alpha = 0.14f),
    onTertiaryContainer = DarkSectionBudgets,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkPlanCanvas,
    surfaceContainerLow = DarkBackground,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurface,
    surfaceContainerHighest = DarkOutline,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = DarkError,
    onError = DarkOnPrimary,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

@Composable
private fun animateThemeColor(target: Color): Color {
    val color by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = THEME_ANIM_DURATION_MS),
        label = "theme_color"
    )
    return color
}

@Composable
fun ElectroCADTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    },
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    // dynamicColor siempre desactivado para garantizar los 2 temas oficiales
    @Suppress("UNUSED_VARIABLE")
    val ignoredDynamicColor = dynamicColor

    val targetScheme = if (darkTheme) IndustrialVoltajeColorScheme else ClaroProfesionalColorScheme
    val targetElectro = if (darkTheme) DarkElectroColors else LightElectroColors
    val electroStyle = if (darkTheme) DarkElectroStyle else LightElectroStyle
    val shapes = if (darkTheme) DarkElectroShapes else LightElectroShapes

    val animatedScheme = targetScheme.copy(
        primary = animateThemeColor(targetScheme.primary),
        onPrimary = animateThemeColor(targetScheme.onPrimary),
        primaryContainer = animateThemeColor(targetScheme.primaryContainer),
        onPrimaryContainer = animateThemeColor(targetScheme.onPrimaryContainer),
        secondary = animateThemeColor(targetScheme.secondary),
        onSecondary = animateThemeColor(targetScheme.onSecondary),
        tertiary = animateThemeColor(targetScheme.tertiary),
        onTertiary = animateThemeColor(targetScheme.onTertiary),
        background = animateThemeColor(targetScheme.background),
        onBackground = animateThemeColor(targetScheme.onBackground),
        surface = animateThemeColor(targetScheme.surface),
        onSurface = animateThemeColor(targetScheme.onSurface),
        surfaceVariant = animateThemeColor(targetScheme.surfaceVariant),
        onSurfaceVariant = animateThemeColor(targetScheme.onSurfaceVariant),
        outline = animateThemeColor(targetScheme.outline),
        outlineVariant = animateThemeColor(targetScheme.outlineVariant),
        error = animateThemeColor(targetScheme.error),
        onError = animateThemeColor(targetScheme.onError)
    )

    val animatedElectro = targetElectro.copy(
        background = animatedScheme.background,
        surface = animatedScheme.surface,
        surfaceVariant = animatedScheme.surfaceVariant,
        outline = animatedScheme.outline,
        onSurface = animatedScheme.onSurface,
        onSurfaceVariant = animatedScheme.onSurfaceVariant,
        primary = animatedScheme.primary,
        onPrimary = animatedScheme.onPrimary,
        primaryContainer = animatedScheme.primaryContainer,
        error = animatedScheme.error,
        success = animateThemeColor(targetElectro.success),
        warning = animateThemeColor(targetElectro.warning),
        sections = ElectroSectionColors(
            plans = animateThemeColor(targetElectro.sections.plans),
            calculator = animateThemeColor(targetElectro.sections.calculator),
            loads = animateThemeColor(targetElectro.sections.loads),
            budgets = animateThemeColor(targetElectro.sections.budgets),
            projects = animateThemeColor(targetElectro.sections.projects)
        ),
        plan = targetElectro.plan.copy(
            canvasBackground = animateThemeColor(targetElectro.plan.canvasBackground),
            walls = animateThemeColor(targetElectro.plan.walls),
            lamps = animateThemeColor(targetElectro.plan.lamps),
            switches = animateThemeColor(targetElectro.plan.switches),
            outlets = animateThemeColor(targetElectro.plan.outlets),
            panel = animateThemeColor(targetElectro.plan.panel),
            conduit = animateThemeColor(targetElectro.plan.conduit),
            roomLabels = animateThemeColor(targetElectro.plan.roomLabels),
            selection = animatedScheme.primary,
            selectionHalo = animatedScheme.primary.copy(alpha = 0.25f)
        )
    )

    val extendedCompat = BlueprintExtendedColors(
        isDark = darkTheme,
        surfaceElevated = animatedElectro.surfaceVariant,
        border = animatedElectro.outline,
        lighting = animatedElectro.plan.lamps,
        outlet = animatedElectro.plan.outlets,
        switches = animatedElectro.plan.switches,
        panel = animatedElectro.plan.panel,
        conduit = animatedElectro.plan.conduit,
        gridMinor = animatedElectro.plan.gridLine,
        gridMajor = animatedElectro.plan.gridMajor
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity
            if (activity is ComponentActivity) {
                val barColor = Color.Transparent.toArgb()
                if (darkTheme) {
                    activity.enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(barColor),
                        navigationBarStyle = SystemBarStyle.dark(barColor)
                    )
                } else {
                    activity.enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(barColor, barColor),
                        navigationBarStyle = SystemBarStyle.light(barColor, barColor)
                    )
                }
            }
            if (activity != null) {
                WindowCompat.getInsetsController(activity.window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalElectroColors provides animatedElectro,
        LocalElectroStyle provides electroStyle,
        LocalBlueprintColors provides extendedCompat
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = ElectroTypography,
            shapes = shapes,
            content = content
        )
    }
}

@Composable
fun MyApplicationTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    },
    content: @Composable () -> Unit
) {
    ElectroCADTheme(
        themeMode = themeMode,
        darkTheme = darkTheme,
        dynamicColor = false,
        content = content
    )
}
