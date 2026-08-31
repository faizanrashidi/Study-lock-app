package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.AppSelectorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.StatsHistoryScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.StudyViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: StudyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                    LaunchedEffect(Unit) {
                        viewModel.checkPermissions()
                    }

                    StudyAppNavigation(
                        viewModel = viewModel,
                        uiState = uiState
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkPermissions()
    }
}

@Composable
fun StudyAppNavigation(
    viewModel: StudyViewModel,
    uiState: com.example.ui.model.StudyUiState
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        composable("home") {
            HomeScreen(
                uiState = uiState,
                onStartSessionRequest = { durationMinutes, studyIntervalMin, breakIntervalMin ->
                    viewModel.startStrictSession(durationMinutes, studyIntervalMin, breakIntervalMin)
                },
                onNavigateToApps = {
                    navController.navigate("apps")
                },
                onNavigateToStats = {
                    navController.navigate("stats")
                },
                onNavigateToPermissions = {
                    navController.navigate("permissions")
                },
                onToggleLanguage = {
                    viewModel.toggleLanguage()
                },
                onDismissCompletion = {
                    viewModel.dismissCompletionCelebration()
                }
            )
        }

        composable("apps") {
            AppSelectorScreen(
                installedApps = uiState.installedApps,
                selectedPackages = uiState.selectedPackages,
                isStrictSessionActive = uiState.isStrictLockActive,
                language = uiState.language,
                onToggleApp = { pkg ->
                    viewModel.toggleAppBlocked(pkg)
                },
                onSelectAll = { select ->
                    viewModel.selectAllApps(select)
                },
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("stats") {
            StatsHistoryScreen(
                todayFocusMinutes = uiState.todayFocusMinutes,
                totalFocusMinutes = uiState.totalFocusMinutes,
                completedSessionsCount = uiState.completedSessionsCount,
                streakDays = uiState.streakDays,
                recentSessions = uiState.recentSessions,
                language = uiState.language,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("permissions") {
            PermissionsScreen(
                hasAccessibility = uiState.hasAccessibilityPermission,
                hasUsageStats = uiState.hasUsagePermission,
                hasOverlay = uiState.hasOverlayPermission,
                language = uiState.language,
                onRefreshPermissions = {
                    viewModel.checkPermissions()
                },
                onBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
