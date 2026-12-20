package com.rootlocalghost.rook

import com.rootlocalghost.rook.engine.DeviceCapabilities
import com.rootlocalghost.rook.engine.DeviceCapabilitiesProvider
import com.rootlocalghost.rook.engine.EngineSettings
import com.rootlocalghost.rook.engine.ThermalBatteryState
import com.rootlocalghost.rook.engine.ThrottleLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCapabilitiesTest {

    @Test
    fun thermalAndBatteryGuardrailsThrottleSafely() {
        val caps = DeviceCapabilities(
            totalCores = 8,
            totalRamMb = 8192,
            availableRamMb = 4096,
            safeMaxThreads = 6,
            safeMaxHashMb = 512
        )
        val settings = EngineSettings(threads = 6, hashMb = 256, liveMoveTimeMs = 2000)

        val nominal = DeviceCapabilitiesProvider.computeEffectiveLimits(
            settings,
            caps,
            ThermalBatteryState(throttleLevel = ThrottleLevel.NONE, batteryPercent = 80)
        )
        assertEquals(4, nominal.threads)
        assertFalse(nominal.pauseBatchAnalysis)

        val severe = DeviceCapabilitiesProvider.computeEffectiveLimits(
            settings,
            caps,
            ThermalBatteryState(
                thermalLabel = "Severe",
                throttleLevel = ThrottleLevel.SEVERE,
                batteryPercent = 80
            )
        )
        assertEquals(1, severe.threads)
        assertTrue(severe.pauseBatchAnalysis)
    }

    @Test
    fun liveThreadBudgetLeavesUiHeadroomAndNeverExceedsFourThreads() {
        val settings = EngineSettings(threads = 8, autoBatteryThrottle = false)
        val limits = DeviceCapabilitiesProvider.computeEffectiveLimits(
            settings,
            DeviceCapabilities(
                totalCores = 8,
                totalRamMb = 8192,
                availableRamMb = 4096,
                safeMaxThreads = 8,
                safeMaxHashMb = 256
            ),
            ThermalBatteryState(throttleLevel = ThrottleLevel.NONE, batteryPercent = 80)
        )

        assertEquals(4, limits.threads)
    }

    @Test
    fun smallDevicesKeepAtLeastOneEngineThread() {
        val limits = DeviceCapabilitiesProvider.computeEffectiveLimits(
            EngineSettings(threads = 4, autoBatteryThrottle = false),
            DeviceCapabilities(
                totalCores = 2,
                totalRamMb = 2048,
                availableRamMb = 1024,
                safeMaxThreads = 4,
                safeMaxHashMb = 64
            ),
            ThermalBatteryState(throttleLevel = ThrottleLevel.NONE, batteryPercent = 80)
        )

        assertEquals(1, limits.threads)
    }
}
