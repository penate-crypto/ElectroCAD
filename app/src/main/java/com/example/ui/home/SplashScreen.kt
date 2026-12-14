package com.example.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode
import com.example.ui.theme.ElectroCADTheme
import com.example.ui.theme.ElectroCard
import com.example.ui.theme.ElectroTheme
import com.example.ui.theme.ElectroTitle
import com.example.ui.theme.IndustrialHazardFooterBar
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun SplashScreen(
    onboardingCompleted: Boolean,
    onNavigateToOnboarding: () -> Unit,
    onNavigateToHome: () -> Unit
) {
    val scale = remember { Animatable(0.90f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(360, easing = FastOutSlowInEasing))
    }

    SplashScreenContent(
        logoScale = scale.value,
        contentAlpha = alpha.value,
        onStartClick = {
            if (onboardingCompleted) onNavigateToHome() else onNavigateToOnboarding()
        }
    )
}

private data class WelcomeFeature(
    val title: String,
    val subtitle: String,
    val dotColor: Color
)

@Composable
fun SplashScreenContent(
    logoScale: Float = 1f,
    contentAlpha: Float = 1f,
    versionLabel: String = "v2.0 · Norma NEC / IEC",
    onStartClick: () -> Unit = {}
) {
    val eColors = ElectroTheme.colors
    val eStyle = ElectroTheme.style

    val features = listOf(
        WelcomeFeature(
            title = "Planos eléctricos unifilares",
            subtitle = "Lienzo CAD táctil con simbología normalizada",
            dotColor = eColors.sections.plans
        ),
        WelcomeFeature(
            title = "15 fórmulas de ingeniería",
            subtitle = "Ley de Ohm, potencia AC/DC, caída de tensión y más",
            dotColor = eColors.sections.calculator
        ),
        WelcomeFeature(
            title = "Cuadros de carga y presupuestos",
            subtitle = "Balance de fases, costos y entrega en PDF profesional",
            dotColor = eColors.sections.loads
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("splash_screen_root")
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.CenterHorizontally)
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Logo 108 dp con estética específica del tema
            Box(
                modifier = Modifier
                    .scale(logoScale)
                    .padding(bottom = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                val logoShape = RoundedCornerShape(eStyle.logoRadius)
                if (eStyle.showLogoOffsetShadow) {
                    // Industrial Voltaje: sombra sólida desplazada 8 dp x 8 dp en #3A3A3A
                    Box(
                        modifier = Modifier
                            .offset(x = 8.dp, y = 8.dp)
                            .size(108.dp)
                            .clip(logoShape)
                            .background(eColors.welcomeLogoShadow)
                    )
                    Box(
                        modifier = Modifier
                            .size(108.dp)
                            .clip(logoShape)
                            .background(eColors.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Logo ElectroCAD",
                            tint = eColors.onPrimary,
                            modifier = Modifier.size(60.dp)
                        )
                    }
                } else {
                    // Claro Profesional: degradado #3B82F6 -> #1D4ED8 + sombra azul suave
                    Box(
                        modifier = Modifier
                            .size(108.dp)
                            .shadow(
                                elevation = 20.dp,
                                shape = logoShape,
                                ambientColor = eColors.welcomeLogoShadow,
                                spotColor = eColors.welcomeLogoShadow
                            )
                            .clip(logoShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(eColors.welcomeLogoStart, eColors.welcomeLogoEnd),
                                    start = Offset(0f, 0f),
                                    end = Offset(240f, 240f)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Logo ElectroCAD",
                            tint = eColors.onPrimary,
                            modifier = Modifier.size(60.dp)
                        )
                    }
                }
            }

            // Nombre de la app
            ElectroTitle(
                text = eStyle.appDisplayName,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Planos eléctricos unifilares, cálculos, cuadros de carga y presupuestos en un solo lugar.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(28.dp))

            // 3 filas de características
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                features.forEach { feature ->
                    Surface(
                        shape = RoundedCornerShape(eStyle.fieldRadius),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(if (eStyle.isIndustrial) RoundedCornerShape(2.dp) else CircleShape)
                                    .background(feature.dotColor)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                ElectroTitle(
                                    text = feature.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = feature.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Botón principal y versión
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onStartClick,
                shape = RoundedCornerShape(eStyle.buttonRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("welcome_start_button")
            ) {
                Text(
                    text = if (eStyle.uppercaseTitles) "COMENZAR" else "Comenzar",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = versionLabel,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Solo en tema oscuro: franja de advertencia diagonal amarilla y negra de 14 dp
        if (eStyle.showHazardFooter) {
            IndustrialHazardFooterBar(height = 14.dp)
        }
    }
}

@Preview(name = "Bienvenida - Claro Profesional", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun PreviewWelcomeLight() {
    ElectroCADTheme(themeMode = ThemeMode.LIGHT) {
        SplashScreenContent()
    }
}

@Preview(name = "Bienvenida - Industrial Voltaje", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun PreviewWelcomeDark() {
    ElectroCADTheme(themeMode = ThemeMode.DARK) {
        SplashScreenContent()
    }
}
