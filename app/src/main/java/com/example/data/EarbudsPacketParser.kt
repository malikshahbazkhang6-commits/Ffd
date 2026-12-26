package com.example.data

import android.bluetooth.le.ScanRecord
import android.os.ParcelUuid
import java.util.UUID

/**
 * Decodes real, unencrypted individual Left / Right / Case battery levels, charging flags,
 * and case lid state from standard BLE advertisement frames:
 * - Apple Continuity Proximity Pairing (manufacturer ID 0x004C, message type 0x07)
 * - Google Fast Pair Service Data (UUID 0xFE2C)
 *
 * Returns null if the advertisement does not carry recognized unencrypted earbuds telemetry.
 * Never invents or estimates battery numbers.
 */
object EarbudsPacketParser {

    private const val APPLE_COMPANY_ID = 0x004C
    private val FAST_PAIR_UUID = ParcelUuid(UUID.fromString("0000fe2c-0000-1000-8000-00805f9b34fb"))

    fun parse(scanRecord: ScanRecord?, nowMs: Long = System.currentTimeMillis()): ParsedBudsTelemetry? {
        if (scanRecord == null) return null

        // 1. Apple Continuity / Proximity Pairing (AirPods / Beats)
        scanRecord.getManufacturerSpecificData(APPLE_COMPANY_ID)?.let { data ->
            parseAppleProximity(data, nowMs)?.let { return it }
        }

        // 2. Google Fast Pair (0xFE2C) battery notification frames
        scanRecord.getServiceData(FAST_PAIR_UUID)?.let { data ->
            parseFastPairBattery(data, nowMs)?.let { return it }
        }

        return null
    }

    private fun parseAppleProximity(data: ByteArray, nowMs: Long): ParsedBudsTelemetry? {
        // Need at least type (0x07), length (>= 0x19), prefix, model(2), status, battery(2), lid
        if (data.size < 10) return null
        val type = data[0].toInt() and 0xFF
        val len = data[1].toInt() and 0xFF
        if (type != 0x07 || len < 0x19 || data.size < 12) return null

        val status = data[5].toInt() and 0xFF
        val flipped = (status and 0x20) == 0 // UTP bit indicates primary bud side

        val rawPair = data[6].toInt() and 0xFF
        val rawCaseCharge = data[7].toInt() and 0xFF
        val lidByte = data[8].toInt() and 0xFF

        val rawA = rawPair and 0x0F
        val rawB = (rawPair ushr 4) and 0x0F
        val rawCase = rawCaseCharge and 0x0F
        val chargeFlags = (rawCaseCharge ushr 4) and 0x0F

        val batA = decodeTenStepNibble(rawA)
        val batB = decodeTenStepNibble(rawB)
        val caseBat = decodeTenStepNibble(rawCase)

        val leftBat = if (flipped) batB else batA
        val rightBat = if (flipped) batA else batB

        val leftCharging = if (flipped) (chargeFlags and 0x02) != 0 else (chargeFlags and 0x01) != 0
        val rightCharging = if (flipped) (chargeFlags and 0x01) != 0 else (chargeFlags and 0x02) != 0
        val caseCharging = (chargeFlags and 0x04) != 0

        // Only trust lid state when a valid case battery or lid counter is present
        val lidState = when {
            caseBat == null && leftBat == null && rightBat == null -> CaseLidState.UNKNOWN
            (lidByte and 0x08) != 0 -> CaseLidState.OPEN
            else -> CaseLidState.CLOSED
        }

        if (leftBat == null && rightBat == null && caseBat == null) return null

        return ParsedBudsTelemetry(
            leftBattery = leftBat,
            rightBattery = rightBat,
            caseBattery = caseBat,
            leftCharging = leftCharging,
            rightCharging = rightCharging,
            caseCharging = caseCharging,
            leftOnline = leftBat != null,
            rightOnline = rightBat != null,
            caseOnline = caseBat != null,
            caseLidState = lidState,
            protocolLabel = "BLE Proximity Frame",
            lastUpdatedMs = nowMs,
        )
    }

    private fun decodeTenStepNibble(nibble: Int): Int? {
        // 0x0..0xA -> 0%..100%, 0xF -> disconnected/unavailable
        return if (nibble in 0..10) (nibble * 10).coerceIn(0, 100) else null
    }

    private fun parseFastPairBattery(data: ByteArray, nowMs: Long): ParsedBudsTelemetry? {
        // Search for Fast Pair battery TLV: type 0x33 (show UI) or 0x34 (hide UI) with 3 bytes (L, R, Case)
        var i = 0
        while (i < data.size) {
            val header = data[i].toInt() and 0xFF
            val length = (header ushr 4) and 0x0F
            val type = header and 0x0F
            val valueStart = i + 1
            val valueEnd = valueStart + length
            if (valueEnd > data.size) break

            if ((type == 0x3 || type == 0x4) && length == 3) {
                val rawL = data[valueStart].toInt() and 0xFF
                val rawR = data[valueStart + 1].toInt() and 0xFF
                val rawC = data[valueStart + 2].toInt() and 0xFF

                val leftPct = (rawL and 0x7F).takeIf { it in 0..100 }
                val rightPct = (rawR and 0x7F).takeIf { it in 0..100 }
                val casePct = (rawC and 0x7F).takeIf { it in 0..100 }

                if (leftPct != null || rightPct != null || casePct != null) {
                    return ParsedBudsTelemetry(
                        leftBattery = leftPct,
                        rightBattery = rightPct,
                        caseBattery = casePct,
                        leftCharging = (rawL and 0x80) != 0,
                        rightCharging = (rawR and 0x80) != 0,
                        caseCharging = (rawC and 0x80) != 0,
                        leftOnline = leftPct != null,
                        rightOnline = rightPct != null,
                        caseOnline = casePct != null,
                        caseLidState = if (type == 0x3 && casePct != null) CaseLidState.OPEN else CaseLidState.CLOSED,
                        protocolLabel = "Google Fast Pair",
                        lastUpdatedMs = nowMs,
                    )
                }
            }
            i = valueEnd
        }
        return null
    }
}
