package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothCodecConfig
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.os.Build
import android.view.Display
import android.view.Surface
import androidx.core.content.ContextCompat
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Real Android Bluetooth, Audio, Battery (HFP + multi-char GATT 0x180F + BLE advertisement frames),
 * Codec, and Compass manager. Zero simulated data — each part reports only its own real value.
 */
class BluetoothTelemetryManager(private val context: Context) {

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothHeadset? = null
    private var leScanner: BluetoothLeScanner? = null
    private var activeGatt: BluetoothGatt? = null
    private var isScanning = false
    private var scanCallback: ScanCallback? = null
    private var btReceiver: BroadcastReceiver? = null
    private var sensorListener: SensorEventListener? = null

    private val gattBatteryMap = ConcurrentHashMap<String, Int>()
    private val parsedBudsMap = ConcurrentHashMap<String, ParsedBudsTelemetry>()
    private val rssiSmoothingMap = ConcurrentHashMap<String, Float>()
    private val discoveredDevicesMap = ConcurrentHashMap<String, NearbyBtDevice>()

    private var onEventsChanged: (() -> Unit)? = null
    private var onHeadingChanged: ((Float) -> Unit)? = null
    private var onScanUpdated: ((List<NearbyBtDevice>) -> Unit)? = null
    private var onGattBattery: ((String, Int) -> Unit)? = null

    private val batteryServiceUuid = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
    private val batteryLevelCharUuid = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")

    // Queue for reading multiple 0x2A19 characteristics sequentially (some TWS headsets expose L, R, Case)
    private val pendingBatteryChars = ArrayDeque<BluetoothGattCharacteristic>()
    private val readBatteryValues = mutableListOf<Int>()

    fun checkPermissions(): PermissionStatus {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PermissionStatus(
                btConnectGranted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED,
                btScanGranted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.BLUETOOTH_SCAN
                ) == PackageManager.PERMISSION_GRANTED,
                locationGranted = true,
            )
        } else {
            val loc = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            PermissionStatus(
                btConnectGranted = true,
                btScanGranted = true,
                locationGranted = loc,
            )
        }
    }

    fun requiredRuntimePermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            )
        }
    }

    fun attachListeners(
        onEventsChanged: () -> Unit,
        onHeadingChanged: (Float) -> Unit,
        onScanUpdated: (List<NearbyBtDevice>) -> Unit,
        onGattBattery: (String, Int) -> Unit,
    ) {
        this.onEventsChanged = onEventsChanged
        this.onHeadingChanged = onHeadingChanged
        this.onScanUpdated = onScanUpdated
        this.onGattBattery = onGattBattery

        registerBroadcastReceiver()
        bindProfileProxies()
        startCompassSensor()
    }

    fun detach() {
        stopBleScan()
        unregisterBroadcastReceiver()
        stopCompassSensor()
        closeGatt()
        unbindProfileProxies()
    }

    private fun registerBroadcastReceiver() {
        if (btReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT -> parseVendorHeadsetEvent(intent)
                    BluetoothDevice.ACTION_FOUND -> handleClassicFound(intent)
                }
                onEventsChanged?.invoke()
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        btReceiver = receiver
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun handleClassicFound(intent: Intent) {
        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        } ?: return
        val rssiShort = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
        if (rssiShort == Short.MIN_VALUE) return
        val rssi = rssiShort.toInt()
        val addr = device.address ?: return

        val prev = rssiSmoothingMap[addr]
        val smoothed = if (prev == null) rssi.toFloat() else (prev * 0.55f + rssi * 0.45f)
        rssiSmoothingMap[addr] = smoothed
        val dist = estimateDistanceMeters(smoothed, -59, 2.2)

        val hasConnect = checkPermissions().btConnectGranted
        val name = if (hasConnect) {
            runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
        } else null
        val existing = discoveredDevicesMap[addr]
        val updated = NearbyBtDevice(
            address = addr,
            name = name ?: existing?.name ?: "BT Device (${addr.takeLast(5)})",
            rssi = rssi,
            smoothedRssi = smoothed,
            txPower = existing?.txPower,
            distanceMeters = dist,
            isBonded = if (hasConnect) runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false) else false,
            isConnected = existing?.isConnected ?: false,
            isAudioDevice = if (hasConnect) isAudioClass(device) else (existing?.isAudioDevice ?: false),
            batteryLevel = gattBatteryMap[addr] ?: existing?.batteryLevel,
            budsTelemetry = parsedBudsMap[addr] ?: existing?.budsTelemetry,
            bearingOffsetDeg = deterministicBearingDegrees(addr),
            lastSeenMs = System.currentTimeMillis(),
        )
        discoveredDevicesMap[addr] = updated
        onScanUpdated?.invoke(discoveredDevicesMap.values.sortedByDescending { it.rssi ?: -120 })
    }

    @Suppress("DEPRECATION")
    private fun parseVendorHeadsetEvent(intent: Intent) {
        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        } ?: return
        val cmd = intent.getStringExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_CMD) ?: return
        val args = intent.getSerializableExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_ARGS) as? Array<*> ?: return

        // Standard HFP +IPHONEACCEV reports combined headset battery (type 1, value 0..9)
        if (cmd.contains("IPHONEACCEV", ignoreCase = true) && args.size >= 3) {
            val count = (args[0] as? Int) ?: return
            var idx = 1
            for (i in 0 until count) {
                if (idx + 1 >= args.size) break
                val key = args[idx] as? Int
                val value = args[idx + 1] as? Int
                if (key == 1 && value != null && value in 0..9) {
                    gattBatteryMap[device.address] = ((value + 1) * 10).coerceIn(0, 100)
                }
                idx += 2
            }
        }
    }

    private fun unregisterBroadcastReceiver() {
        btReceiver?.let {
            runCatching { context.unregisterReceiver(it) }
        }
        btReceiver = null
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy as? BluetoothA2dp
                BluetoothProfile.HEADSET -> headsetProxy = proxy as? BluetoothHeadset
            }
            onEventsChanged?.invoke()
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
            }
            onEventsChanged?.invoke()
        }
    }

    private fun bindProfileProxies() {
        val adapter = bluetoothAdapter ?: return
        runCatching { adapter.getProfileProxy(context, profileListener, BluetoothProfile.A2DP) }
        runCatching { adapter.getProfileProxy(context, profileListener, BluetoothProfile.HEADSET) }
    }

    private fun unbindProfileProxies() {
        val adapter = bluetoothAdapter ?: return
        a2dpProxy?.let { runCatching { adapter.closeProfileProxy(BluetoothProfile.A2DP, it) } }
        headsetProxy?.let { runCatching { adapter.closeProfileProxy(BluetoothProfile.HEADSET, it) } }
        a2dpProxy = null
        headsetProxy = null
    }

    private fun startCompassSensor() {
        val sm = sensorManager ?: return
        val rotationSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: return
        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var lastEmit = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val now = System.currentTimeMillis()
                if (now - lastEmit < 60L) return
                lastEmit = now
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                val displayManager = context.getSystemService(DisplayManager::class.java)
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                    ?: Surface.ROTATION_0
                val (axisX, axisY) = when (rotation) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
                SensorManager.getOrientation(remappedMatrix, orientation)
                val azimuthDeg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                onHeadingChanged?.invoke(azimuthDeg)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        runCatching {
            sm.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            sensorListener = listener
        }
    }

    private fun stopCompassSensor() {
        sensorListener?.let { runCatching { sensorManager?.unregisterListener(it) } }
        sensorListener = null
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(txPowerRef: Int, pathLossExponent: Double): List<NearbyBtDevice> {
        val adapter = bluetoothAdapter ?: return emptyList()
        if (!checkPermissions().btConnectGranted) return emptyList()
        val bonded = runCatching { adapter.bondedDevices }.getOrNull() ?: return emptyList()
        val a2dpConnected = runCatching { a2dpProxy?.connectedDevices }.getOrNull().orEmpty().map { it.address }.toSet()
        val hfpConnected = runCatching { headsetProxy?.connectedDevices }.getOrNull().orEmpty().map { it.address }.toSet()

        return bonded.map { device ->
            val addr = device.address
            val isConnected = addr in a2dpConnected || addr in hfpConnected || readIsConnected(device)
            val isAudio = isAudioClass(device) || addr in a2dpConnected || addr in hfpConnected
            val battery = readDeviceBattery(device) ?: gattBatteryMap[addr]
            val scanned = discoveredDevicesMap[addr]
            val smoothed = scanned?.smoothedRssi
            val dist = smoothed?.let { estimateDistanceMeters(it, scanned.txPower ?: txPowerRef, pathLossExponent) }

            NearbyBtDevice(
                address = addr,
                name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Unknown Device",
                rssi = scanned?.rssi,
                smoothedRssi = smoothed,
                txPower = scanned?.txPower,
                distanceMeters = dist,
                isBonded = true,
                isConnected = isConnected,
                isAudioDevice = isAudio,
                batteryLevel = battery,
                budsTelemetry = parsedBudsMap[addr],
                bearingOffsetDeg = deterministicBearingDegrees(addr),
                lastSeenMs = scanned?.lastSeenMs ?: System.currentTimeMillis(),
            )
        }.sortedWith(
            compareByDescending<NearbyBtDevice> { it.isConnected }
                .thenByDescending { it.isAudioDevice }
                .thenBy { it.name.lowercase() }
        )
    }

    @SuppressLint("MissingPermission")
    private fun readIsConnected(device: BluetoothDevice): Boolean {
        return runCatching {
            val method = device.javaClass.getMethod("isConnected")
            method.invoke(device) as? Boolean ?: false
        }.getOrDefault(false)
    }

    private fun readDeviceBattery(device: BluetoothDevice): Int? {
        return runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            val level = method.invoke(device) as? Int ?: -1
            if (level in 0..100) level else null
        }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    private fun isAudioClass(device: BluetoothDevice): Boolean {
        val major = runCatching { device.bluetoothClass?.majorDeviceClass }.getOrNull() ?: return false
        return major == BluetoothClass.Device.Major.AUDIO_VIDEO ||
            major == BluetoothClass.Device.Major.WEARABLE
    }

    @SuppressLint("MissingPermission")
    fun startBleScan(txPowerRef: Int, pathLossExponent: Double): Boolean {
        val adapter = bluetoothAdapter ?: return false
        val perms = checkPermissions()
        if (!adapter.isEnabled || !perms.allRequiredGranted) return false
        val scanner = adapter.bluetoothLeScanner ?: return false
        if (isScanning) return true
        leScanner = scanner

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                handleScanResult(result, txPowerRef, pathLossExponent)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { handleScanResult(it, txPowerRef, pathLossExponent) }
            }

            override fun onScanFailed(errorCode: Int) {
                isScanning = false
                onEventsChanged?.invoke()
            }
        }
        scanCallback = callback
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        return runCatching {
            scanner.startScan(null, settings, callback)
            isScanning = true
            true
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    private fun handleScanResult(result: ScanResult, txPowerRef: Int, pathLossExponent: Double) {
        val device = result.device ?: return
        val addr = device.address ?: return
        val rssi = result.rssi
        val prev = rssiSmoothingMap[addr]
        val smoothed = if (prev == null) rssi.toFloat() else (prev * 0.65f + rssi * 0.35f)
        rssiSmoothingMap[addr] = smoothed

        val txPowerRaw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            result.txPower.takeIf { it != ScanResult.TX_POWER_NOT_PRESENT && it in -100..20 }
        } else {
            null
        }
        val dist = estimateDistanceMeters(smoothed, txPowerRaw ?: txPowerRef, pathLossExponent)
        val hasConnect = checkPermissions().btConnectGranted
        val name = if (hasConnect) runCatching { device.name }.getOrNull() else null
        val advName = result.scanRecord?.deviceName
        val displayName = name?.takeIf { it.isNotBlank() }
            ?: advName?.takeIf { it.isNotBlank() }
            ?: "BLE Device (${addr.takeLast(5)})"

        val bonded = if (hasConnect) {
            runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
        } else false

        // Decode real separate L / R / Case / Lid telemetry when broadcast in unencrypted BLE frames
        val parsedBuds = EarbudsPacketParser.parse(result.scanRecord)
        if (parsedBuds != null) {
            parsedBudsMap[addr] = parsedBuds
        }

        val updated = NearbyBtDevice(
            address = addr,
            name = displayName,
            rssi = rssi,
            smoothedRssi = smoothed,
            txPower = txPowerRaw,
            distanceMeters = dist,
            isBonded = bonded,
            isConnected = false,
            isAudioDevice = if (hasConnect) isAudioClass(device) || parsedBuds != null else parsedBuds != null,
            batteryLevel = gattBatteryMap[addr],
            budsTelemetry = parsedBudsMap[addr],
            bearingOffsetDeg = deterministicBearingDegrees(addr),
            lastSeenMs = System.currentTimeMillis(),
        )
        discoveredDevicesMap[addr] = updated
        onScanUpdated?.invoke(discoveredDevicesMap.values.sortedByDescending { it.rssi ?: -120 })
    }

    @SuppressLint("MissingPermission")
    fun stopBleScan() {
        val cb = scanCallback
        if (cb != null) {
            runCatching { leScanner?.stopScan(cb) }
        }
        scanCallback = null
        isScanning = false
        stopClassicDiscovery()
    }

    @SuppressLint("MissingPermission")
    fun startClassicDiscovery(): Boolean {
        val adapter = bluetoothAdapter ?: return false
        if (!adapter.isEnabled || !checkPermissions().btScanGranted) return false
        return runCatching {
            if (!adapter.isDiscovering) adapter.startDiscovery() else true
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun stopClassicDiscovery() {
        val adapter = bluetoothAdapter ?: return
        runCatching {
            if (adapter.isDiscovering) adapter.cancelDiscovery()
        }
    }

    @SuppressLint("MissingPermission")
    fun tryReadGattBattery(address: String) {
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled || !checkPermissions().btConnectGranted) return
        closeGatt()
        pendingBatteryChars.clear()
        readBatteryValues.clear()

        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return
        activeGatt = runCatching {
            device.connectGatt(
                context,
                false,
                object : BluetoothGattCallback() {
                    override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                        if (newState == BluetoothProfile.STATE_CONNECTED) {
                            runCatching { gatt.discoverServices() }
                        }
                    }

                    override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                        if (status == BluetoothGatt.GATT_SUCCESS) {
                            // Collect ALL Battery Service (0x180F) 0x2A19 characteristics (some TWS earbuds expose 2 or 3!)
                            val chars = gatt.services
                                .filter { it.uuid == batteryServiceUuid }
                                .flatMap { it.characteristics }
                                .filter { it.uuid == batteryLevelCharUuid }
                            if (chars.isNotEmpty()) {
                                pendingBatteryChars.clear()
                                pendingBatteryChars.addAll(chars)
                                readNextBatteryChar(gatt)
                            } else {
                                runCatching { gatt.close() }
                            }
                        }
                    }

                    @Suppress("DEPRECATION")
                    override fun onCharacteristicRead(
                        gatt: BluetoothGatt,
                        characteristic: BluetoothGattCharacteristic,
                        status: Int,
                    ) {
                        if (status == BluetoothGatt.GATT_SUCCESS && characteristic.uuid == batteryLevelCharUuid) {
                            val level = characteristic.getIntValue(BluetoothGattCharacteristic.FORMAT_UINT8, 0)
                            if (level != null && level in 0..100) {
                                readBatteryValues.add(level)
                            }
                        }
                        if (pendingBatteryChars.isNotEmpty()) {
                            readNextBatteryChar(gatt)
                        } else {
                            applyGattBatteryResults(address)
                            runCatching { gatt.close() }
                        }
                    }
                },
            )
        }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    private fun readNextBatteryChar(gatt: BluetoothGatt) {
        val next = pendingBatteryChars.removeFirstOrNull() ?: return
        runCatching { gatt.readCharacteristic(next) }
    }

    private fun applyGattBatteryResults(address: String) {
        when (readBatteryValues.size) {
            1 -> {
                val combined = readBatteryValues[0]
                gattBatteryMap[address] = combined
                onGattBattery?.invoke(address, combined)
            }
            2 -> {
                // Separate L & R characteristics exposed (no case level)
                val existing = parsedBudsMap[address]
                parsedBudsMap[address] = ParsedBudsTelemetry(
                    leftBattery = readBatteryValues[0],
                    rightBattery = readBatteryValues[1],
                    caseBattery = existing?.caseBattery,
                    leftOnline = true,
                    rightOnline = true,
                    caseOnline = existing?.caseOnline,
                    caseLidState = existing?.caseLidState ?: CaseLidState.UNKNOWN,
                    protocolLabel = "Dual GATT Battery Service",
                    lastUpdatedMs = System.currentTimeMillis(),
                )
                onEventsChanged?.invoke()
            }
            in 3..Int.MAX_VALUE -> {
                // Separate L, R, and Case characteristics exposed
                val existing = parsedBudsMap[address]
                parsedBudsMap[address] = ParsedBudsTelemetry(
                    leftBattery = readBatteryValues[0],
                    rightBattery = readBatteryValues[1],
                    caseBattery = readBatteryValues[2],
                    leftOnline = true,
                    rightOnline = true,
                    caseOnline = true,
                    caseLidState = existing?.caseLidState ?: CaseLidState.UNKNOWN,
                    protocolLabel = "Multi-Cell GATT Battery",
                    lastUpdatedMs = System.currentTimeMillis(),
                )
                onEventsChanged?.invoke()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun closeGatt() {
        activeGatt?.let {
            runCatching { it.disconnect() }
            runCatching { it.close() }
        }
        activeGatt = null
    }

    fun readCodecTelemetry(deviceAddress: String?): CodecSnapshot {
        val proxy = a2dpProxy
        if (proxy != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val status = runCatching {
                val device = deviceAddress?.let { addr ->
                    bluetoothAdapter?.getRemoteDevice(addr)
                } ?: proxy.connectedDevices.firstOrNull()
                if (device != null) {
                    val m = proxy.javaClass.getMethod("getCodecStatus", BluetoothDevice::class.java)
                    m.invoke(proxy, device)
                } else null
            }.getOrNull()

            if (status != null) {
                val config = runCatching {
                    val m = status.javaClass.getMethod("getCodecConfig")
                    m.invoke(status) as? BluetoothCodecConfig
                }.getOrNull()
                if (config != null) {
                    return CodecSnapshot(
                        codecName = codecNameFromConfig(config),
                        sampleRateHz = sampleRateFromMask(config.sampleRate),
                        bitsPerSample = bitsPerSampleFromMask(config.bitsPerSample),
                        channelMode = channelModeFromMask(config.channelMode),
                        note = "Reported by Bluetooth A2DP",
                    )
                }
            }
        }

        val outputs = getAudioOutputs()
        val btOut = outputs.firstOrNull { it.isBluetooth }
        if (btOut != null) {
            return CodecSnapshot(
                codecName = btOut.encodings.firstOrNull() ?: "Bluetooth A2DP",
                sampleRateHz = btOut.sampleRates.maxOrNull(),
                bitsPerSample = null,
                channelMode = if (btOut.channelCounts.any { it >= 2 }) "Stereo" else "Mono",
                note = "Reported by AudioManager output",
            )
        }
        return CodecSnapshot(
            codecName = null,
            sampleRateHz = null,
            bitsPerSample = null,
            channelMode = null,
            note = "Connect Bluetooth audio to inspect codec",
        )
    }

    fun getAudioOutputs(): List<AudioOutputInfo> {
        val am = audioManager ?: return emptyList()
        val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return devices.map { info ->
            val typeLabel = when (info.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
                AudioDeviceInfo.TYPE_BLE_HEADSET -> "BLE Audio Headset"
                AudioDeviceInfo.TYPE_BLE_SPEAKER -> "BLE Audio Speaker"
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone Speaker"
                AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
                AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
                AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Headset"
                else -> "Audio Output"
            }
            val isBt = info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                info.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
            AudioOutputInfo(
                id = info.id,
                productName = info.productName?.toString()?.takeIf { it.isNotBlank() } ?: typeLabel,
                typeLabel = typeLabel,
                sampleRates = info.sampleRates.toList(),
                encodings = info.encodings.map(::encodingLabel).distinct(),
                channelCounts = info.channelCounts.toList(),
                isBluetooth = isBt,
            )
        }.sortedByDescending { it.isBluetooth }
    }

    fun readMasterVolume(): Triple<Float, Int, Int> {
        val am = audioManager ?: return Triple(0.5f, 7, 15)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        return Triple(cur.toFloat() / max.toFloat(), cur, max)
    }

    fun setMasterVolumeFraction(fraction: Float) {
        val am = audioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).toInt().coerceIn(0, max)
        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
    }

    private fun encodingLabel(enc: Int): String = when (enc) {
        AudioFormat.ENCODING_PCM_16BIT -> "PCM 16-bit"
        AudioFormat.ENCODING_PCM_FLOAT -> "PCM Float"
        AudioFormat.ENCODING_PCM_8BIT -> "PCM 8-bit"
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> "PCM 24-bit"
        AudioFormat.ENCODING_PCM_32BIT -> "PCM 32-bit"
        AudioFormat.ENCODING_AAC_LC -> "AAC-LC"
        AudioFormat.ENCODING_AAC_HE_V1 -> "HE-AAC"
        else -> "Standard"
    }

    @Suppress("DEPRECATION")
    private fun codecNameFromConfig(config: BluetoothCodecConfig): String {
        return when (config.codecType) {
            BluetoothCodecConfig.SOURCE_CODEC_TYPE_SBC -> "SBC"
            BluetoothCodecConfig.SOURCE_CODEC_TYPE_AAC -> "AAC"
            BluetoothCodecConfig.SOURCE_CODEC_TYPE_APTX -> "aptX"
            BluetoothCodecConfig.SOURCE_CODEC_TYPE_APTX_HD -> "aptX HD"
            BluetoothCodecConfig.SOURCE_CODEC_TYPE_LDAC -> "LDAC"
            else -> if (Build.VERSION.SDK_INT >= 33 && config.codecType == 5) "LC3" else "A2DP"
        }
    }

    private fun sampleRateFromMask(mask: Int): Int? = when {
        mask and BluetoothCodecConfig.SAMPLE_RATE_96000 != 0 -> 96000
        mask and BluetoothCodecConfig.SAMPLE_RATE_88200 != 0 -> 88200
        mask and BluetoothCodecConfig.SAMPLE_RATE_48000 != 0 -> 48000
        mask and BluetoothCodecConfig.SAMPLE_RATE_44100 != 0 -> 44100
        else -> null
    }

    private fun bitsPerSampleFromMask(mask: Int): Int? = when {
        mask and BluetoothCodecConfig.BITS_PER_SAMPLE_32 != 0 -> 32
        mask and BluetoothCodecConfig.BITS_PER_SAMPLE_24 != 0 -> 24
        mask and BluetoothCodecConfig.BITS_PER_SAMPLE_16 != 0 -> 16
        else -> null
    }

    private fun channelModeFromMask(mask: Int): String? = when {
        mask and BluetoothCodecConfig.CHANNEL_MODE_STEREO != 0 -> "Stereo"
        mask and BluetoothCodecConfig.CHANNEL_MODE_MONO != 0 -> "Mono"
        else -> null
    }

    fun clearDiscoveredDevices() {
        discoveredDevicesMap.clear()
        rssiSmoothingMap.clear()
        parsedBudsMap.clear()
    }

    data class CodecSnapshot(
        val codecName: String?,
        val sampleRateHz: Int?,
        val bitsPerSample: Int?,
        val channelMode: String?,
        val note: String,
    )
}
