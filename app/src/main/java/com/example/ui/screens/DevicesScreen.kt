package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AudioFlowUiState
import com.example.data.NearbyBtDevice
import com.example.ui.components.LucidGlassCard
import com.example.ui.components.LucidSectionHeader
import com.example.ui.components.LucidSignalBars
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidTheme
import com.example.ui.theme.OutfitFamily

@Composable
fun DevicesScreen(
    state: AudioFlowUiState,
    onSearchChange: (String) -> Unit,
    onToggleSort: () -> Unit,
    onToggleScan: () -> Unit,
    onRefresh: () -> Unit,
    onSelectDevice: (String) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenBtSettings: () -> Unit,
    onEnableBluetooth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val q = state.deviceSearchQuery.trim().lowercase()

    val pairedFiltered = state.pairedDevices
        .filter { q.isEmpty() || it.name.lowercase().contains(q) || it.address.lowercase().contains(q) }

    val scannedFiltered = state.scannedDevices
        .filter { q.isEmpty() || it.name.lowercase().contains(q) || it.address.lowercase().contains(q) }
        .let { list ->
            if (state.sortBySignal) list.sortedByDescending { it.rssi ?: -120 }
            else list.sortedBy { it.name.lowercase() }
        }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bluetooth Devices",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "Paired earbuds & live 2.4 GHz BLE scanner",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("devices_refresh_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh devices", tint = palette.accentPrimary)
                }
            }
        }

        // Action Bar (Scan + System BT Settings)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        when {
                            !state.permissions.allRequiredGranted -> onRequestPermissions()
                            state.telemetry.isBtSupported && !state.telemetry.isBtEnabled -> onEnableBluetooth()
                            else -> onToggleScan()
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("devices_scan_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isScanning) palette.statusAlert else palette.accentPrimary,
                        contentColor = Color(0xFF04101D),
                    ),
                ) {
                    Icon(
                        imageVector = if (state.isScanning) Icons.Rounded.StopCircle else Icons.Rounded.BluetoothSearching,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            !state.permissions.allRequiredGranted -> "Grant Access"
                            !state.telemetry.isBtEnabled && state.telemetry.isBtSupported -> "Enable BT"
                            state.isScanning -> "Stop Scan"
                            else -> "Scan Devices"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(
                    onClick = onOpenBtSettings,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("devices_bt_settings_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pair / Menu")
                }
            }
        }

        // Search & Sort bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = state.deviceSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search name or MAC...", color = palette.textMuted, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accentPrimary) },
                    trailingIcon = if (state.deviceSearchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = palette.textMuted)
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accentPrimary,
                        unfocusedBorderColor = palette.glassBorderMid,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedContainerColor = palette.glassFillBottom,
                        unfocusedContainerColor = palette.glassFillBottom,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("device_search_input"),
                )
                IconButton(
                    onClick = onToggleSort,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.glassFillTop)
                        .border(1.dp, palette.glassBorderMid, RoundedCornerShape(14.dp))
                        .testTag("device_sort_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = if (state.sortBySignal) "Sorted by signal" else "Sorted by name",
                        tint = if (state.sortBySignal) palette.accentPrimary else palette.textSecondary,
                    )
                }
            }
        }

        // Paired Devices Section
        item {
            LucidSectionHeader(
                painter = painterResource(id = R.drawable.ic_earbuds_pro),
                title = "Paired Devices (${pairedFiltered.size})",
                accentColor = palette.statusGood,
            )
        }
        if (pairedFiltered.isEmpty()) {
            item {
                LucidGlassCard(contentPadding = 16.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    !state.telemetry.isBtSupported -> "No Bluetooth radio on this device"
                                    !state.permissions.btConnectGranted -> "Permission required to list paired devices"
                                    !state.telemetry.isBtEnabled -> "Bluetooth is currently turned off"
                                    else -> "No paired earbuds found"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = "Tap Pair / Menu to connect earbuds in Android Bluetooth settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted,
                            )
                        }
                    }
                }
            }
        } else {
            items(pairedFiltered, key = { "paired_${it.address}" }) { dev ->
                DeviceRowCard(
                    device = dev,
                    isSelected = dev.address == state.selectedDeviceAddress,
                    onClick = { onSelectDevice(dev.address) },
                )
            }
        }

        // Nearby BLE Scan Results Section
        item {
            Spacer(modifier = Modifier.height(4.dp))
            LucidSectionHeader(
                icon = Icons.Rounded.Radar,
                title = "Nearby BLE Signals (${scannedFiltered.size})",
                accentColor = palette.accentPrimary,
                trailing = {
                    if (state.isScanning) {
                        Text("Scanning…", style = MaterialTheme.typography.labelSmall, color = palette.accentPrimary)
                    }
                },
            )
        }
        if (scannedFiltered.isEmpty()) {
            item {
                LucidGlassCard(contentPadding = 16.dp) {
                    Text(
                        text = if (state.isScanning) "Listening for 2.4 GHz Bluetooth Low Energy advertisements…"
                        else "Tap Scan Devices to detect nearby earbuds, cases, and BLE beacons with live RSSI distance.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                    )
                }
            }
        } else {
            items(scannedFiltered, key = { "scan_${it.address}" }) { dev ->
                DeviceRowCard(
                    device = dev,
                    isSelected = dev.address == state.selectedDeviceAddress,
                    onClick = { onSelectDevice(dev.address) },
                )
            }
        }
    }
}

@Composable
private fun DeviceRowCard(
    device: NearbyBtDevice,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LucidTheme.palette
    val iconColor = when {
        device.isConnected -> palette.statusGood
        device.isAudioDevice -> palette.accentPrimary
        else -> palette.accentSecondary
    }
    LucidGlassCard(
        accentGlow = if (isSelected) palette.accentPrimary else null,
        contentPadding = 13.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconColor.copy(alpha = 0.18f))
                    .border(1.dp, iconColor.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (device.isAudioDevice) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_earbuds_pro),
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.DevicesOther,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected device",
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = device.address,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = palette.textMuted,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = when {
                            device.isConnected -> "Connected"
                            device.isBonded -> "Paired"
                            else -> "Nearby"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (device.isConnected) palette.statusGood else palette.textSecondary,
                    )
                    device.batteryLevel?.let {
                        Text(
                            text = "Battery $it%",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentPrimary,
                        )
                    }
                    device.distanceMeters?.let {
                        Text(
                            text = "%.1f m".format(it),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentSecondary,
                        )
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.width(58.dp),
            ) {
                LucidSignalBars(rssi = device.rssi, barCount = 5, height = 20.dp)
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = device.rssi?.let { "${it}dBm" } ?: "--",
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                )
            }
        }
    }
}
