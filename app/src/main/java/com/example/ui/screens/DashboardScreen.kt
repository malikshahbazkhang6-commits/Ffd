package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppTab
import com.example.data.AudioFlowUiState
import com.example.data.formatUptime
import com.example.data.signalQualityLabel
import com.example.ui.components.BluetoothRadarCanvas
import com.example.ui.components.EarbudsCaseIllustration
import com.example.ui.components.LucidBatteryRing
import com.example.ui.components.LucidGlassCard
import com.example.ui.components.LucidProximityPulse
import com.example.ui.components.LucidSectionHeader
import com.example.ui.components.LucidSignalBars
import com.example.ui.components.LucidStatusPill
import com.example.ui.components.LucidVolumeSlider
import com.example.ui.components.LucidWaveformLogo
import com.example.ui.components.RadarBlip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidTheme
import com.example.ui.theme.OutfitFamily
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    state: AudioFlowUiState,
    onRequestPermissions: () -> Unit,
    onRefresh: () -> Unit,
    onCycleTheme: () -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onToggleFind: () -> Unit,
    onLeftVolumeChange: (Float) -> Unit,
    onRightVolumeChange: (Float) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onToggleStereoReverse: (Boolean) -> Unit,
    onOpenBtSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val haptic = LocalHapticFeedback.current
    val t = state.telemetry
    val primaryDistStr = t.distanceMeters?.let { "%.1f m".format(it) } ?: "-- m"

    // Radar shows ONLY the connected Bluetooth earbuds & case anchored to the TOP side of the phone
    val radarBlips = buildList {
        if (t.isConnected || state.selectedDeviceAddress != null) {
            val activeAddr = state.selectedDeviceAddress ?: t.macAddress ?: "earbuds"
            val targetBearing = t.lockedBearingDeg ?: state.compassHeadingDeg
            add(
                RadarBlip(
                    id = activeAddr,
                    label = t.deviceName ?: "Earbuds",
                    distanceMeters = t.distanceMeters,
                    bearingDegrees = targetBearing,
                    rssi = t.rssi,
                    isPrimary = true,
                    isCase = false,
                    isOnline = t.isConnected || t.rssi != null,
                )
            )
            if (t.caseActive || t.caseBattery != null || t.caseLidState != com.example.data.CaseLidState.UNKNOWN) {
                add(
                    RadarBlip(
                        id = "${activeAddr}_case",
                        label = "Case",
                        distanceMeters = t.caseDistanceMeters ?: t.distanceMeters,
                        bearingDegrees = (targetBearing + 125f) % 360f,
                        rssi = t.caseRssi ?: t.rssi,
                        isPrimary = false,
                        isCase = true,
                        isOnline = t.caseActive || t.caseBattery != null,
                    )
                )
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header Bar matching the mockup
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LucidWaveformLogo(isActive = t.isConnected || state.isScanning || state.isFindingEarbuds)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = 1.2.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = {
                        if (state.preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycleTheme()
                    },
                    modifier = Modifier.testTag("header_theme_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Cycle Lucid theme",
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = { onNavigateTab(AppTab.SETTINGS) },
                    modifier = Modifier.testTag("header_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val statusLabel = when {
                    !t.isBtSupported -> stringResource(R.string.status_unavailable)
                    !t.isBtEnabled -> stringResource(R.string.status_bt_off)
                    state.isScanning -> stringResource(R.string.status_scanning)
                    t.isConnected -> stringResource(R.string.status_connected)
                    else -> stringResource(R.string.status_disconnected)
                }
                LucidStatusPill(
                    label = statusLabel,
                    isConnected = t.isConnected,
                    isWarning = !t.isBtEnabled || state.isScanning,
                    onClick = onOpenBtSettings,
                    modifier = Modifier.testTag("connection_status_pill"),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = t.frequencyText,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = palette.accentPrimary,
                    )
                    Text(
                        text = "•",
                        color = palette.textMuted,
                    )
                    Text(
                        text = t.batteryOverall?.let { "$it%" } ?: "--%",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                    )
                }
            }
        }

        // Permission banner when needed
        item {
            AnimatedVisibility(visible = !state.permissions.allRequiredGranted && t.isBtSupported) {
                LucidGlassCard(
                    accentGlow = palette.statusWarn,
                    contentPadding = 14.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = palette.statusWarn,
                            modifier = Modifier.size(26.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nearby Devices Permission",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = "Required to read earbud name, battery & RSSI radar distance.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                            )
                        }
                        Button(
                            onClick = onRequestPermissions,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentPrimary,
                                contentColor = Color(0xFF04101D),
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("grant_permissions_button"),
                        ) {
                            Text("Allow", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // HERO: Your Earbuds + Battery Rings (L, R, Case)
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    LucidSectionHeader(
                        painter = painterResource(id = R.drawable.ic_earbuds_pro),
                        title = t.deviceName ?: stringResource(R.string.label_your_earbuds),
                        trailing = {
                            if (t.batteryOverall != null) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(palette.statusGood.copy(alpha = 0.16f))
                                        .border(1.dp, palette.statusGood.copy(alpha = 0.5f), RoundedCornerShape(50))
                                        .padding(horizontal = 9.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bluetooth,
                                        contentDescription = null,
                                        tint = palette.statusGood,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "Headset ${t.batteryOverall}%",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.statusGood,
                                    )
                                }
                            } else {
                                Text(
                                    text = state.preferences.themeId.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accentPrimary,
                                )
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EarbudsCaseIllustration(
                            caseBattery = t.caseBattery,
                            isConnected = t.isConnected,
                            leftActive = t.leftActive,
                            rightActive = t.rightActive,
                            caseCharging = t.caseCharging,
                            lidState = t.caseLidState,
                            modifier = Modifier
                                .weight(1.0f)
                                .aspectRatio(0.95f),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(
                            modifier = Modifier.weight(1.25f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                LucidBatteryRing(
                                    percentage = t.leftBattery,
                                    label = "Left",
                                    badge = "L",
                                    ringSize = 66.dp,
                                    accentOverride = palette.leftChannelColor,
                                    isCharging = t.leftCharging,
                                    isOff = !t.leftActive,
                                    badgePainter = painterResource(id = R.drawable.ic_earbud_left),
                                )
                                LucidBatteryRing(
                                    percentage = t.rightBattery,
                                    label = "Right",
                                    badge = "R",
                                    ringSize = 66.dp,
                                    accentOverride = palette.rightChannelColor,
                                    isCharging = t.rightCharging,
                                    isOff = !t.rightActive,
                                    badgePainter = painterResource(id = R.drawable.ic_earbud_right),
                                )
                            }
                            LucidBatteryRing(
                                percentage = t.caseBattery,
                                label = stringResource(R.string.label_charging_case),
                                badge = "CASE",
                                ringSize = 60.dp,
                                accentOverride = palette.statusGood,
                                isCharging = t.caseCharging,
                                isOff = !t.caseActive && t.caseBattery == null,
                                badgePainter = painterResource(id = R.drawable.ic_charging_case),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = t.batterySourceNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Bluetooth Radar Preview Card
        item {
            LucidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_radar_card"),
                onClick = { onNavigateTab(AppTab.RADAR) },
            ) {
                Column {
                    LucidSectionHeader(
                        icon = Icons.Rounded.Radar,
                        title = stringResource(R.string.label_bluetooth_radar),
                        trailing = {
                            Text(
                                text = "Open",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentPrimary,
                            )
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BluetoothRadarCanvas(
                            blips = radarBlips,
                            isScanning = state.isScanning,
                            headingDegrees = state.compassHeadingDeg,
                            compact = true,
                            primaryDistanceText = primaryDistStr,
                            modifier = Modifier
                                .weight(1.2f)
                                .aspectRatio(1f),
                        )
                        Column(
                            modifier = Modifier.weight(0.95f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MiniMetricChip(
                                label = "Heading",
                                value = "${state.compassHeadingDeg.roundToInt()}°",
                                accent = palette.accentPrimary,
                            )
                            MiniMetricChip(
                                label = "Distance",
                                value = primaryDistStr,
                                accent = palette.statusGood,
                            )
                            MiniMetricChip(
                                label = "Signal",
                                value = t.rssi?.let { "$it dBm" } ?: "-- dBm",
                                accent = palette.accentSecondary,
                            )
                        }
                    }
                }
            }
        }

        // Audio Controls Card (L / R / Master)
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    LucidSectionHeader(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = stringResource(R.string.label_audio_controls),
                        accentColor = palette.accentSecondary,
                        trailing = {
                            Text(
                                text = "Balance",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                            )
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Left Channel
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.label_left_volume),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                            )
                            Text(
                                text = "${(state.preferences.leftBalance * 100).roundToInt()}%",
                                fontFamily = OutfitFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = palette.leftChannelColor,
                            )
                            LucidVolumeSlider(
                                value = state.preferences.leftBalance,
                                onValueChange = onLeftVolumeChange,
                                accentColor = palette.leftChannelColor,
                                modifier = Modifier.testTag("left_volume_slider"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                IconButton(onClick = { onLeftVolumeChange(state.preferences.leftBalance - 0.05f) }) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease left volume", tint = palette.textSecondary)
                                }
                                IconButton(onClick = { onLeftVolumeChange(state.preferences.leftBalance + 0.05f) }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase left volume", tint = palette.leftChannelColor)
                                }
                            }
                        }

                        // Right Channel
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.label_right_volume),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                            )
                            Text(
                                text = "${(state.preferences.rightBalance * 100).roundToInt()}%",
                                fontFamily = OutfitFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = palette.rightChannelColor,
                            )
                            LucidVolumeSlider(
                                value = state.preferences.rightBalance,
                                onValueChange = onRightVolumeChange,
                                accentColor = palette.rightChannelColor,
                                modifier = Modifier.testTag("right_volume_slider"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                IconButton(onClick = { onRightVolumeChange(state.preferences.rightBalance - 0.05f) }) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease right volume", tint = palette.textSecondary)
                                }
                                IconButton(onClick = { onRightVolumeChange(state.preferences.rightBalance + 0.05f) }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase right volume", tint = palette.rightChannelColor)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeDown,
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.label_master_volume),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary,
                            )
                        }
                        Text(
                            text = "${(state.masterVolume * 100).roundToInt()}%",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = palette.textPrimary,
                        )
                    }
                    LucidVolumeSlider(
                        value = state.masterVolume,
                        onValueChange = onMasterVolumeChange,
                        accentColor = palette.accentPrimary,
                        modifier = Modifier.testTag("master_volume_slider"),
                    )
                }
            }
        }

        // Compact Stereo Reverse Audio Quick Card (opens full lab in Controls)
        item {
            val isReversed = state.preferences.stereoReverseEnabled
            val modeAccent = if (isReversed) palette.accentSecondary else palette.accentPrimary
            LucidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_stereo_reverse_card"),
                accentGlow = if (isReversed) palette.accentSecondary else null,
                onClick = { onNavigateTab(AppTab.CONTROLS) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(modeAccent.copy(alpha = 0.20f))
                            .border(1.dp, modeAccent.copy(alpha = 0.60f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Stereo Reverse Audio",
                            tint = modeAccent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Stereo Reverse Audio",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                        )
                        Text(
                            text = if (isReversed) "L ↔ R Reversed • Tap for PUBG test" else "Normal Audio • Tap for L/R & PUBG test",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = modeAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Switch(
                        checked = isReversed,
                        onCheckedChange = onToggleStereoReverse,
                        modifier = Modifier.testTag("dashboard_reverse_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF06101B),
                            checkedTrackColor = palette.accentSecondary,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.ringTrack,
                        ),
                    )
                }
            }
        }

        // Connection Info + Signal Strength & Proximity row
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.Link,
                        title = stringResource(R.string.label_connection_info),
                        trailing = {
                            Icon(
                                imageVector = if (t.isConnected) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
                                contentDescription = null,
                                tint = if (t.isConnected) palette.statusGood else palette.textMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                    )
                    InfoTelemetryRow("Device Name", t.deviceName ?: "Not connected")
                    InfoTelemetryRow("MAC Address", t.macAddress ?: if (state.permissions.btConnectGranted) "Unavailable" else "Permission needed")
                    InfoTelemetryRow("Frequency", t.frequencyText)
                    InfoTelemetryRow("Audio Codec", t.codecName ?: "Awaiting A2DP")
                    InfoTelemetryRow("Sample Rate", t.sampleRateHz?.let { "${it / 1000.0} kHz".replace(".0 kHz", " kHz") } ?: "-- kHz")
                    InfoTelemetryRow("Connection", if (t.isConnected) "Active (${formatUptime(state.uptimeSeconds)})" else "Idle")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LucidGlassCard(modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LucidSectionHeader(
                            icon = Icons.Rounded.SignalCellularAlt,
                            title = "Signal",
                            accentColor = palette.statusGood,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LucidSignalBars(rssi = t.rssi, barCount = 7, height = 34.dp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = signalQualityLabel(t.rssi),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (t.rssi != null) palette.statusGood else palette.textMuted,
                        )
                        Text(
                            text = t.rssi?.let { "$it dBm" } ?: "-- dBm",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.5.sp,
                            color = palette.textSecondary,
                        )
                    }
                }
                LucidGlassCard(
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(AppTab.RADAR) },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LucidSectionHeader(
                            icon = Icons.Rounded.Place,
                            title = "Proximity",
                            accentColor = palette.accentPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LucidProximityPulse(
                            hasSignal = t.distanceMeters != null,
                            proximityColor = if (t.distanceMeters != null) palette.statusGood else palette.accentPrimary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = t.proximityLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (t.distanceMeters != null) palette.statusGood else palette.textMuted,
                        )
                        Text(
                            text = t.proximityRange,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        }

        // Quick Actions
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.GraphicEq,
                        title = stringResource(R.string.label_quick_actions),
                        accentColor = palette.statusWarn,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickActionButton(
                            icon = if (state.isFindingEarbuds) Icons.Rounded.StopCircle else Icons.Rounded.GraphicEq,
                            label = if (state.isFindingEarbuds) "Stop Ping" else "Find Buds",
                            accent = if (state.isFindingEarbuds) palette.statusAlert else palette.accentPrimary,
                            onClick = onToggleFind,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_find_earbuds_button"),
                        )
                        QuickActionButton(
                            icon = Icons.Rounded.Refresh,
                            label = "Refresh",
                            accent = palette.statusGood,
                            onClick = onRefresh,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_refresh_button"),
                        )
                        QuickActionButton(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            label = "BT Menu",
                            accent = palette.accentSecondary,
                            onClick = onOpenBtSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_bt_settings_button"),
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.tagline_footer),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun MiniMetricChip(
    label: String,
    value: String,
    accent: Color,
) {
    val palette = LucidTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.backgroundDeep.copy(alpha = if (palette.isDark) 0.55f else 0.65f))
            .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
        )
        Text(
            text = value,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun InfoTelemetryRow(label: String, value: String) {
    val palette = LucidTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted,
            modifier = Modifier.weight(0.45f),
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.55f),
        )
    }
}

@Composable
private fun QuickActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.22f), palette.glassFillBottom)
                )
            )
            .border(1.dp, accent.copy(alpha = 0.50f), shape)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
