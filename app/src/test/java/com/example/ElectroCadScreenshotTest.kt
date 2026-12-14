package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.data.AppSettings
import com.example.data.Project
import com.example.data.SwitchNotationMode
import com.example.data.ThemeMode
import com.example.domain.CalculatorTool
import com.example.ui.cad.CadEditorContent
import com.example.ui.cad.samplePreviewPlanElements
import com.example.ui.calculator.CalculatorToolContent
import com.example.ui.home.HomeScreenContent
import com.example.ui.home.HomeUiState
import com.example.ui.home.RecentDocType
import com.example.ui.home.RecentDocumentItem
import com.example.ui.home.SplashScreenContent
import com.example.ui.theme.ElectroCADTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class ElectroCadScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleHomeState(): HomeUiState = HomeUiState(
        userName = "Ing. M. Torres",
        plansCount = 3,
        calculationsCount = 12,
        loadSchedulesCount = 2,
        budgetsCount = 4,
        projectsCount = 2,
        recentDocs = listOf(
            RecentDocumentItem(1L, "Residencia Los Robles", "Familia Gómez · 1:50", RecentDocType.PROJECT, 1734130000000L),
            RecentDocumentItem(2L, "Plano Planta Baja", "Escala 1:50", RecentDocType.PLAN, 1734120000000L),
            RecentDocumentItem(3L, "Cuadro Principal TP-1", "120/240V · 12 esp.", RecentDocType.LOAD_SCHEDULE, 1734110000000L),
            RecentDocumentItem(4L, "Cotización Local Comercial", "USD · Vigencia 30 días", RecentDocType.BUDGET, 1734100000000L)
        )
    )

    private fun sampleEditorProject(): Project = Project(
        id = 1L,
        name = "Residencia Los Robles",
        client = "Familia Gómez",
        address = "Calle Principal 123",
        city = "San Salvador",
        department = "San Salvador",
        country = "El Salvador",
        date = "2026-12-14",
        scale = "1:50",
        designer = "Ing. M. Torres"
    )

    // 1. Bienvenida — Claro Profesional & Industrial Voltaje
    @Test
    fun welcome_light() {
        composeTestRule.setContent {
            ElectroCADTheme(themeMode = ThemeMode.LIGHT) {
                SplashScreenContent(logoScale = 1f, contentAlpha = 1f, onStartClick = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/welcome_light.png"
        )
    }

    @Test
    fun welcome_dark() {
        composeTestRule.setContent {
            ElectroCADTheme(themeMode = ThemeMode.DARK) {
                SplashScreenContent(logoScale = 1f, contentAlpha = 1f, onStartClick = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/welcome_dark.png"
        )
    }

    // 2. Inicio — Claro Profesional & Industrial Voltaje
    @Test
    fun home_light() {
        composeTestRule.setContent {
            ElectroCADTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreenContent(
                    state = sampleHomeState(),
                    greeting = "Buenos días",
                    onOpenPlans = {},
                    onOpenCalculator = {},
                    onOpenLoadSchedules = {},
                    onOpenBudgets = {},
                    onOpenProjects = {},
                    onOpenSymbols = {},
                    onOpenSettings = {},
                    onOpenRecent = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/home_light.png"
        )
    }

    @Test
    fun home_dark() {
        composeTestRule.setContent {
            ElectroCADTheme(themeMode = ThemeMode.DARK) {
                HomeScreenContent(
                    state = sampleHomeState(),
                    greeting = "Buenos días",
                    onOpenPlans = {},
                    onOpenCalculator = {},
                    onOpenLoadSchedules = {},
                    onOpenBudgets = {},
                    onOpenProjects = {},
                    onOpenSymbols = {},
                    onOpenSettings = {},
                    onOpenRecent = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/home_dark.png"
        )
    }

    // 3. Editor de Plano — Claro Profesional & Industrial Voltaje
    @Test
    fun editor_light() {
        composeTestRule.setContent {
            ElectroCADTheme(themeMode = ThemeMode.LIGHT) {
                CadEditorContent(
                    project = sampleEditorProject(),
                    elements = samplePreviewPlanElements(),
                    layerSettings = emptyMap(),
                    selectedElement = null,
                    activeTool = "SYMBOL",
                    selectedSymbolType = "LAMP",
                    selectedConduitMount = "CEILING",
                    selectedConduitHomeRun = false,
                    zoom = 1.45f,
                    panOffset = Offset(110f, 180f),
                    showGrid = true,
                    snapToGrid = true,
                    isMovingMode = false,
                    canUndo = true,
                    canRedo = false,
                    settings = AppSettings(
                        themeMode = ThemeMode.LIGHT,
                        switchNotationMode = SwitchNotationMode.COUNT_BASED
                    )
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/editor_light.png"
        )
    }

    @Test
    fun editor_dark() {
        composeTestRule.setContent {
            ElectroCADTheme(themeMode = ThemeMode.DARK) {
                CadEditorContent(
                    project = sampleEditorProject(),
                    elements = samplePreviewPlanElements(),
                    layerSettings = emptyMap(),
                    selectedElement = null,
                    activeTool = "SYMBOL",
                    selectedSymbolType = "LAMP",
                    selectedConduitMount = "CEILING",
                    selectedConduitHomeRun = false,
                    zoom = 1.45f,
                    panOffset = Offset(110f, 180f),
                    showGrid = true,
                    snapToGrid = true,
                    isMovingMode = false,
                    canUndo = true,
                    canRedo = false,
                    settings = AppSettings(
                        themeMode = ThemeMode.DARK,
                        switchNotationMode = SwitchNotationMode.COUNT_BASED
                    )
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/editor_dark.png"
        )
    }

    // 4. Calculadora Eléctrica — Claro Profesional & Industrial Voltaje
    @Test
    fun calculator_light() {
        composeTestRule.setContent {
            ElectroCADTheme(themeMode = ThemeMode.LIGHT) {
                CalculatorToolContent(
                    tool = CalculatorTool.OHM,
                    onBack = {},
                    initialV = "120",
                    initialI = "10",
                    initialR = ""
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/calculator_light.png"
        )
    }

    @Test
    fun calculator_dark() {
        composeTestRule.setContent {
            ElectroCADTheme(themeMode = ThemeMode.DARK) {
                CalculatorToolContent(
                    tool = CalculatorTool.OHM,
                    onBack = {},
                    initialV = "120",
                    initialI = "10",
                    initialR = ""
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/calculator_dark.png"
        )
    }
}
