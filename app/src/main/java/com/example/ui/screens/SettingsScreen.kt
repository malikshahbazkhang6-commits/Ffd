package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AudioFlowUiState
import com.example.data.PathLossEnv
import com.example.data.RefreshInterval
import com.example.ui.components.LucidGlassCard
import com.example.ui.components.LucidSectionHeader
import com.example.ui.components.LucidVolumeSlider
import com.example.ui.theme.AllLucidPalettes
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidPalette
import com.example.ui.theme.LucidTheme
import com.example.ui.theme.LucidThemeId
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: AudioFlowUiState,
    onSelectTheme: (LucidThemeId) -> Unit,
    onSelectRefresh: (RefreshInterval) -> Unit,
    onSelectPathLossEnv: (PathLossEnv) -> Unit,
    onTxPowerChange: (Int) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleBatteryAlerts: (Boolean) -> Unit,
    onLowBatteryThresholdChange: (Int) -> Unit,
    onToggleConnectionAlerts: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenBtSettings: () -> Unit,
    onRefreshNow: () -> Unit,
    onResetSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val prefs = state.preferences

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.textPrimary,
                )
                Text(
                    text = "Lucid glass themes, calibration & permissions",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            }
        }

        // Lucid Theme Gallery (2x3 glowing cards)
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.Palette,
                        title = "Lucid Glass Themes",
                    )
                    val rows = AllLucidPalettes.chunked(2)
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { p ->
                                ThemeSwatchCard(
                                    swatch = p,
                                    isSelected = p.id == prefs.themeId,
                                    onClick = { onSelectTheme(p.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_option_${p.id.name.lowercase()}"),
                                )
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Permissions & Hardware Status
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.Security,
                        title = "Permissions & Radio",
                        accentColor = if (state.permissions.allRequiredGranted) palette.statusGood else palette.statusWarn,
                    )
                    PermissionStatusRow("Nearby Devices (Connect)", state.permissions.btConnectGranted)
                    PermissionStatusRow("BLE Proximity (Scan)", state.permissions.btScanGranted)
                    PermissionStatusRow("Bluetooth Radio Enabled", state.telemetry.isBtEnabled)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onRequestPermissions,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_grant_perms"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentPrimary,
                                contentColor = Color(0xFF04101D),
                            ),
                        ) {
                            Text("Permissions", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("App Info")
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenBtSettings,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Open System Bluetooth Settings")
                    }
                }
            }
        }

        // Auto Refresh Interval
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.Refresh,
                        title = "Telemetry Refresh",
                        trailing = {
                            Text(
                                text = prefs.refreshInterval.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accentPrimary,
                            )
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RefreshInterval.entries.forEach { interval ->
                            val selected = prefs.refreshInterval == interval
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) palette.accentPrimary.copy(alpha = 0.24f) else palette.glassFillBottom)
                                    .border(1.dp, if (selected) palette.accentPrimary else palette.glassBorderMid, RoundedCornerShape(12.dp))
                                    .clickable { onSelectRefresh(interval) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = interval.label.replace("Every ", ""),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.textPrimary else palette.textSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onRefreshNow,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Refresh Now")
                    }
                }
            }
        }

        // Radar Distance Calibration
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.Radar,
                        title = "Radar Calibration",
                        accentColor = palette.accentSecondary,
                    )
                    Text(
                        text = "Environment Path-Loss Model",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PathLossEnv.entries.forEach { env ->
                            val selected = prefs.pathLossEnv == env
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) palette.accentSecondary.copy(alpha = 0.24f) else palette.glassFillBottom)
                                    .border(1.dp, if (selected) palette.accentSecondary else palette.glassBorderMid, RoundedCornerShape(12.dp))
                                    .clickable { onSelectPathLossEnv(env) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = env.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) palette.textPrimary else palette.textSecondary,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Reference TX Power (1m)",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSecondary,
                        )
                        Text(
                            text = "${prefs.txPowerRefDbm} dBm",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = palette.accentPrimary,
                        )
                    }
                    LucidVolumeSlider(
                        value = prefs.txPowerRefDbm.toFloat(),
                        onValueChange = { onTxPowerChange(it.roundToInt()) },
                        valueRange = -80f..-40f,
                        accentColor = palette.accentSecondary,
                    )
                }
            }
        }

        // Alerts & Feedback Toggles
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Alerts & Feedback",
                        accentColor = palette.statusGood,
                    )
                    SettingsToggleRow(
                        icon = Icons.Rounded.BatteryAlert,
                        title = "Battery Alerts",
                        subtitle = "Warn below ${prefs.lowBatteryThreshold}% charge",
                        checked = prefs.batteryAlertsEnabled,
                        onCheckedChange = onToggleBatteryAlerts,
                    )
                    if (prefs.batteryAlertsEnabled) {
                        LucidVolumeSlider(
                            value = prefs.lowBatteryThreshold.toFloat(),
                            onValueChange = { onLowBatteryThresholdChange(it.roundToInt()) },
                            valueRange = 10f..40f,
                            accentColor = palette.statusWarn,
                        )
                    }
                    SettingsToggleRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Connection Alerts",
                        subtitle = "Notify when earbuds connect or drop",
                        checked = prefs.connectionAlertsEnabled,
                        onCheckedChange = onToggleConnectionAlerts,
                    )
                    SettingsToggleRow(
                        icon = Icons.Rounded.Vibration,
                        title = "Haptic Feedback",
                        subtitle = "Subtle tactile response on theme & controls",
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                    )
                }
            }
        }

        // Reset & About
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.Info,
                        title = "About Audio Flow",
                    )
                    InfoTelemetryRow("Version", "1.0.0")
                    InfoTelemetryRow("Active Theme", prefs.themeId.displayName)
                    Text(
                        text = "Built with real Android Bluetooth, A2DP codec, AudioManager, and compass APIs. Individual L/R earbud or charging case percentages appear when exposed by the headset or OS.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        fontSize = 11.5.sp,
                    )
                    OutlinedButton(
                        onClick = onResetSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reset_settings_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Settings to Defaults")
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    swatch: LucidPalette,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePalette = LucidTheme.palette
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(swatch.swatchBg)
            .border(
                width = if (isSelected) 2.2.dp else 1.dp,
                brush = Brush.linearGradient(listOf(swatch.swatchPrimary, swatch.swatchSecondary)),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(swatch.swatchPrimary))
                Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(swatch.swatchSecondary))
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Active theme",
                    tint = swatch.swatchPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = swatch.id.displayName,
            style = MaterialTheme.typography.labelLarge,
            color = if (swatch.isDark) Color(0xFFF3F8FF) else Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (swatch.isDark) "Dark glass" else "Light frost",
            style = MaterialTheme.typography.labelSmall,
            color = if (swatch.isDark) Color(0xFF9EB4D8) else Color(0xFF475569),
            maxLines = 1,
        )
    }
}

@Composable
private fun PermissionStatusRow(label: String, granted: Boolean) {
    val palette = LucidTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background((if (granted) palette.statusGood else palette.statusWarn).copy(alpha = 0.16f))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Text(
                text = if (granted) "Granted" else "Needed",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (granted) palette.statusGood else palette.statusWarn,
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LucidTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = palette.accentPrimary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textMuted, fontSize = 11.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accentPrimary,
            ),
        )
    }
}
