package com.rootlocalghost.rook.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import java.util.Locale
import kotlin.math.roundToInt

data class ResourceUsageSnapshot(
    val cpuPercent: Int?,
    val processPssMb: Int?,
    val nativePssMb: Int?,
    val availableRamMb: Long?,
    val totalRamMb: Long?,
    val thermalStatus: Int?,
    val thermalLabel: String
) {
    val thermalWarning: String?
        get() = if (thermalStatus != null && thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE) {
            "Thermal status: $thermalLabel"
        } else {
            null
        }

    fun formatCompact(): String {
        val cpu = cpuPercent?.let { "$it%" } ?: "N/A"
        val processMemory = processPssMb?.let { "$it MB" } ?: "N/A"
        return "CPU: $cpu · GPU: N/A · RAM: $processMemory"
    }

    fun format(): String {
        val cpu = cpuPercent?.let { "$it%" } ?: "N/A"
        val processMemory = processPssMb?.let { "$it MB" } ?: "N/A"
        val nativeMemory = nativePssMb?.let { " ($it MB native)" }.orEmpty()
        val systemMemory = when {
            availableRamMb != null && totalRamMb != null ->
                "${formatMemory(availableRamMb)} free / ${formatMemory(totalRamMb)} total"
            availableRamMb != null -> "${formatMemory(availableRamMb)} free"
            else -> null
        }
        val ram = buildString {
            append("RAM: ")
            append(processMemory)
            append(nativeMemory)
            systemMemory?.let {
                append(" · ")
                append(it)
            }
        }
        return "CPU: $cpu · GPU: N/A · $ram"
    }

    private fun formatMemory(mb: Long): String =
        if (mb >= 1024) String.format(Locale.US, "%.1f GB", mb / 1024.0) else "$mb MB"
}

class ResourceMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val activityManager = try {
        appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    } catch (_: Exception) {
        null
    }
    private val powerManager = try {
        appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    } catch (_: Exception) {
        null
    }

    private var previousCpuTimeMs: Long? = null
    private var previousWallTimeMs: Long? = null

    @Synchronized
    fun resetCpuBaseline() {
        previousCpuTimeMs = null
        previousWallTimeMs = null
    }

    @Synchronized
    fun sample(): ResourceUsageSnapshot {
        val cpuPercent = readCpuPercent()
        val processMemory = readProcessMemory()
        val systemMemory = readSystemMemory()
        val thermalStatus = readThermalStatus()

        return ResourceUsageSnapshot(
            cpuPercent = cpuPercent,
            processPssMb = processMemory?.first,
            nativePssMb = processMemory?.second,
            availableRamMb = systemMemory?.first,
            totalRamMb = systemMemory?.second,
            thermalStatus = thermalStatus,
            thermalLabel = thermalStatus?.let(::thermalLabel) ?: "N/A"
        )
    }

    private fun readCpuPercent(): Int? {
        val wallTime = try {
            SystemClock.elapsedRealtime()
        } catch (_: Exception) {
            return null
        }
        val cpuTime = try {
            Process.getElapsedCpuTime()
        } catch (_: Exception) {
            return null
        }
        val oldWallTime = previousWallTimeMs
        val oldCpuTime = previousCpuTimeMs
        previousWallTimeMs = wallTime
        previousCpuTimeMs = cpuTime

        if (oldWallTime == null || oldCpuTime == null) return null
        val elapsedWall = wallTime - oldWallTime
        val elapsedCpu = cpuTime - oldCpuTime
        if (elapsedWall <= 0 || elapsedCpu < 0) return null

        val cores = try {
            Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        } catch (_: Exception) {
            1
        }
        return ((elapsedCpu.toDouble() / (elapsedWall * cores)) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
    }

    private fun readProcessMemory(): Pair<Int?, Int?>? = try {
        val memoryInfo = Debug.MemoryInfo()
        Debug.getMemoryInfo(memoryInfo)
        (memoryInfo.totalPss / 1024) to (memoryInfo.nativePss / 1024)
    } catch (_: Exception) {
        null
    }

    private fun readSystemMemory(): Pair<Long, Long>? {
        val manager = activityManager ?: return null
        return try {
            val memoryInfo = ActivityManager.MemoryInfo()
            manager.getMemoryInfo(memoryInfo)
            val availableMb = memoryInfo.availMem / (1024L * 1024L)
            val totalMb = memoryInfo.totalMem / (1024L * 1024L)
            availableMb to totalMb
        } catch (_: Exception) {
            null
        }
    }

    private fun readThermalStatus(): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            powerManager?.currentThermalStatus
        } catch (_: Exception) {
            null
        }
    }

    private fun thermalLabel(status: Int): String = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> "None"
        PowerManager.THERMAL_STATUS_LIGHT -> "Light"
        PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
        PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
        PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
        else -> "Unknown"
    }
}
