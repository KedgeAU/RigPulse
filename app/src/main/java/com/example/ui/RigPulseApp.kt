package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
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
import com.example.R
import com.example.model.ComputerHost
import com.example.ui.screens.AddEditHostSheet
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
const val ROUTE_SETTINGS = "settings"

private const val PAGE_OVERVIEW = 0
private const val PAGE_CONNECTIONS = 1
private const val PAGE_SPECS = 2
private const val PAGE_SETTINGS = 3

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
    NavItem(ROUTE_SETTINGS, R.string.nav_settings, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_settings"),
)

@Composable
fun RigPulseApp(viewModel: RigPulseViewModel) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val allHosts by viewModel.allHosts.collectAsStateWithLifecycle()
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
        val pagerState = rememberPagerState(
            initialPage = PAGE_OVERVIEW,
            pageCount = { TopDestinations.size },
        )
        val overviewListState = rememberLazyListState()
        val connectionsListState = rememberLazyListState()
        val specsListState = rememberLazyListState()
        val settingsListState = rememberLazyListState()

        val navigateToPage: (Int) -> Unit = { page ->
            if (page in TopDestinations.indices) {
                coroutineScope.launch {
                    pagerState.animateScrollToPage(page)
                }
            }
        }

        BackHandler(enabled = pagerState.currentPage != PAGE_OVERVIEW) {
            navigateToPage(PAGE_OVERVIEW)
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
                                TopDestinations.forEachIndexed { index, item ->
                                    val selected = pagerState.currentPage == index
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToPage(index) },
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
                            TopDestinations.forEachIndexed { index, item ->
                                val selected = pagerState.currentPage == index
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToPage(index) },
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

                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 0,
                        key = { page -> TopDestinations[page].route },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("rigpulse_tab_pager"),
                    ) { page ->
                        when (page) {
                            PAGE_OVERVIEW -> {
                                DashboardScreen(
                                    allHosts = allHosts,
                                    activeHost = activeHost,
                                    hostStatuses = hostStatuses,
                                    latestSnapshots = latestSnapshots,
                                    preferences = preferences,
                                    onRefreshAll = viewModel::refreshNow,
                                    onSelectDevice = { hostId ->
                                        viewModel.selectHost(hostId)
                                        navigateToPage(PAGE_CONNECTIONS)
                                    },
                                    listState = overviewListState,
                                )
                            }

                            PAGE_CONNECTIONS -> {
                                ConnectionsScreen(
                                    allHosts = allHosts,
                                    activeHost = activeHost,
                                    hostStatuses = hostStatuses,
                                    telemetryState = telemetryState,
                                    history = history,
                                    preferences = preferences,
                                    isProbing = isProbingConnections,
                                    isPollingPaused = isPollingPaused,
                                    onSelectHost = viewModel::selectHost,
                                    onRefreshStatuses = viewModel::refreshConnectionStatuses,
                                    onRefreshTelemetry = viewModel::refreshNow,
                                    onTogglePause = viewModel::togglePollingPaused,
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
                                    onUpdateRouteMode = viewModel::updateHostRouteMode,
                                    onShowMessage = showMessage,
                                    listState = connectionsListState,
                                )
                            }

                            PAGE_SPECS -> {
                                SpecsScreen(
                                    telemetryState = telemetryState,
                                    preferences = preferences,
                                    onShowMessage = showMessage,
                                    listState = specsListState,
                                )
                            }

                            PAGE_SETTINGS -> {
                                SettingsScreen(
                                    preferences = preferences,
                                    onSetRefreshInterval = viewModel::setRefreshInterval,
                                    onSetTempUnit = viewModel::setTempUnit,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSetCpuThreshold = viewModel::setCpuAlertThreshold,
                                    onSetRamThreshold = viewModel::setRamAlertThreshold,
                                    onSetTempThreshold = viewModel::setTempAlertThreshold,
                                    onSaveTerminalHubPush = viewModel::saveTerminalHubPushConfig,
                                    onClearHistory = viewModel::clearHistory,
                                    onShowMessage = showMessage,
                                    listState = settingsListState,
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
