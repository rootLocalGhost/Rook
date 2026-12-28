package com.rootlocalghost.rook.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class ThermalBatteryMonitor(private val context: Context) {

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

    private val _state = MutableStateFlow(readInitialState())
    val state: StateFlow<ThermalBatteryState> = _state.asStateFlow()

    private val thermalListener = PowerManager.OnThermalStatusChangedListener { status ->
        updateThermalStatus(status)
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            refreshBatteryAndPowerSave(intent)
        }
    }

    private var started = false

    fun start() {
        if (started) return
        started = true
        try {
            powerManager?.addThermalStatusListener(thermalListener)
        } catch (_: Exception) {
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        try {
            val sticky = ContextCompat.registerReceiver(
                context,
                batteryReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            refreshBatteryAndPowerSave(sticky)
        } catch (_: Exception) {
        }
        powerManager?.currentThermalStatus?.let { updateThermalStatus(it) }
    }

    fun stop() {
        if (!started) return
        started = false
        try {
            powerManager?.removeThermalStatusListener(thermalListener)
        } catch (_: Exception) {
        }
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
        }
    }

    private fun readInitialState(): ThermalBatteryState {
        val status = powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
        val pct = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 0..100 } ?: 100
        val charging = batteryManager?.isCharging ?: false
        val powerSave = powerManager?.isPowerSaveMode ?: false
        return ThermalBatteryState(
            thermalStatusCode = status,
            thermalLabel = labelForThermal(status),
            batteryPercent = pct,
            isCharging = charging,
            isPowerSaveMode = powerSave,
            throttleLevel = throttleForThermal(status)
        )
    }

    private fun updateThermalStatus(status: Int) {
        _state.update {
            it.copy(
                thermalStatusCode = status,
                thermalLabel = labelForThermal(status),
                throttleLevel = throttleForThermal(status)
            )
        }
    }

    private fun refreshBatteryAndPowerSave(intent: Intent?) {
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                ?.takeIf { it in 0..100 } ?: _state.value.batteryPercent
        }
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            (batteryManager?.isCharging ?: false)
        val powerSave = powerManager?.isPowerSaveMode ?: false

        _state.update {
            it.copy(
                batteryPercent = pct,
                isCharging = charging,
                isPowerSaveMode = powerSave
            )
        }
    }

    private fun labelForThermal(status: Int): String = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> "Nominal"
        PowerManager.THERMAL_STATUS_LIGHT -> "Light"
        PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
        PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
        PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
        else -> "Nominal"
    }

    private fun throttleForThermal(status: Int): ThrottleLevel = when {
        status >= PowerManager.THERMAL_STATUS_SEVERE -> ThrottleLevel.SEVERE
        status >= PowerManager.THERMAL_STATUS_MODERATE -> ThrottleLevel.MODERATE
        else -> ThrottleLevel.NONE
    }
}
