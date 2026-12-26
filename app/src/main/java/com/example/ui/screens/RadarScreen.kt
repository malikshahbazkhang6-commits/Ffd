package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AudioChannel
import com.example.data.AudioFlowUiState
import com.example.data.CaseLidState
import com.example.data.signalQualityLabel
import com.example.ui.components.BluetoothRadarCanvas
import com.example.ui.components.LucidGlassCard
import com.example.ui.components.LucidSectionHeader
import com.example.ui.components.RadarBlip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidTheme
import com.example.ui.theme.OutfitFamily
import kotlin.math.roundToInt

@Composable
fun RadarScreen(
    state: AudioFlowUiState,
    onToggleScan: () -> Unit,
    onClearScans: () -> Unit,
    onSelectDevice: (String) -> Unit,
    onSetFindingChannel: (AudioChannel) -> Unit,
    onToggleFind: (AudioChannel) -> Unit,
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val t = state.telemetry
    val primaryDist = t.distanceMeters?.let { "%.1f m".format(it) } ?: "-- m"

    // Radar shows ONLY the connected Bluetooth earbuds & case anchored to the TOP side of the phone
    val blips = buildList {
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
            add(
                RadarBlip(
                    id = "${activeAddr}_case",
                    label = "Case",
                    distanceMeters = t.caseDistanceMeters ?: t.distanceMeters,
                    bearingDegrees = (targetBearing + 42f) % 360f,
                    rssi = t.caseRssi ?: t.rssi,
                    isPrimary = false,
                    isCase = true,
                    isOnline = t.caseActive || t.caseBattery != null,
                )
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Proximity Radar",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "2.4 GHz BLE signal & live compass heading",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
                IconButton(
                    onClick = onClearScans,
                    modifier = Modifier.testTag("clear_radar_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear radar results",
                        tint = palette.textSecondary,
                    )
                }
            }
        }

        // Large Sweeping Radar Card
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = null,
                                tint = if (t.isConnected) palette.statusGood else palette.textMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = t.deviceName ?: "No Connected Earbuds",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = if (t.isConnected) "Connected" else "Offline",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.5.sp,
                            color = if (t.isConnected) palette.statusGood else palette.textMuted,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    BluetoothRadarCanvas(
                        blips = blips,
                        isScanning = state.isScanning,
                        headingDegrees = state.compassHeadingDeg,
                        maxRangeMeters = 15f,
                        compact = false,
                        primaryDistanceText = primaryDist,
                        directionHint = t.relativeDirectionText,
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .aspectRatio(1f),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    // Scale Legend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        listOf("3m", "7m", "11m", "15m").forEach { ring ->
                            Text(
                                text = ring,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = palette.textMuted,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (!state.permissions.allRequiredGranted) onRequestPermissions() else onToggleScan()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("radar_scan_toggle_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isScanning) palette.statusAlert else palette.accentPrimary,
                            contentColor = Color(0xFF04101D),
                        ),
                    ) {
                        Icon(
                            imageVector = if (state.isScanning) Icons.Rounded.StopCircle else Icons.Rounded.Radar,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                !state.permissions.allRequiredGranted -> "Grant Permissions to Scan"
                                state.isScanning -> "Stop Radar Scan"
                                else -> "Start Live Scan"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Telemetry Summary Grid (Distance / RSSI / Heading / Band)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RadarStatCard("Distance", primaryDist, t.proximityLabel, Icons.Rounded.Radar, palette.statusGood, Modifier.weight(1f))
                RadarStatCard("RSSI", t.rssi?.let { "$it dBm" } ?: "--", signalQualityLabel(t.rssi), Icons.Rounded.SignalCellularAlt, palette.accentPrimary, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RadarStatCard("Heading", "${state.compassHeadingDeg.roundToInt()}°", "Compass", Icons.Rounded.Explore, palette.accentSecondary, Modifier.weight(1f))
                RadarStatCard("Radio Band", if (t.isBtEnabled) "2.4 GHz" else "Off", state.preferences.pathLossEnv.label, Icons.Rounded.Radio, palette.statusWarn, Modifier.weight(1f))
            }
        }

        // RSSI Signal Stability Sparkline
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    LucidSectionHeader(
                        icon = Icons.Rounded.SignalCellularAlt,
                        title = "RSSI Stability Trend",
                        trailing = {
                            Text(
                                text = "TX ${state.preferences.txPowerRefDbm} dBm",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = palette.textMuted,
                            )
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (t.rssiHistory.size >= 2) {
                        RssiSparkline(
                            values = t.rssiHistory,
                            lineColor = palette.accentPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Start scanning to plot live RSSI readings",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted,
                            )
                        }
                    }
                }
            }
        }

        // Find Earbuds Acoustic Beacon Strip
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Find Earbuds Acoustic Ping",
                        accentColor = palette.accentSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AudioChannel.entries.forEach { ch ->
                            val selected = state.findingChannel == ch
                            val accent = when (ch) {
                                AudioChannel.LEFT -> palette.leftChannelColor
                                AudioChannel.RIGHT -> palette.rightChannelColor
                                AudioChannel.BOTH -> palette.accentPrimary
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) accent.copy(alpha = 0.24f) else palette.glassFillBottom)
                                    .border(1.2.dp, if (selected) accent else palette.glassBorderMid, RoundedCornerShape(14.dp))
                                    .clickable { onSetFindingChannel(ch) }
                                    .testTag("find_channel_${ch.name.lowercase()}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${ch.label} (${ch.shortLabel})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) palette.textPrimary else palette.textSecondary,
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { onToggleFind(state.findingChannel) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("radar_find_ping_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isFindingEarbuds) palette.statusAlert else palette.accentSecondary,
                            contentColor = Color(0xFF0A0414),
                        ),
                    ) {
                        Icon(
                            imageVector = if (state.isFindingEarbuds) Icons.Rounded.StopCircle else Icons.Rounded.GraphicEq,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isFindingEarbuds) "Stop Acoustic Ping" else "Play Ping on ${state.findingChannel.label}",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Connected Earbuds & Case Dedicated Status Strip (replaces unrelated nearby list)
        item {
            Text(
                text = "Tracked Bluetooth & Case",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            LucidGlassCard(
                accentGlow = if (t.isConnected) palette.accentPrimary else null,
                contentPadding = 13.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = "Connected earbuds",
                        tint = if (t.isConnected) palette.accentPrimary else palette.textMuted,
                        modifier = Modifier.size(28.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = t.deviceName ?: "Bluetooth Earbuds",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                        )
                        Text(
                            text = when {
                                t.leftBattery != null || t.rightBattery != null ->
                                    "L: ${t.leftBattery?.let { "$it%" } ?: "OFF"} • R: ${t.rightBattery?.let { "$it%" } ?: "OFF"}"
                                t.batteryOverall != null -> "Headset combined: ${t.batteryOverall}%"
                                t.isConnected -> "Connected • L/R battery not exposed"
                                else -> "Disconnected / OFF"
                            },
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = palette.textSecondary,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = primaryDist,
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = if (t.distanceMeters != null) palette.statusGood else palette.textMuted,
                        )
                        Text(
                            text = t.rssi?.let { "$it dBm" } ?: "-- dBm",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.5.sp,
                            color = palette.textMuted,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LucidGlassCard(
                accentGlow = if (t.caseActive || t.caseBattery != null) palette.statusGood else null,
                contentPadding = 13.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Inventory2,
                        contentDescription = "Charging case",
                        tint = if (t.caseActive || t.caseBattery != null) palette.statusGood else palette.textMuted,
                        modifier = Modifier.size(28.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Charging Case",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (t.caseLidState == CaseLidState.OPEN) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (t.caseLidState == CaseLidState.OPEN) palette.statusGood else palette.textMuted,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = when (t.caseLidState) {
                                    CaseLidState.OPEN -> "Lid Open"
                                    CaseLidState.CLOSED -> "Lid Closed"
                                    CaseLidState.UNKNOWN -> "No lid signal reported"
                                },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = palette.textSecondary,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = t.caseBattery?.let { "$it%" } ?: "OFF",
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = if (t.caseBattery != null) palette.statusGood else palette.textMuted,
                        )
                        Text(
                            text = t.caseDistanceMeters?.let { "%.1f m".format(it) } ?: "-- m",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.5.sp,
                            color = palette.textMuted,
                        )
                    }
                }
            }
        }

        // Honest Physics/API Note
        item {
            LucidGlassCard(contentPadding = 12.dp) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Point the top edge (PHONE TOP ▲) forward and slowly rotate in a circle while scanning. Audio Flow records real RSSI strength by compass heading (${t.headingSamplesCount}/12 sectors sampled) to guide you toward the strongest signal—distance in meters uses the ${state.preferences.pathLossEnv.description.lowercase()} path-loss model.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        fontSize = 11.5.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun RadarStatCard(
    label: String,
    value: String,
    sub: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    LucidGlassCard(modifier = modifier, contentPadding = 12.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = palette.textPrimary,
                maxLines = 1,
            )
            Text(text = sub, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
        }
    }
}

@Composable
private fun RssiSparkline(
    values: List<Int>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    Canvas(modifier = modifier) {
        val minV = -100f
        val maxV = -35f
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val path = Path()
        val fillPath = Path()

        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = ((v.toFloat() - minV) / (maxV - minV)).coerceIn(0f, 1f)
            val y = size.height * (1f - norm)
            if (idx == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
            ),
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Latest point dot
        val lastNorm = ((values.last().toFloat() - minV) / (maxV - minV)).coerceIn(0f, 1f)
        drawCircle(
            color = palette.statusGood,
            radius = 4.dp.toPx(),
            center = Offset(size.width, size.height * (1f - lastNorm)),
        )
    }
}
