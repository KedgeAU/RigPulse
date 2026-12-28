package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.model.ComputerHost
import com.example.ui.screens.AddEditHostSheet
import com.example.ui.screens.ComputersScreen
import com.example.ui.screens.ConnectionsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PcAgentSetupSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpecsScreen
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.RigPulseTheme
import com.example.ui.viewmodel.RigPulseViewModel
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_CONNECTIONS = "connections"
const val ROUTE_SPECS = "specs"
const val ROUTE_COMPUTERS = "computers"
const val ROUTE_SETTINGS = "settings"

private data class NavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopDestinations = listOf(
    NavItem(ROUTE_DASHBOARD, R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    NavItem(ROUTE_CONNECTIONS, R.string.nav_connections, Icons.Filled.Lan, Icons.Outlined.Lan, "nav_connections"),
    NavItem(ROUTE_SPECS, R.string.nav_specs, Icons.Filled.Memory, Icons.Outlined.Memory, "nav_specs"),
    NavItem(ROUTE_COMPUTERS, R.string.nav_computers, Icons.Filled.Computer, Icons.Outlined.Computer, "nav_computers"),
    NavItem(ROUTE_SETTINGS, R.string.nav_settings, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_settings"),
)

@Composable
fun RigPulseApp(viewModel: RigPulseViewModel) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val allHosts by viewModel.allHosts.collectAsStateWithLifecycle()
    val remoteHosts by viewModel.remoteHosts.collectAsStateWithLifecycle()
    val activeHost by viewModel.activeHost.collectAsStateWithLifecycle()
    val hostStatuses by viewModel.hostStatuses.collectAsStateWithLifecycle()
    val latestSnapshots by viewModel.latestSnapshots.collectAsStateWithLifecycle()
    val isProbingConnections by viewModel.isProbingConnections.collectAsStateWithLifecycle()
    val telemetryState by viewModel.telemetryState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val isPollingPaused by viewModel.isPollingPaused.collectAsStateWithLifecycle()
    val connectionTestState by viewModel.connectionTestState.collectAsStateWithLifecycle()

    var showHostSheet by remember { mutableStateOf(false) }
    var editingHost by remember { mutableStateOf<ComputerHost?>(null) }
    var showSetupSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { message ->
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    RigPulseTheme(themeMode = preferences.themeMode) {
        val telemetryColors = LocalTelemetryColors.current
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        val navigateToRoute: (String) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        Column {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = telemetryColors.cardBorder,
                            )
                            NavigationBar(
                                containerColor = telemetryColors.navSurface,
                                tonalElevation = 0.dp,
                            ) {
                                TopDestinations.forEach { item ->
                                    val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToRoute(item.route) },
                                        modifier = Modifier.testTag(item.testTag),
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.surface,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = stringResource(item.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(item.labelRes)) },
                                    )
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = telemetryColors.navSurface,
                        ) {
                            TopDestinations.forEach { item ->
                                val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToRoute(item.route) },
                                    modifier = Modifier.testTag(item.testTag),
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.surface,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(telemetryColors.cardBorder),
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_DASHBOARD,
                        ) {
                            composable(ROUTE_DASHBOARD) {
                                DashboardScreen(
                                    allHosts = allHosts,
                                    activeHost = activeHost,
                                    hostStatuses = hostStatuses,
                                    latestSnapshots = latestSnapshots,
                                    telemetryState = telemetryState,
                                    history = history,
                                    preferences = preferences,
                                    isPollingPaused = isPollingPaused,
                                    onSelectHost = viewModel::selectHost,
                                    onTogglePause = viewModel::togglePollingPaused,
                                    onRefreshNow = viewModel::refreshNow,
                                    onOpenAddComputer = {
                                        editingHost = null
                                        viewModel.resetConnectionTest()
                                        showHostSheet = true
                                    },
                                    onEditComputer = { host ->
                                        editingHost = host
                                        viewModel.resetConnectionTest()
                                        showHostSheet = true
                                    },
                                    onUpdateRouteMode = viewModel::updateHostRouteMode,
                                    onShowMessage = showMessage,
                                    onOpenSetupGuide = { showSetupSheet = true },
                                )
                            }

                            composable(ROUTE_CONNECTIONS) {
                                ConnectionsScreen(
                                    allHosts = allHosts,
                                    hostStatuses = hostStatuses,
                                    isProbing = isProbingConnections,
                                    onRefreshStatuses = viewModel::refreshConnectionStatuses,
                                    onAddComputer = {
                                        editingHost = null
                                        viewModel.resetConnectionTest()
                                        showHostSheet = true
                                    },
                                    onEditComputer = { host ->
                                        editingHost = host
                                        viewModel.resetConnectionTest()
                                        showHostSheet = true
                                    },
                                    onOpenTelemetry = { id ->
                                        viewModel.selectHost(id)
                                        navigateToRoute(ROUTE_DASHBOARD)
                                    },
                                    onUpdateRouteMode = viewModel::updateHostRouteMode,
                                    onShowMessage = showMessage,
                                )
                            }

                            composable(ROUTE_SPECS) {
                                SpecsScreen(
                                    telemetryState = telemetryState,
                                    preferences = preferences,
                                    onShowMessage = showMessage,
                                )
                            }

                            composable(ROUTE_COMPUTERS) {
                                ComputersScreen(
                                    remoteHosts = remoteHosts,
                                    activeHostId = activeHost.id,
                                    onSelectHost = { id ->
                                        viewModel.selectHost(id)
                                        navigateToRoute(ROUTE_DASHBOARD)
                                    },
                                    onAddComputer = {
                                        editingHost = null
                                        viewModel.resetConnectionTest()
                                        showHostSheet = true
                                    },
                                    onEditComputer = { host ->
                                        editingHost = host
                                        viewModel.resetConnectionTest()
                                        showHostSheet = true
                                    },
                                    onDeleteComputer = viewModel::deleteRemoteHost,
                                    onOpenSetupGuide = { showSetupSheet = true },
                                )
                            }

                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    preferences = preferences,
                                    onSetRefreshInterval = viewModel::setRefreshInterval,
                                    onSetTempUnit = viewModel::setTempUnit,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSetCpuThreshold = viewModel::setCpuAlertThreshold,
                                    onSetRamThreshold = viewModel::setRamAlertThreshold,
                                    onSetTempThreshold = viewModel::setTempAlertThreshold,
                                    onClearHistory = viewModel::clearHistory,
                                    onShowMessage = showMessage,
                                )
                            }
                        }
                    }
                }
            }

            if (showHostSheet) {
                AddEditHostSheet(
                    editingHost = editingHost,
                    testState = connectionTestState,
                    onTestConnection = { form ->
                        viewModel.testHostConnection(
                            hostAddress = form.hostAddress,
                            port = form.port,
                            useHttps = form.useHttps,
                            protocol = form.protocol,
                            apiToken = form.apiToken,
                            localHost = form.localHost,
                            tailscaleHost = form.tailscaleHost,
                            routeMode = form.routeMode,
                        )
                    },
                    onSave = { form ->
                        viewModel.saveRemoteHost(
                            existingId = editingHost?.id,
                            name = form.name,
                            hostAddress = form.hostAddress,
                            port = form.port,
                            useHttps = form.useHttps,
                            protocol = form.protocol,
                            apiToken = form.apiToken,
                            localHost = form.localHost,
                            tailscaleHost = form.tailscaleHost,
                            routeMode = form.routeMode,
                            sshUser = form.sshUser,
                            sshPort = form.sshPort,
                            webAppUrl = form.webAppUrl,
                            platform = form.platform,
                            selectImmediately = false,
                        )
                        showHostSheet = false
                        editingHost = null
                        viewModel.resetConnectionTest()
                    },
                    onDismiss = {
                        showHostSheet = false
                        editingHost = null
                        viewModel.resetConnectionTest()
                    },
                )
            }

            if (showSetupSheet) {
                PcAgentSetupSheet(
                    onShowMessage = showMessage,
                    onDismiss = { showSetupSheet = false },
                )
            }
        }
    }
}
