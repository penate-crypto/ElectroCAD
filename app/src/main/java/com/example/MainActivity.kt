package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.cad.CadEditorScreen
import com.example.ui.cad.CadEditorViewModel
import com.example.ui.cad.SymbolLibraryScreen
import com.example.ui.projects.ProjectsListScreen
import com.example.ui.projects.ProjectsViewModel
import com.example.ui.load.LoadScheduleScreen
import com.example.ui.load.LoadScheduleViewModel
import com.example.ui.budget.BudgetAndMaterialsScreen
import com.example.ui.budget.BudgetAndMaterialsViewModel
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val projectsViewModel: ProjectsViewModel by viewModels()
    private val editorViewModel: CadEditorViewModel by viewModels()
    private val loadScheduleViewModel: LoadScheduleViewModel by viewModels()
    private val budgetViewModel: BudgetAndMaterialsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // Set up modern Compose Navigation
                    val navController = rememberNavController()
                    NavHost(
                        navController = navController,
                        startDestination = "projects"
                    ) {
                        composable("projects") {
                            ProjectsListScreen(
                                viewModel = projectsViewModel,
                                onProjectClick = { projectId ->
                                    editorViewModel.loadProject(projectId)
                                    navController.navigate("editor/$projectId")
                                },
                                onLoadScheduleClick = { projectId ->
                                    loadScheduleViewModel.loadProject(projectId)
                                    navController.navigate("load_schedule/$projectId")
                                },
                                onBudgetClick = { projectId ->
                                    budgetViewModel.loadProject(projectId)
                                    navController.navigate("budget/$projectId")
                                },
                                onOpenSymbolLibrary = {
                                    navController.navigate("symbols")
                                }
                            )
                        }

                        composable(
                            route = "editor/{projectId}",
                            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val projectId = backStackEntry.arguments?.getLong("projectId") ?: 0L
                            // Reload project to make sure everything is fully loaded
                            LaunchedEffect(projectId) {
                                editorViewModel.loadProject(projectId)
                            }
                            CadEditorScreen(
                                viewModel = editorViewModel,
                                onBack = {
                                    navController.navigateUp()
                                }
                            )
                        }

                        composable(
                            route = "load_schedule/{projectId}",
                            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val projectId = backStackEntry.arguments?.getLong("projectId") ?: 0L
                            LaunchedEffect(projectId) {
                                loadScheduleViewModel.loadProject(projectId)
                            }
                            LoadScheduleScreen(
                                viewModel = loadScheduleViewModel,
                                onBack = {
                                    navController.navigateUp()
                                }
                            )
                        }

                        composable(
                            route = "budget/{projectId}",
                            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val projectId = backStackEntry.arguments?.getLong("projectId") ?: 0L
                            LaunchedEffect(projectId) {
                                budgetViewModel.loadProject(projectId)
                            }
                            BudgetAndMaterialsScreen(
                                viewModel = budgetViewModel,
                                onBack = {
                                    navController.navigateUp()
                                }
                            )
                        }

                        composable("symbols") {
                            SymbolLibraryScreen(
                                onBack = {
                                    navController.navigateUp()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
