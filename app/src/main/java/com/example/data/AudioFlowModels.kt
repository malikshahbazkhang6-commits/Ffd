package com.example.data

import com.example.ui.theme.LucidThemeId
import kotlin.math.pow

enum class AppTab(val label: String) {
    HOME("Home"),
    RADAR("Radar"),
    CONTROLS("Controls"),
    DEVICES("Devices"),
    SETTINGS("Settings"),
}

enum class AudioChannel(val label: String, val shortLabel: String) {
    LEFT("Left", "L"),
    BOTH("Both", "L+R"),
    RIGHT("Right", "R"),
}

enum class PubgTestCue(
    val title: String,
    val sourceLabel: String,
    val sourceChannel: AudioChannel,
) {
    FOOTSTEPS_LEFT("Footsteps", "Left", AudioChannel.LEFT),
    GUNSHOT_RIGHT("Gunshot", "Right", AudioChannel.RIGHT),
    VEHICLE_SWEEP("Vehicle L→R", "Pan", AudioChannel.BOTH),
    GRENADE_RIGHT("Grenade Ping", "Right", AudioChannel.RIGHT),
}

enum class PathLossEnv(val label: String, val exponent: Double, val description: String) {
    OPEN_SPACE("Open", 1.9, "Clear line of sight"),
    INDOOR("Indoor", 2.2, "Typical home or office"),
    OBSTRUCTED("Walls", 2.8, "Thick walls or clutter"),
}

enum class RefreshInterval(val label: String, val millis: Long) {
    SEC_2("Every 2s", 2000L),
    SEC_5("Every 5s", 5000L),
    SEC_10("Every 10s", 10000L),
    MANUAL("Manual", 0L),
}

enum class CaseLidState(val label: String) {
    OPEN("Open"),
    CLOSED("Closed"),
    UNKNOWN("No lid sensor"),
}

data class ParsedBudsTelemetry(
    val leftBattery: Int? = null,
    val rightBattery: Int? = null,
    val caseBattery: Int? = null,
    val leftCharging: Boolean = false,
    val rightCharging: Boolean = false,
    val caseCharging: Boolean = false,
    val leftOnline: Boolean? = null,
    val rightOnline: Boolean? = null,
    val caseOnline: Boolean? = null,
    val caseLidState: CaseLidState = CaseLidState.UNKNOWN,
    val protocolLabel: String? = null,
    val lastUpdatedMs: Long = 0L,
)

data class NearbyBtDevice(
    val address: String,
    val name: String,
    val rssi: Int?,
    val smoothedRssi: Float?,
    val txPower: Int?,
    val distanceMeters: Float?,
    val isBonded: Boolean,
    val isConnected: Boolean,
    val isAudioDevice: Boolean,
    val batteryLevel: Int?,
    val budsTelemetry: ParsedBudsTelemetry? = null,
    val bearingOffsetDeg: Float,
    val lastSeenMs: Long,
)

data class AudioOutputInfo(
    val id: Int,
    val productName: String,
    val typeLabel: String,
    val sampleRates: List<Int>,
    val encodings: List<String>,
    val channelCounts: List<Int>,
    val isBluetooth: Boolean,
)

data class EarbudsTelemetry(
    val isBtSupported: Boolean = true,
    val isBtEnabled: Boolean = false,
    val isConnected: Boolean = false,
    val deviceName: String? = null,
    val macAddress: String? = null,
    val batteryOverall: Int? = null,
    val leftBattery: Int? = null,
    val rightBattery: Int? = null,
    val caseBattery: Int? = null,
    val leftCharging: Boolean = false,
    val rightCharging: Boolean = false,
    val caseCharging: Boolean = false,
    val leftActive: Boolean = false,
    val rightActive: Boolean = false,
    val caseActive: Boolean = false,
    val caseLidState: CaseLidState = CaseLidState.UNKNOWN,
    val batteryProtocol: String? = null,
    val batterySourceNote: String = "Connect earbuds to read battery",
    val rssi: Int? = null,
    val txPower: Int? = null,
    val distanceMeters: Float? = null,
    val caseDistanceMeters: Float? = null,
    val caseRssi: Int? = null,
    val proximityLabel: String = "No Signal",
    val proximityRange: String = "Awaiting device",
    val lockedBearingDeg: Float? = null,
    val hasDirectionalLock: Boolean = false,
    val headingSamplesCount: Int = 0,
    val relativeDirectionText: String = "Sweep phone to locate",
    val frequencyText: String = "2.4 GHz ISM",
    val codecName: String? = null,
    val sampleRateHz: Int? = null,
    val bitsPerSample: Int? = null,
    val channelMode: String? = null,
    val codecNote: String = "Standard A2DP / AudioManager",
    val connectedSinceMs: Long? = null,
    val rssiHistory: List<Int> = emptyList(),
)

data class AudioFlowPreferences(
    val themeId: LucidThemeId = LucidThemeId.LIQUID_CYAN,
    val refreshInterval: RefreshInterval = RefreshInterval.SEC_5,
    val pathLossEnv: PathLossEnv = PathLossEnv.INDOOR,
    val txPowerRefDbm: Int = -59,
    val hapticsEnabled: Boolean = true,
    val batteryAlertsEnabled: Boolean = true,
    val lowBatteryThreshold: Int = 20,
    val connectionAlertsEnabled: Boolean = true,
    val leftBalance: Float = 0.85f,
    val rightBalance: Float = 0.85f,
    val linkedBalance: Boolean = false,
    val stereoReverseEnabled: Boolean = false,
)

data class PermissionStatus(
    val btConnectGranted: Boolean = false,
    val btScanGranted: Boolean = false,
    val locationGranted: Boolean = true,
) {
    val allRequiredGranted: Boolean
        get() = btConnectGranted && btScanGranted && locationGranted
}

data class AudioFlowUiState(
    val currentTab: AppTab = AppTab.HOME,
    val preferences: AudioFlowPreferences = AudioFlowPreferences(),
    val permissions: PermissionStatus = PermissionStatus(),
    val telemetry: EarbudsTelemetry = EarbudsTelemetry(),
    val pairedDevices: List<NearbyBtDevice> = emptyList(),
    val scannedDevices: List<NearbyBtDevice> = emptyList(),
    val selectedDeviceAddress: String? = null,
    val audioOutputs: List<AudioOutputInfo> = emptyList(),
    val isScanning: Boolean = false,
    val isFindingEarbuds: Boolean = false,
    val findingChannel: AudioChannel = AudioChannel.BOTH,
    val isPlayingTestTone: Boolean = false,
    val activeTestToneHz: Float = 1000f,
    val activeTestChannel: AudioChannel = AudioChannel.BOTH,
    val isPlayingPubgTest: Boolean = false,
    val activePubgCue: PubgTestCue? = null,
    val lastActualOutputChannel: AudioChannel? = null,
    val masterVolume: Float = 0.5f,
    val masterVolumeStep: Int = 7,
    val masterVolumeMax: Int = 15,
    val compassHeadingDeg: Float = 0f,
    val uptimeSeconds: Long = 0L,
    val lastRefreshMs: Long = 0L,
    val statusBanner: String? = null,
    val deviceSearchQuery: String = "",
    val sortBySignal: Boolean = true,
)

fun estimateDistanceMeters(rssi: Float, txPowerDbm: Int, pathLossExponent: Double): Float {
    val ratio = (txPowerDbm - rssi) / (10.0 * pathLossExponent)
    return 10.0.pow(ratio).toFloat().coerceIn(0.3f, 30.0f)
}

fun proximityBucket(distanceMeters: Float?): Pair<String, String> = when {
    distanceMeters == null -> "No Signal" to "Awaiting scan"
    distanceMeters <= 1.2f -> "Immediate" to "0–1 m"
    distanceMeters <= 5.0f -> "Near" to "1–5 m"
    distanceMeters <= 12.0f -> "Medium" to "5–12 m"
    else -> "Far" to ">12 m"
}

fun signalQualityLabel(rssi: Int?): String = when {
    rssi == null -> "No Signal"
    rssi >= -55 -> "Excellent"
    rssi >= -67 -> "Strong"
    rssi >= -78 -> "Good"
    rssi >= -88 -> "Weak"
    else -> "Very Weak"
}

fun deterministicBearingDegrees(address: String): Float {
    val hash = address.fold(17) { acc, c -> acc * 31 + c.code }
    return ((hash % 360) + 360) % 360f
}

fun formatUptime(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) {
        "%02d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}
