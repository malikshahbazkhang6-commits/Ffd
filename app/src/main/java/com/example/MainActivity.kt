package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppTab
import com.example.ui.components.LiquidAuroraBackground
import com.example.ui.screens.ControlsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AudioFlowTheme
import com.example.ui.theme.LucidTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: AudioFlowViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            AudioFlowTheme(themeId = state.preferences.themeId) {
                AudioFlowApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun AudioFlowApp(viewModel: AudioFlowViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LucidTheme.palette
    val snackbarHostState = remember { SnackbarHostState() }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        viewModel.onPermissionsResult()
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { _ ->
        viewModel.refreshTelemetry()
    }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissBanner()
    }

    // Back button returns from secondary tabs to Home
    BackHandler(enabled = state.currentTab != AppTab.HOME) {
        viewModel.selectTab(AppTab.HOME)
    }

    val requestPermissions = {
        permissionsLauncher.launch(viewModel.btManager.requiredRuntimePermissions())
    }
    val enableBluetooth = {
        runCatching { enableBtLauncher.launch(viewModel.buildEnableBluetoothIntent()) }
        Unit
    }

    LiquidAuroraBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (useRail) 8.dp else 4.dp),
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        LucidBottomNavBar(
                            currentTab = state.currentTab,
                            onSelectTab = viewModel::selectTab,
                        )
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = innerPadding.calculateTopPadding(),
                            bottom = if (useRail) innerPadding.calculateBottomPadding() else innerPadding.calculateBottomPadding(),
                        ),
                ) {
                    if (useRail) {
                        LucidNavRail(
                            currentTab = state.currentTab,
                            onSelectTab = viewModel::selectTab,
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Crossfade(
                            targetState = state.currentTab,
                            animationSpec = tween(durationMillis = 220),
                            label = "tab_crossfade",
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp),
                        ) { tab ->
                            when (tab) {
                                AppTab.HOME -> DashboardScreen(
                                    state = state,
                                    onRequestPermissions = requestPermissions,
                                    onRefresh = { viewModel.refreshTelemetry() },
                                    onCycleTheme = viewModel::cycleTheme,
                                    onNavigateTab = viewModel::selectTab,
                                    onToggleFind = { viewModel.toggleFindEarbuds() },
                                    onLeftVolumeChange = viewModel::setLeftBalance,
                                    onRightVolumeChange = viewModel::setRightBalance,
                                    onMasterVolumeChange = viewModel::setMasterVolume,
                                    onToggleStereoReverse = viewModel::setStereoReverseEnabled,
                                    onOpenBtSettings = viewModel::openBluetoothSettings,
                                )

                                AppTab.RADAR -> RadarScreen(
                                    state = state,
                                    onToggleScan = viewModel::toggleBleScan,
                                    onClearScans = viewModel::clearScanResults,
                                    onSelectDevice = viewModel::selectDevice,
                                    onSetFindingChannel = viewModel::setFindingChannel,
                                    onToggleFind = viewModel::toggleFindEarbuds,
                                    onRequestPermissions = requestPermissions,
                                )

                                AppTab.CONTROLS -> ControlsScreen(
                                    state = state,
                                    onLeftBalanceChange = viewModel::setLeftBalance,
                                    onRightBalanceChange = viewModel::setRightBalance,
                                    onResetCenter = viewModel::resetBalanceCenter,
                                    onToggleLinkBalance = viewModel::setLinkedBalance,
                                    onMasterVolumeChange = viewModel::setMasterVolume,
                                    onStepMasterVolume = viewModel::stepMasterVolume,
                                    onPlayTestTone = viewModel::playHearingTestTone,
                                    onStopPlayback = viewModel::stopAudioPlayback,
                                    onToggleFindEarbuds = viewModel::toggleFindEarbuds,
                                    onToggleStereoReverse = viewModel::setStereoReverseEnabled,
                                    onTogglePubgTest = viewModel::togglePubgAudioTest,
                                    onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                                )

                                AppTab.DEVICES -> DevicesScreen(
                                    state = state,
                                    onSearchChange = viewModel::setDeviceSearchQuery,
                                    onToggleSort = viewModel::toggleSortBySignal,
                                    onToggleScan = viewModel::toggleBleScan,
                                    onRefresh = { viewModel.refreshTelemetry() },
                                    onSelectDevice = viewModel::selectDevice,
                                    onRequestPermissions = requestPermissions,
                                    onOpenBtSettings = viewModel::openBluetoothSettings,
                                    onEnableBluetooth = enableBluetooth,
                                )

                                AppTab.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onSelectTheme = viewModel::setTheme,
                                    onSelectRefresh = viewModel::setRefreshInterval,
                                    onSelectPathLossEnv = viewModel::setPathLossEnv,
                                    onTxPowerChange = viewModel::setTxPowerRef,
                                    onToggleHaptics = viewModel::setHapticsEnabled,
                                    onToggleBatteryAlerts = viewModel::setBatteryAlertsEnabled,
                                    onLowBatteryThresholdChange = viewModel::setLowBatteryThreshold,
                                    onToggleConnectionAlerts = viewModel::setConnectionAlertsEnabled,
                                    onRequestPermissions = requestPermissions,
                                    onOpenAppSettings = viewModel::openAppSettings,
                                    onOpenBtSettings = viewModel::openBluetoothSettings,
                                    onRefreshNow = { viewModel.refreshTelemetry() },
                                    onResetSettings = viewModel::resetSettings,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean): ImageVector? = when (tab) {
    AppTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    AppTab.RADAR -> if (selected) Icons.Rounded.Radar else Icons.Outlined.Radar
    AppTab.CONTROLS -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Tune
    AppTab.DEVICES -> null
    AppTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}

@Composable
private fun LucidBottomNavBar(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    val palette = LucidTheme.palette
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(palette.navSurface, palette.glassFillTop, palette.navSurface)
                    )
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.horizontalGradient(
                        listOf(palette.glassBorderStart, palette.glassBorderMid, palette.glassBorderEnd)
                    ),
                    shape = RoundedCornerShape(26.dp),
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTab.entries.forEach { tab ->
                val selected = tab == currentTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (selected) {
                                Brush.verticalGradient(
                                    listOf(
                                        palette.accentPrimary.copy(alpha = 0.28f),
                                        palette.accentSecondary.copy(alpha = 0.14f),
                                    )
                                )
                            } else {
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                            }
                        )
                        .clickable { onSelectTab(tab) }
                        .testTag("nav_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val iconVec = tabIcon(tab, selected)
                    if (iconVec != null) {
                        Icon(
                            imageVector = iconVec,
                            contentDescription = tab.label,
                            tint = if (selected) palette.accentPrimary else palette.textMuted,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_earbuds_pro),
                            contentDescription = tab.label,
                            tint = if (selected) palette.accentPrimary else palette.textMuted,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) palette.textPrimary else palette.textMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun LucidNavRail(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    Column(
        modifier = modifier
            .width(82.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(palette.navSurface)
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(
                    listOf(palette.glassBorderStart, palette.glassBorderMid, palette.glassBorderEnd)
                ),
                shape = RoundedCornerShape(26.dp),
            )
            .padding(vertical = 14.dp, horizontal = 6.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppTab.entries.forEach { tab ->
            val selected = tab == currentTab
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) palette.accentPrimary.copy(alpha = 0.24f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .testTag("rail_${tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val iconVec = tabIcon(tab, selected)
                if (iconVec != null) {
                    Icon(
                        imageVector = iconVec,
                        contentDescription = tab.label,
                        tint = if (selected) palette.accentPrimary else palette.textMuted,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_earbuds_pro),
                        contentDescription = tab.label,
                        tint = if (selected) palette.accentPrimary else palette.textMuted,
                        modifier = Modifier.size(25.dp),
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) palette.textPrimary else palette.textMuted,
                )
            }
        }
    }
}
