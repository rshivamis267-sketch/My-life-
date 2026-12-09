package com.mylife.ai.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mylife.ai.data.local.AppContainer
import com.mylife.ai.ui.screens.home.HomeScreen
import com.mylife.ai.ui.screens.home.HomeViewModel
import com.mylife.ai.ui.screens.mentor.AiMentorScreen
import com.mylife.ai.ui.screens.mentor.AiMentorViewModel
import com.mylife.ai.ui.screens.progress.ProgressScreen
import com.mylife.ai.ui.screens.progress.ProgressViewModel
import com.mylife.ai.ui.screens.revision.RevisionScreen
import com.mylife.ai.ui.screens.revision.RevisionViewModel
import com.mylife.ai.ui.screens.settings.SettingsScreen
import com.mylife.ai.ui.screens.settings.SettingsViewModel
import com.mylife.ai.ui.screens.study.StudyScreen
import com.mylife.ai.ui.screens.study.StudyViewModel
import com.mylife.ai.ui.screens.timetable.TimetableScreen
import com.mylife.ai.ui.screens.timetable.TimetableViewModel
import com.mylife.ai.ui.theme.AmoledBlack
import com.mylife.ai.ui.theme.PurpleAccent
import com.mylife.ai.ui.theme.PurpleContainer
import com.mylife.ai.ui.theme.SurfaceBorder
import com.mylife.ai.ui.theme.SurfacePrimary
import com.mylife.ai.ui.theme.TextMuted
import kotlinx.coroutines.launch

@Composable
fun MyLifeApp(container: AppContainer) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val viewModelFactory = remember(container) { MyLifeViewModelFactory(container) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = TopLevelDestination.entries.any { it.route == currentDestination?.route }

    val showMessage: (String) -> Unit = { message ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = AmoledBlack,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = SurfaceBorder)
                    NavigationBar(
                        containerColor = SurfacePrimary,
                        tonalElevation = 0.dp
                    ) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.route == destination.route
                            } == true

                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = destination.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = destination.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PurpleAccent,
                                    selectedTextColor = PurpleAccent,
                                    indicatorColor = PurpleContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.HOME.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(TopLevelDestination.HOME.route) {
                val vm: HomeViewModel = viewModel(factory = viewModelFactory)
                HomeScreen(
                    viewModel = vm,
                    onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                    onOpenRevisions = { navController.navigate(AppRoutes.REVISIONS) },
                    onNavigateToTab = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onShowMessage = showMessage
                )
            }

            composable(TopLevelDestination.TIMETABLE.route) {
                val vm: TimetableViewModel = viewModel(factory = viewModelFactory)
                TimetableScreen(
                    viewModel = vm,
                    onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                    onShowMessage = showMessage
                )
            }

            composable(TopLevelDestination.STUDY.route) {
                val vm: StudyViewModel = viewModel(factory = viewModelFactory)
                StudyScreen(
                    viewModel = vm,
                    onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                    onShowMessage = showMessage
                )
            }

            composable(TopLevelDestination.MENTOR.route) {
                val vm: AiMentorViewModel = viewModel(factory = viewModelFactory)
                AiMentorScreen(
                    viewModel = vm,
                    onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                    onShowMessage = showMessage
                )
            }

            composable(TopLevelDestination.PROGRESS.route) {
                val vm: ProgressViewModel = viewModel(factory = viewModelFactory)
                ProgressScreen(
                    viewModel = vm,
                    onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                    onShowMessage = showMessage
                )
            }

            composable(AppRoutes.REVISIONS) {
                val vm: RevisionViewModel = viewModel(factory = viewModelFactory)
                RevisionScreen(
                    viewModel = vm,
                    onNavigateBack = { navController.popBackStack() },
                    onShowMessage = showMessage
                )
            }

            composable(AppRoutes.SETTINGS) {
                val vm: SettingsViewModel = viewModel(factory = viewModelFactory)
                SettingsScreen(
                    viewModel = vm,
                    onNavigateBack = { navController.popBackStack() },
                    onShowMessage = showMessage
                )
            }
        }
    }
}
