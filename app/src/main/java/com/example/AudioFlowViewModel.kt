package com.example

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppTab
import com.example.data.AudioChannel
import com.example.data.AudioFlowUiState
import com.example.data.BluetoothTelemetryManager
import com.example.data.EarbudsTelemetry
import com.example.data.NearbyBtDevice
import com.example.data.PathLossEnv
import com.example.data.PreferencesRepository
import com.example.data.RefreshInterval
import com.example.data.SoundBeaconEngine
import com.example.data.proximityBucket
import com.example.ui.theme.LucidThemeId
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AudioFlowViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application.applicationContext)
    val btManager = BluetoothTelemetryManager(application.applicationContext)
    private val soundEngine = SoundBeaconEngine(viewModelScope)

    private val _uiState = MutableStateFlow(AudioFlowUiState())
    val uiState: StateFlow<AudioFlowUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null
    private var uptimeJob: Job? = null
    private var connectedSinceMs: Long? = null
    private val rssiHistoryBuffer = ArrayDeque<Int>(24)

    init {
        btManager.attachListeners(
            onEventsChanged = { refreshTelemetry() },
            onHeadingChanged = { heading ->
                _uiState.update { it.copy(compassHeadingDeg = heading) }
            },
            onScanUpdated = { devices ->
                _uiState.update { state ->
                    state.copy(scannedDevices = devices)
                }
                refreshTelemetry(updateOutputs = false)
            },
            onGattBattery = { _, _ ->
                refreshTelemetry(updateOutputs = false)
            },
        )

        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
                restartAutoRefreshLoop(prefs.refreshInterval)
                refreshTelemetry(updateOutputs = false)
            }
        }

        startUptimeTicker()
        refreshTelemetry()
    }

    private fun startUptimeTicker() {
        uptimeJob?.cancel()
        uptimeJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val since = connectedSinceMs
                val uptime = if (since != null) ((System.currentTimeMillis() - since) / 1000L).coerceAtLeast(0L) else 0L
                _uiState.update { it.copy(uptimeSeconds = uptime) }
            }
        }
    }

    private fun restartAutoRefreshLoop(interval: RefreshInterval) {
        refreshJob?.cancel()
        if (interval.millis <= 0L) return
        refreshJob = viewModelScope.launch {
            while (isActive) {
                delay(interval.millis)
                refreshTelemetry()
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun onPermissionsResult() {
        refreshTelemetry()
        val perms = btManager.checkPermissions()
        if (perms.allRequiredGranted && btManager.bluetoothAdapter?.isEnabled == true) {
            _uiState.update { it.copy(statusBanner = "Bluetooth permissions granted") }
        }
    }

    fun refreshTelemetry(updateOutputs: Boolean = true) {
        val perms = btManager.checkPermissions()
        val adapter = btManager.bluetoothAdapter
        val isSupported = adapter != null
        val isEnabled = runCatching { adapter?.isEnabled == true }.getOrDefault(false)
        val prefs = _uiState.value.preferences

        val paired = if (isSupported && isEnabled && perms.btConnectGranted) {
            btManager.getPairedDevices(prefs.txPowerRefDbm, prefs.pathLossEnv.exponent)
        } else {
            emptyList()
        }

        val currentSelected = _uiState.value.selectedDeviceAddress
        val activeDevice: NearbyBtDevice? =
            paired.firstOrNull { it.address == currentSelected }
                ?: _uiState.value.scannedDevices.firstOrNull { it.address == currentSelected }
                ?: paired.firstOrNull { it.isConnected && it.isAudioDevice }
                ?: paired.firstOrNull { it.isConnected }
                ?: _uiState.value.scannedDevices.firstOrNull { it.isAudioDevice }

        val scannedMatch = activeDevice?.address?.let { addr ->
            _uiState.value.scannedDevices.firstOrNull { it.address == addr }
        }

        val effectiveRssi = scannedMatch?.rssi ?: activeDevice?.rssi
        val effectiveTx = scannedMatch?.txPower ?: activeDevice?.txPower
        val effectiveDist = scannedMatch?.distanceMeters ?: activeDevice?.distanceMeters
        val (proxLabel, proxRange) = proximityBucket(effectiveDist)

        if (effectiveRssi != null) {
            if (rssiHistoryBuffer.size >= 24) rssiHistoryBuffer.removeFirst()
            if (rssiHistoryBuffer.lastOrNull() != effectiveRssi) {
                rssiHistoryBuffer.addLast(effectiveRssi)
            }
        }

        val isConnected = activeDevice?.isConnected == true
        if (isConnected && connectedSinceMs == null) {
            connectedSinceMs = System.currentTimeMillis()
        } else if (!isConnected) {
            connectedSinceMs = null
        }

        val codec = if (isSupported && isEnabled) {
            btManager.readCodecTelemetry(activeDevice?.address)
        } else {
            BluetoothTelemetryManager.CodecSnapshot(null, null, null, null, "Bluetooth unavailable")
        }

        val overallBat = activeDevice?.batteryLevel
        val batNote = when {
            !isSupported -> "No Bluetooth radio detected on this device"
            !isEnabled -> "Enable Bluetooth to read earbud battery"
            !perms.btConnectGranted -> "Grant Nearby Devices permission"
            activeDevice == null -> "Pair or connect earbuds to read battery"
            overallBat != null -> "Reported via Bluetooth HFP/GATT (combined level)"
            else -> "Device did not expose standard battery level over Android API"
        }

        val outputs = if (updateOutputs) btManager.getAudioOutputs() else _uiState.value.audioOutputs
        val (volFrac, volStep, volMax) = btManager.readMasterVolume()

        val telemetry = EarbudsTelemetry(
            isBtSupported = isSupported,
            isBtEnabled = isEnabled,
            isConnected = isConnected,
            deviceName = activeDevice?.name,
            macAddress = if (perms.btConnectGranted) activeDevice?.address else null,
            batteryOverall = overallBat,
            leftBattery = null, // Standard Android API exposes combined HFP/GATT level only
            rightBattery = null,
            caseBattery = null,
            batterySourceNote = batNote,
            rssi = effectiveRssi,
            txPower = effectiveTx,
            distanceMeters = effectiveDist,
            proximityLabel = proxLabel,
            proximityRange = proxRange,
            frequencyText = if (isEnabled) "2.4 GHz ISM" else "Standby",
            codecName = codec.codecName,
            sampleRateHz = codec.sampleRateHz,
            bitsPerSample = codec.bitsPerSample,
            channelMode = codec.channelMode,
            codecNote = codec.note,
            connectedSinceMs = connectedSinceMs,
            rssiHistory = rssiHistoryBuffer.toList(),
        )

        _uiState.update {
            it.copy(
                permissions = perms,
                telemetry = telemetry,
                pairedDevices = paired,
                selectedDeviceAddress = activeDevice?.address,
                audioOutputs = outputs,
                masterVolume = volFrac,
                masterVolumeStep = volStep,
                masterVolumeMax = volMax,
                lastRefreshMs = System.currentTimeMillis(),
            )
        }
    }

    fun selectDevice(address: String) {
        rssiHistoryBuffer.clear()
        _uiState.update {
            it.copy(
                selectedDeviceAddress = address,
                statusBanner = "Tracking device on radar",
            )
        }
        btManager.tryReadGattBattery(address)
        refreshTelemetry()
    }

    fun toggleBleScan() {
        val state = _uiState.value
        if (state.isScanning) {
            btManager.stopBleScan()
            _uiState.update { it.copy(isScanning = false, statusBanner = "Radar scan stopped") }
            return
        }
        if (!state.telemetry.isBtSupported) {
            _uiState.update { it.copy(statusBanner = "Bluetooth hardware unavailable on this device") }
            return
        }
        if (!state.telemetry.isBtEnabled) {
            _uiState.update { it.copy(statusBanner = "Turn on Bluetooth to start scanning") }
            return
        }
        if (!state.permissions.allRequiredGranted) {
            _uiState.update { it.copy(statusBanner = "Grant Bluetooth permissions to scan") }
            return
        }
        val started = btManager.startBleScan(
            txPowerRef = state.preferences.txPowerRefDbm,
            pathLossExponent = state.preferences.pathLossEnv.exponent,
        )
        _uiState.update {
            it.copy(
                isScanning = started,
                statusBanner = if (started) "Scanning 2.4 GHz BLE devices..." else "Unable to start BLE scan",
            )
        }
    }

    fun clearScanResults() {
        btManager.clearDiscoveredDevices()
        rssiHistoryBuffer.clear()
        _uiState.update { it.copy(scannedDevices = emptyList()) }
        refreshTelemetry()
    }

    fun toggleFindEarbuds(channel: AudioChannel = _uiState.value.findingChannel) {
        val state = _uiState.value
        if (state.isFindingEarbuds && state.findingChannel == channel) {
            soundEngine.stopAll()
            _uiState.update { it.copy(isFindingEarbuds = false, statusBanner = "Ping stopped") }
        } else {
            _uiState.update {
                it.copy(
                    isFindingEarbuds = true,
                    isPlayingTestTone = false,
                    findingChannel = channel,
                    statusBanner = "Playing locate ping (${channel.label})",
                )
            }
            soundEngine.startFindPing(channel) {
                _uiState.update { it.copy(isFindingEarbuds = false) }
            }
        }
    }

    fun setFindingChannel(channel: AudioChannel) {
        val wasRunning = _uiState.value.isFindingEarbuds
        _uiState.update { it.copy(findingChannel = channel) }
        if (wasRunning) {
            toggleFindEarbuds(channel)
        }
    }

    fun playHearingTestTone(frequencyHz: Float, channel: AudioChannel) {
        val prefs = _uiState.value.preferences
        _uiState.update {
            it.copy(
                isPlayingTestTone = true,
                isFindingEarbuds = false,
                activeTestToneHz = frequencyHz,
                activeTestChannel = channel,
                statusBanner = "Playing ${frequencyHz.toInt()} Hz tone (${channel.label})",
            )
        }
        soundEngine.playTestTone(
            frequencyHz = frequencyHz,
            channel = channel,
            leftBalance = prefs.leftBalance,
            rightBalance = prefs.rightBalance,
        ) {
            _uiState.update { it.copy(isPlayingTestTone = false) }
        }
    }

    fun stopAudioPlayback() {
        soundEngine.stopAll()
        _uiState.update { it.copy(isFindingEarbuds = false, isPlayingTestTone = false) }
    }

    fun setMasterVolume(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        btManager.setMasterVolumeFraction(clamped)
        val (volFrac, volStep, volMax) = btManager.readMasterVolume()
        _uiState.update {
            it.copy(
                masterVolume = volFrac,
                masterVolumeStep = volStep,
                masterVolumeMax = volMax,
            )
        }
    }

    fun stepMasterVolume(delta: Int) {
        val state = _uiState.value
        val nextStep = (state.masterVolumeStep + delta).coerceIn(0, state.masterVolumeMax)
        setMasterVolume(nextStep.toFloat() / state.masterVolumeMax.toFloat())
    }

    fun setLeftBalance(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        val prefs = _uiState.value.preferences
        val newRight = if (prefs.linkedBalance) clamped else prefs.rightBalance
        _uiState.update {
            it.copy(preferences = it.preferences.copy(leftBalance = clamped, rightBalance = newRight))
        }
        viewModelScope.launch { prefsRepo.setBalance(clamped, newRight) }
    }

    fun setRightBalance(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        val prefs = _uiState.value.preferences
        val newLeft = if (prefs.linkedBalance) clamped else prefs.leftBalance
        _uiState.update {
            it.copy(preferences = it.preferences.copy(leftBalance = newLeft, rightBalance = clamped))
        }
        viewModelScope.launch { prefsRepo.setBalance(newLeft, clamped) }
    }

    fun resetBalanceCenter() {
        _uiState.update {
            it.copy(preferences = it.preferences.copy(leftBalance = 0.85f, rightBalance = 0.85f))
        }
        viewModelScope.launch { prefsRepo.setBalance(0.85f, 0.85f) }
    }

    fun setLinkedBalance(linked: Boolean) {
        viewModelScope.launch { prefsRepo.setLinkedBalance(linked) }
    }

    fun setTheme(themeId: LucidThemeId) {
        _uiState.update { it.copy(preferences = it.preferences.copy(themeId = themeId)) }
        viewModelScope.launch { prefsRepo.setTheme(themeId) }
    }

    fun cycleTheme() {
        val all = LucidThemeId.entries
        val curIdx = all.indexOf(_uiState.value.preferences.themeId)
        val next = all[(curIdx + 1) % all.size]
        setTheme(next)
        _uiState.update { it.copy(statusBanner = "Theme: ${next.displayName}") }
    }

    fun setRefreshInterval(interval: RefreshInterval) {
        viewModelScope.launch { prefsRepo.setRefreshInterval(interval) }
    }

    fun setPathLossEnv(env: PathLossEnv) {
        viewModelScope.launch { prefsRepo.setPathLossEnv(env) }
    }

    fun setTxPowerRef(txPowerDbm: Int) {
        viewModelScope.launch { prefsRepo.setTxPowerRef(txPowerDbm) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setHapticsEnabled(enabled) }
    }

    fun setBatteryAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBatteryAlertsEnabled(enabled) }
    }

    fun setLowBatteryThreshold(threshold: Int) {
        viewModelScope.launch { prefsRepo.setLowBatteryThreshold(threshold) }
    }

    fun setConnectionAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setConnectionAlertsEnabled(enabled) }
    }

    fun setDeviceSearchQuery(query: String) {
        _uiState.update { it.copy(deviceSearchQuery = query) }
    }

    fun toggleSortBySignal() {
        _uiState.update { it.copy(sortBySignal = !it.sortBySignal) }
    }

    fun resetSettings() {
        viewModelScope.launch {
            prefsRepo.resetAll()
            _uiState.update { it.copy(statusBanner = "Preferences restored to defaults") }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun openBluetoothSettings() {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { getApplication<Application>().startActivity(intent) }
    }

    fun openAppSettings() {
        val app = getApplication<Application>()
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", app.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { app.startActivity(intent) }
    }

    fun buildEnableBluetoothIntent(): Intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)

    override fun onCleared() {
        soundEngine.stopAll()
        btManager.detach()
        super.onCleared()
    }
}
