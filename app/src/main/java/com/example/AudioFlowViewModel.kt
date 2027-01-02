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
import com.example.data.CaseLidState
import com.example.data.EarbudsTelemetry
import com.example.data.NearbyBtDevice
import com.example.data.PathLossEnv
import com.example.data.PreferencesRepository
import com.example.data.PubgTestCue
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
    // Real signal-strength-by-compass-heading buckets (12 x 30° sectors) for directional sweep lock
    private val headingRssiBuckets = HashMap<Int, Float>()
    private var latestCompassHeadingDeg: Float = 0f
    private var initialAnchorHeadingDeg: Float? = null
    private var autoScanAttempted = false

    init {
        btManager.attachListeners(
            onEventsChanged = { refreshTelemetry() },
            onHeadingChanged = { heading ->
                latestCompassHeadingDeg = heading
                _uiState.update { it.copy(compassHeadingDeg = heading) }
                refreshDirectionEstimate()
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

        // Only track the actively connected device (or explicitly user-selected paired/tracked device)
        val currentSelected = _uiState.value.selectedDeviceAddress
        val activeDevice: NearbyBtDevice? =
            paired.firstOrNull { it.address == currentSelected }
                ?: paired.firstOrNull { it.isConnected && it.isAudioDevice }
                ?: paired.firstOrNull { it.isConnected }
                ?: _uiState.value.scannedDevices.firstOrNull { it.address == currentSelected }

        // Auto-start live BLE + Classic RSSI scanning when permissions & BT radio are ready
        if (isSupported && isEnabled && perms.allRequiredGranted && !autoScanAttempted && !_uiState.value.isScanning) {
            autoScanAttempted = true
            val started = btManager.startBleScan(prefs.txPowerRefDbm, prefs.pathLossEnv.exponent)
            btManager.startClassicDiscovery()
            if (started) _uiState.update { it.copy(isScanning = true) }
        }

        // Smart match scanned BLE packet to active Classic BT device (exact MAC -> matching name -> parsed buds frame!)
        val activeNameLower = activeDevice?.name?.trim()?.lowercase()
        val scannedMatch = activeDevice?.let { dev ->
            val list = _uiState.value.scannedDevices
            list.firstOrNull { it.address == dev.address }
                ?: activeNameLower?.takeIf { it.length >= 3 }?.let { n ->
                    list.firstOrNull { it.name.lowercase().contains(n) || n.contains(it.name.lowercase()) }
                }
                ?: list.firstOrNull { it.budsTelemetry != null }
        }

        val buds = scannedMatch?.budsTelemetry ?: activeDevice?.budsTelemetry

        val effectiveRssi = scannedMatch?.rssi ?: activeDevice?.rssi
        val effectiveTx = scannedMatch?.txPower ?: activeDevice?.txPower
        val effectiveDist = scannedMatch?.distanceMeters ?: activeDevice?.distanceMeters
        val (proxLabel, proxRange) = proximityBucket(effectiveDist)

        if (effectiveRssi != null) {
            if (rssiHistoryBuffer.size >= 24) rssiHistoryBuffer.removeFirst()
            if (rssiHistoryBuffer.lastOrNull() != effectiveRssi) {
                rssiHistoryBuffer.addLast(effectiveRssi)
            }
            // Record real RSSI in the current 30° phone-pointing compass sector
            val sector = ((((latestCompassHeadingDeg % 360f) + 360f) % 360f) / 30f).toInt().coerceIn(0, 11)
            val prevSector = headingRssiBuckets[sector]
            headingRssiBuckets[sector] = if (prevSector == null) {
                effectiveRssi.toFloat()
            } else {
                prevSector * 0.60f + effectiveRssi * 0.40f
            }
        }

        val isConnected = activeDevice?.isConnected == true
        if (isConnected && initialAnchorHeadingDeg == null) {
            // Capture one fixed world compass anchor so rotating the phone smoothly moves the radar icon!
            initialAnchorHeadingDeg = latestCompassHeadingDeg
        } else if (!isConnected) {
            initialAnchorHeadingDeg = null
        }

        val (lockedBearing, hasLock, relDirText) = computeDirectionLock(effectiveRssi != null, isConnected)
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

        // STRICT SEPARATION: never mirror batteryOverall into leftBattery / rightBattery / caseBattery!
        val overallBat = activeDevice?.batteryLevel
        val leftBat = buds?.leftBattery
        val rightBat = buds?.rightBattery
        val caseBat = buds?.caseBattery
        // Connected earbuds are ON (active) unless a BLE packet explicitly reports that specific bud offline!
        val leftActive = buds?.leftOnline ?: isConnected
        val rightActive = buds?.rightOnline ?: isConnected
        val caseActive = buds?.caseOnline ?: (caseBat != null)
        val lidState = buds?.caseLidState ?: CaseLidState.UNKNOWN

        val batNote = when {
            !isSupported -> "No Bluetooth radio detected on this device"
            !isEnabled -> "Bluetooth is OFF — turn on to connect earbuds"
            !perms.btConnectGranted -> "Grant Nearby Devices permission"
            activeDevice == null -> "Connect Bluetooth earbuds to show real battery & radar"
            leftBat != null || rightBat != null || caseBat != null ->
                "Separate cells via ${buds?.protocolLabel ?: "BLE telemetry"} • Lid: ${lidState.label}"
            overallBat != null ->
                "Connected • Combined headset $overallBat% (L/R/Case levels not broadcast by this model)"
            else ->
                "Connected • Waiting for battery broadcast from earbuds"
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
            leftBattery = leftBat,
            rightBattery = rightBat,
            caseBattery = caseBat,
            leftCharging = buds?.leftCharging == true,
            rightCharging = buds?.rightCharging == true,
            caseCharging = buds?.caseCharging == true,
            leftActive = leftActive,
            rightActive = rightActive,
            caseActive = caseActive,
            caseLidState = lidState,
            batteryProtocol = buds?.protocolLabel,
            batterySourceNote = batNote,
            rssi = effectiveRssi,
            txPower = effectiveTx,
            distanceMeters = effectiveDist,
            caseDistanceMeters = if (caseActive) effectiveDist else null,
            caseRssi = if (caseActive) effectiveRssi else null,
            proximityLabel = proxLabel,
            proximityRange = proxRange,
            lockedBearingDeg = lockedBearing,
            hasDirectionalLock = hasLock,
            headingSamplesCount = headingRssiBuckets.size,
            relativeDirectionText = relDirText,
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
        headingRssiBuckets.clear()
        _uiState.update {
            it.copy(
                selectedDeviceAddress = address,
                statusBanner = "Tracking selected Bluetooth device",
            )
        }
        btManager.tryReadGattBattery(address)
        refreshTelemetry()
    }

    private fun computeDirectionLock(hasSignal: Boolean, isConnected: Boolean): Triple<Float?, Boolean, String> {
        if (hasSignal && headingRssiBuckets.isNotEmpty()) {
            val bestEntry = headingRssiBuckets.maxByOrNull { it.value }
            if (bestEntry != null) {
                val bestHeadingDeg = (bestEntry.key * 30f + 15f) % 360f
                val rel = ((bestHeadingDeg - latestCompassHeadingDeg + 540f) % 360f) - 180f
                val dirText = if (headingRssiBuckets.size < 2) {
                    "Rotate phone to lock peak"
                } else {
                    when {
                        rel in -22f..22f -> "▲ Straight Ahead"
                        rel in 22f..68f -> "↗ Ahead Right (${rel.toInt()}°)"
                        rel in 68f..115f -> "→ Turn Right (${rel.toInt()}°)"
                        rel in -68f..-22f -> "↖ Ahead Left (${(-rel).toInt()}°)"
                        rel in -115f..-68f -> "← Turn Left (${(-rel).toInt()}°)"
                        else -> "↓ Behind You"
                    }
                }
                return Triple(bestHeadingDeg, headingRssiBuckets.size >= 2, dirText)
            }
        }
        // Keep fixed world anchor when connected so turning phone always swings the radar live!
        val anchor = initialAnchorHeadingDeg
        if (isConnected && anchor != null) {
            return Triple(anchor, false, "Scanning live RSSI…")
        }
        return Triple(null, false, "No signal yet")
    }

    private fun refreshDirectionEstimate() {
        val current = _uiState.value.telemetry
        if (!current.isConnected && current.rssi == null) return
        val (lockedBearing, hasLock, relDirText) = computeDirectionLock(current.rssi != null, current.isConnected)
        _uiState.update {
            it.copy(
                telemetry = it.telemetry.copy(
                    lockedBearingDeg = lockedBearing,
                    hasDirectionalLock = hasLock,
                    headingSamplesCount = headingRssiBuckets.size,
                    relativeDirectionText = relDirText,
                )
            )
        }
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
        btManager.startClassicDiscovery()
        _uiState.update {
            it.copy(
                isScanning = started,
                statusBanner = if (started) "Live BLE + Classic RSSI scan active" else "Unable to start BLE scan",
            )
        }
    }

    fun clearScanResults() {
        btManager.clearDiscoveredDevices()
        rssiHistoryBuffer.clear()
        headingRssiBuckets.clear()
        _uiState.update { it.copy(scannedDevices = emptyList()) }
        refreshTelemetry()
    }

    fun toggleFindEarbuds(channel: AudioChannel = _uiState.value.findingChannel) {
        val state = _uiState.value
        val reversed = state.preferences.stereoReverseEnabled
        val physicalCh = mapOutputChannel(channel, reversed)
        if (state.isFindingEarbuds && state.findingChannel == channel) {
            soundEngine.stopAll()
            _uiState.update {
                it.copy(
                    isFindingEarbuds = false,
                    lastActualOutputChannel = null,
                    statusBanner = "Ping stopped",
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    isFindingEarbuds = true,
                    isPlayingTestTone = false,
                    isPlayingPubgTest = false,
                    activePubgCue = null,
                    findingChannel = channel,
                    lastActualOutputChannel = physicalCh,
                    statusBanner = if (reversed && channel != AudioChannel.BOTH) {
                        "Playing locate ping (${channel.shortLabel} → ${physicalCh.shortLabel} reversed)"
                    } else {
                        "Playing locate ping (${channel.label})"
                    },
                )
            }
            soundEngine.startFindPing(channel, reverseStereo = reversed) {
                _uiState.update { it.copy(isFindingEarbuds = false, lastActualOutputChannel = null) }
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
        val reversed = prefs.stereoReverseEnabled
        val physicalCh = mapOutputChannel(channel, reversed)
        _uiState.update {
            it.copy(
                isPlayingTestTone = true,
                isFindingEarbuds = false,
                isPlayingPubgTest = false,
                activePubgCue = null,
                activeTestToneHz = frequencyHz,
                activeTestChannel = channel,
                lastActualOutputChannel = physicalCh,
                statusBanner = if (reversed && channel != AudioChannel.BOTH) {
                    "Playing ${frequencyHz.toInt()} Hz (Source ${channel.shortLabel} → Output ${physicalCh.shortLabel})"
                } else {
                    "Playing ${frequencyHz.toInt()} Hz tone (${channel.label})"
                },
            )
        }
        soundEngine.playTestTone(
            frequencyHz = frequencyHz,
            channel = channel,
            leftBalance = prefs.leftBalance,
            rightBalance = prefs.rightBalance,
            reverseStereo = reversed,
        ) {
            _uiState.update { it.copy(isPlayingTestTone = false, lastActualOutputChannel = null) }
        }
    }

    fun togglePubgAudioTest() {
        val state = _uiState.value
        if (state.isPlayingPubgTest) {
            stopAudioPlayback()
            _uiState.update { it.copy(statusBanner = "PUBG spatial test stopped") }
            return
        }
        val prefs = state.preferences
        val reversed = prefs.stereoReverseEnabled
        _uiState.update {
            it.copy(
                isPlayingPubgTest = true,
                isPlayingTestTone = false,
                isFindingEarbuds = false,
                activePubgCue = PubgTestCue.FOOTSTEPS_LEFT,
                lastActualOutputChannel = mapOutputChannel(PubgTestCue.FOOTSTEPS_LEFT.sourceChannel, reversed),
                statusBanner = if (reversed) {
                    "PUBG test running with L ↔ R Reverse ON"
                } else {
                    "PUBG test running in Normal Stereo"
                },
            )
        }
        soundEngine.playPubgSpatialTest(
            leftBalance = prefs.leftBalance,
            rightBalance = prefs.rightBalance,
            reverseStereo = reversed,
            onCueChanged = { cue ->
                _uiState.update {
                    it.copy(
                        activePubgCue = cue,
                        lastActualOutputChannel = mapOutputChannel(cue.sourceChannel, reversed),
                    )
                }
            },
            onFinished = {
                _uiState.update {
                    it.copy(
                        isPlayingPubgTest = false,
                        activePubgCue = null,
                        lastActualOutputChannel = null,
                    )
                }
            },
        )
    }

    fun setStereoReverseEnabled(enabled: Boolean) {
        stopAudioPlayback()
        _uiState.update {
            it.copy(
                preferences = it.preferences.copy(stereoReverseEnabled = enabled),
                statusBanner = if (enabled) {
                    "Stereo Reverse ON (L ↔ R swapped for in-app audio)"
                } else {
                    "Normal Audio mode restored (L → L, R → R)"
                },
            )
        }
        viewModelScope.launch { prefsRepo.setStereoReverseEnabled(enabled) }
    }

    private fun mapOutputChannel(source: AudioChannel, reversed: Boolean): AudioChannel =
        if (!reversed) source else when (source) {
            AudioChannel.LEFT -> AudioChannel.RIGHT
            AudioChannel.RIGHT -> AudioChannel.LEFT
            AudioChannel.BOTH -> AudioChannel.BOTH
        }

    fun stopAudioPlayback() {
        soundEngine.stopAll()
        _uiState.update {
            it.copy(
                isFindingEarbuds = false,
                isPlayingTestTone = false,
                isPlayingPubgTest = false,
                activePubgCue = null,
                lastActualOutputChannel = null,
            )
        }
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

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { getApplication<Application>().startActivity(intent) }
    }

    fun buildEnableBluetoothIntent(): Intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)

    override fun onCleared() {
        soundEngine.stopAll()
        btManager.detach()
        super.onCleared()
    }
}
