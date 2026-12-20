package com.rootlocalghost.rook.engine

import android.app.ActivityManager
import android.content.Context
import kotlin.math.max
import kotlin.math.min

object DeviceCapabilitiesProvider {

    fun inspect(context: Context): DeviceCapabilities {
        val totalCores = max(1, Runtime.getRuntime().availableProcessors())
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalRamMb = if (memInfo.totalMem > 0) {
            (memInfo.totalMem / (1024L * 1024L)).toInt()
        } else {
            4096
        }
        val availRamMb = if (memInfo.availMem > 0) {
            (memInfo.availMem / (1024L * 1024L)).toInt()
        } else {
            1024
        }

        val safeMaxThreads = (totalCores - 2).coerceIn(1, 4)

        val deviceHashCap = when {
            totalRamMb <= 4096 -> 64
            totalRamMb <= 6144 -> 128
            else -> 256
        }
        val ramCapByTotal = (totalRamMb * 0.08f).toInt()
        val ramCapByAvail = (availRamMb * 0.30f).toInt()
        val safeMaxHashMb = min(deviceHashCap, min(ramCapByTotal, ramCapByAvail))
            .coerceAtLeast(16)
            .let { raw -> (raw / 16) * 16 }
            .coerceAtLeast(16)

        return DeviceCapabilities(
            totalCores = totalCores,
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            safeMaxThreads = safeMaxThreads,
            safeMaxHashMb = safeMaxHashMb
        )
    }

    fun defaultsForProfile(
        profile: PerformanceProfile,
        caps: DeviceCapabilities
    ): Triple<Int, Int, Int> {
        // Returns (threads, hashMb, liveMoveTimeMs)
        val safeThreads = safeThreadCeiling(caps)
        return when (profile) {
            PerformanceProfile.BATTERY_SAFE -> {
                val t = min(2, safeThreads)
                val h = min(32, caps.safeMaxHashMb)
                Triple(t, h, 900)
            }
            PerformanceProfile.BALANCED -> {
                val t = safeThreads
                val h = min(128, caps.safeMaxHashMb).coerceAtLeast(16)
                Triple(t, h, 1800)
            }
            PerformanceProfile.MAX_ANALYSIS -> {
                val t = safeThreads
                val h = caps.safeMaxHashMb
                Triple(t, h, 3500)
            }
            PerformanceProfile.CUSTOM -> {
                val t = min(2, safeThreads)
                val h = min(64, caps.safeMaxHashMb)
                Triple(t, h, 1800)
            }
        }
    }

    fun computeEffectiveLimits(
        settings: EngineSettings,
        caps: DeviceCapabilities,
        thermalBattery: ThermalBatteryState
    ): EffectiveEngineLimits {
        val baseThreads = settings.threads.coerceIn(1, safeThreadCeiling(caps))
        val baseHash = settings.hashMb.coerceIn(16, caps.safeMaxHashMb)

        var effectiveThreads = baseThreads
        var effectiveLiveMs = settings.liveMoveTimeMs
        var effectiveBatchMs = settings.batchMoveTimeMs
        var pauseBatch = false
        val reasons = mutableListOf<String>()

        if (settings.autoThermalThrottle) {
            when (thermalBattery.throttleLevel) {
                ThrottleLevel.MODERATE -> {
                    effectiveThreads = max(1, baseThreads / 2)
                    effectiveLiveMs = min(effectiveLiveMs, 1000)
                    effectiveBatchMs = min(effectiveBatchMs, 250)
                    reasons.add("Device warm (${thermalBattery.thermalLabel})")
                }
                ThrottleLevel.SEVERE -> {
                    effectiveThreads = 1
                    effectiveLiveMs = min(effectiveLiveMs, 500)
                    pauseBatch = true
                    reasons.add("Thermal limit (${thermalBattery.thermalLabel})")
                }
                ThrottleLevel.NONE -> Unit
            }
        }

        if (settings.autoBatteryThrottle && !thermalBattery.isCharging) {
            if (thermalBattery.isPowerSaveMode || thermalBattery.batteryPercent <= 15) {
                effectiveThreads = 1
                effectiveLiveMs = min(effectiveLiveMs, 700)
                pauseBatch = true
                reasons.add("Low battery (${thermalBattery.batteryPercent}%)")
            } else if (thermalBattery.batteryPercent <= 25) {
                effectiveThreads = max(1, min(effectiveThreads, 2))
                effectiveBatchMs = min(effectiveBatchMs, 250)
                reasons.add("Battery saver (${thermalBattery.batteryPercent}%)")
            }
        }

        return EffectiveEngineLimits(
            threads = effectiveThreads,
            hashMb = baseHash,
            liveMoveTimeMs = effectiveLiveMs,
            batchMoveTimeMs = effectiveBatchMs,
            pauseBatchAnalysis = pauseBatch,
            throttleReason = reasons.takeIf { it.isNotEmpty() }?.joinToString(" • ")
        )
    }

    private fun safeThreadCeiling(caps: DeviceCapabilities): Int =
        min(caps.safeMaxThreads.coerceAtLeast(1), (caps.totalCores - 2).coerceIn(1, 4))
}
