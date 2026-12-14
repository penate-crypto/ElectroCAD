package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.AppSettings
import com.example.data.AppSettingsRepository
import com.example.domain.CalculatorTool
import com.example.ui.budget.BudgetAndMaterialsScreen
import com.example.ui.budget.BudgetAndMaterialsViewModel
import com.example.ui.budget.BudgetsListScreen
import com.example.ui.budget.BudgetsListViewModel
import com.example.ui.cad.CadEditorScreen
import com.example.ui.cad.CadEditorViewModel
import com.example.ui.cad.SymbolLibraryScreen
import com.example.ui.calculator.CalculatorHubScreen
import com.example.ui.calculator.CalculatorToolScreen
import com.example.ui.calculator.CalculatorViewModel
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.home.OnboardingScreen
import com.example.ui.home.RecentDocType
import com.example.ui.home.SplashScreen
import com.example.ui.load.LoadScheduleScreen
import com.example.ui.load.LoadScheduleViewModel
import com.example.ui.load.LoadSchedulesListScreen
import com.example.ui.load.LoadSchedulesListViewModel
import com.example.ui.plans.PlansListScreen
import com.example.ui.plans.PlansViewModel
import com.example.ui.projects.ElectricalProjectWizardScreen
import com.example.ui.projects.ElectricalProjectsListScreen
import com.example.ui.projects.ElectricalProjectsViewModel
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.ElectroCADTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val settingsRepo = AppSettingsRepository.getInstance(applicationContext)
        // Lee la preferencia de tema antes de pintar la primera pantalla para evitar parpadeos
        val initialSettings = runBlocking { settingsRepo.settingsFlow.first() }

        setContent {
            val appSettings by settingsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = initialSettings)

            ElectroCADTheme(themeMode = appSettings.themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()

                    NavHost(
                        navController = navController,
                        startDestination = "splash"
                    ) {
                        // 1. Bienvenida
                        composable("splash") {
                            SplashScreen(
                                onboardingCompleted = appSettings.creatorProfile.onboardingCompleted,
                                onNavigateToOnboarding = {
                                    navController.navigate("onboarding") {
                                        popUpTo("splash") { inclusive = true }
                                    }
                                },
                                onNavigateToHome = {
                                    navController.navigate("home") {
                                        popUpTo("splash") { inclusive = true }
                                    }
                                }
                            )
                        }

                        // 2. Primera vez (Perfil del creador)
                        composable("onboarding") {
                            OnboardingScreen(
                                onFinished = {
                                    navController.navigate("home") {
                                        popUpTo("onboarding") { inclusive = true }
                                    }
                                }
                            )
                        }

                        // 3. Inicio (Dashboard de 5 secciones + Recientes)
                        composable("home") {
                            val homeVm: HomeViewModel = viewModel()
                            HomeScreen(
                                viewModel = homeVm,
                                onOpenPlans = { navController.navigate("plans") },
                                onOpenCalculator = { navController.navigate("calculator") },
                                onOpenLoadSchedules = { navController.navigate("loads") },
                                onOpenBudgets = { navController.navigate("budgets") },
                                onOpenProjects = { navController.navigate("projects") },
                                onOpenSymbols = { navController.navigate("symbols") },
                                onOpenSettings = { navController.navigate("settings") },
                                onOpenRecent = { doc ->
                                    when (doc.type) {
                                        RecentDocType.PLAN -> navController.navigate("plans/editor/${doc.id}")
                                        RecentDocType.LOAD_SCHEDULE -> navController.navigate("loads/${doc.id}")
                                        RecentDocType.BUDGET -> navController.navigate("budgets/${doc.id}")
                                        RecentDocType.PROJECT -> navController.navigate("projects/${doc.id}")
                                    }
                                }
                            )
                        }

                        // 4. Planos eléctricos (lista independiente)
                        composable("plans") {
                            val plansVm: PlansViewModel = viewModel()
                            PlansListScreen(
                                viewModel = plansVm,
                                onBack = { navController.navigateUp() },
                                onOpenPlan = { planId -> navController.navigate("plans/editor/$planId") },
                                onOpenSymbolLibrary = { navController.navigate("symbols") }
                            )
                        }

                        // 5. Editor CAD de plano
                        composable(
                            route = "plans/editor/{id}",
                            arguments = listOf(navArgument("id") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val planId = backStackEntry.arguments?.getLong("id") ?: 0L
                            val editorVm: CadEditorViewModel = viewModel()
                            LaunchedEffect(planId) { editorVm.loadProject(planId) }
                            CadEditorScreen(
                                viewModel = editorVm,
                                onBack = { navController.navigateUp() }
                            )
                        }

                        // 6. Calculadora eléctrica (hub de 15 fórmulas)
                        composable("calculator") {
                            val calcVm: CalculatorViewModel = viewModel()
                            CalculatorHubScreen(
                                viewModel = calcVm,
                                onSelectTool = { tool -> navController.navigate("calculator/${tool.id}") },
                                onBack = { navController.navigateUp() }
                            )
                        }

                        // 7. Herramienta de calculadora
                        composable(
                            route = "calculator/{tool}",
                            arguments = listOf(navArgument("tool") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val toolId = backStackEntry.arguments?.getString("tool").orEmpty()
                            val tool = CalculatorTool.fromId(toolId)
                            val calcVm: CalculatorViewModel = viewModel()
                            CalculatorToolScreen(
                                tool = tool,
                                viewModel = calcVm,
                                onBack = { navController.navigateUp() }
                            )
                        }

                        // 8. Crear cuadro de carga (lista independiente)
                        composable("loads") {
                            val loadsListVm: LoadSchedulesListViewModel = viewModel()
                            LoadSchedulesListScreen(
                                viewModel = loadsListVm,
                                onBack = { navController.navigateUp() },
                                onOpenSchedule = { scheduleId -> navController.navigate("loads/$scheduleId") }
                            )
                        }

                        // 9. Editor de cuadro de carga
                        composable(
                            route = "loads/{id}",
                            arguments = listOf(navArgument("id") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val scheduleId = backStackEntry.arguments?.getLong("id") ?: 0L
                            val loadVm: LoadScheduleViewModel = viewModel()
                            LaunchedEffect(scheduleId) { loadVm.loadSchedule(scheduleId) }
                            LoadScheduleScreen(
                                viewModel = loadVm,
                                onBack = { navController.navigateUp() }
                            )
                        }

                        // 10. Crear presupuestos (lista independiente)
                        composable("budgets") {
                            val budgetsListVm: BudgetsListViewModel = viewModel()
                            BudgetsListScreen(
                                viewModel = budgetsListVm,
                                onBack = { navController.navigateUp() },
                                onOpenBudget = { budgetId -> navController.navigate("budgets/$budgetId") }
                            )
                        }

                        // 11. Editor de presupuesto
                        composable(
                            route = "budgets/{id}",
                            arguments = listOf(navArgument("id") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val budgetId = backStackEntry.arguments?.getLong("id") ?: 0L
                            val budgetVm: BudgetAndMaterialsViewModel = viewModel()
                            LaunchedEffect(budgetId) { budgetVm.loadBudget(budgetId) }
                            BudgetAndMaterialsScreen(
                                viewModel = budgetVm,
                                onBack = { navController.navigateUp() }
                            )
                        }

                        // 12. Proyectos eléctricos (lista)
                        composable("projects") {
                            val projectsVm: ElectricalProjectsViewModel = viewModel()
                            ElectricalProjectsListScreen(
                                viewModel = projectsVm,
                                onBack = { navController.navigateUp() },
                                onOpenProject = { projectId -> navController.navigate("projects/$projectId") }
                            )
                        }

                        // 13. Asistente de Proyecto en 3 pasos
                        composable(
                            route = "projects/{id}",
                            arguments = listOf(navArgument("id") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val projectId = backStackEntry.arguments?.getLong("id") ?: 0L
                            val projectsVm: ElectricalProjectsViewModel = viewModel()
                            LaunchedEffect(projectId) { projectsVm.loadProject(projectId) }
                            ElectricalProjectWizardScreen(
                                viewModel = projectsVm,
                                onBack = { navController.navigateUp() },
                                onOpenPlanEditor = { planId -> navController.navigate("plans/editor/$planId") },
                                onOpenLoadSchedule = { scheduleId -> navController.navigate("loads/$scheduleId") },
                                onOpenBudget = { budgetId -> navController.navigate("budgets/$budgetId") }
                            )
                        }

                        // 14. Ajustes globales
                        composable("settings") {
                            SettingsScreen(
                                onBack = { navController.navigateUp() }
                            )
                        }

                        // 15. Librería de símbolos eléctricos
                        composable("symbols") {
                            SymbolLibraryScreen(
                                onBack = { navController.navigateUp() }
                            )
                        }
                    }
                }
            }
        }
    }
}
