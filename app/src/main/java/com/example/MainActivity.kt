package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainViewModel
import com.example.ui.screens.CompatibilityScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.LauncherScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TouchControlsOverlayScreen
import com.example.ui.theme.ConcreteSurface
import com.example.ui.theme.MediumEvolvedTheme
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.SpectralTeal

private enum class AppDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    LAUNCHER("launcher", R.string.nav_launcher, Icons.Filled.Home, Icons.Outlined.Home, "nav_launcher"),
    SCANNER("scanner", R.string.nav_scanner, Icons.Filled.FolderOpen, Icons.Outlined.FolderOpen, "nav_scanner"),
    COMPATIBILITY("compatibility", R.string.nav_compatibility, Icons.Filled.Memory, Icons.Outlined.Memory, "nav_compatibility"),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
    DIAGNOSTICS("diagnostics", R.string.nav_diagnostics, Icons.Filled.BugReport, Icons.Outlined.BugReport, "nav_diagnostics")
}

private const val ROUTE_CONTROLS_TESTBED = "controls_testbed"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MediumEvolvedTheme {
                MediumEvolvedRoot()
            }
        }
    }
}

@Composable
fun MediumEvolvedRoot(viewModel: MainViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.transientBanner) {
        val msg = uiState.transientBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val isFullScreenControls = currentRoute == ROUTE_CONTROLS_TESTBED

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = if (isFullScreenControls) WindowInsets(0) else WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail && !isFullScreenControls) {
                    NavigationBar(containerColor = ConcreteSurface) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianBg,
                                    selectedTextColor = SpectralTeal,
                                    indicatorColor = SpectralTeal,
                                    unselectedIconColor = MutedSlateText,
                                    unselectedTextColor = MutedSlateText
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && !isFullScreenControls) {
                    NavigationRail(
                        containerColor = ConcreteSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ObsidianBg,
                                    selectedTextColor = SpectralTeal,
                                    indicatorColor = SpectralTeal,
                                    unselectedIconColor = MutedSlateText,
                                    unselectedTextColor = MutedSlateText
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = if (isFullScreenControls) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    }

                    NavHost(
                        navController = navController,
                        startDestination = AppDestination.LAUNCHER.route,
                        modifier = contentModifier
                    ) {
                        composable(AppDestination.LAUNCHER.route) {
                            LauncherScreen(
                                uiState = uiState,
                                onNavigateToScanner = { navController.navigate(AppDestination.SCANNER.route) },
                                onNavigateToCompatibility = { navController.navigate(AppDestination.COMPATIBILITY.route) },
                                onOpenControlsOverlay = { navController.navigate(ROUTE_CONTROLS_TESTBED) },
                                onLogPlayAttempt = {
                                    viewModel.logEvent("Launcher", "Play runtime gate opened (Phase 1 inspector active)")
                                }
                            )
                        }
                        composable(AppDestination.SCANNER.route) {
                            ScannerScreen(
                                uiState = uiState,
                                onDirectoryPicked = viewModel::onDirectoryPicked,
                                onSingleFilePicked = viewModel::onSingleFilePicked,
                                onRescan = viewModel::rescanLinkedDirectory
                            )
                        }
                        composable(AppDestination.COMPATIBILITY.route) {
                            CompatibilityScreen(
                                uiState = uiState,
                                onRefreshHardware = viewModel::refreshHardwareProfile
                            )
                        }
                        composable(AppDestination.SETTINGS.route) {
                            SettingsScreen(
                                uiState = uiState,
                                viewModel = viewModel
                            )
                        }
                        composable(AppDestination.DIAGNOSTICS.route) {
                            DiagnosticsScreen(
                                uiState = uiState,
                                viewModel = viewModel
                            )
                        }
                        composable(ROUTE_CONTROLS_TESTBED) {
                            TouchControlsOverlayScreen(
                                settings = uiState.settings,
                                onActionLogged = { action -> viewModel.logEvent("Controls", action) },
                                onExit = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
