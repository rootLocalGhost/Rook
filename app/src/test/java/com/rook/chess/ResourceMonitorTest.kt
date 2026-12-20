package com.rootlocalghost.rook

import android.os.PowerManager
import com.rootlocalghost.rook.engine.ResourceUsageSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResourceMonitorTest {

    @Test
    fun snapshotFormatsRealProcessAndSystemMemoryAndMarksGpuUnavailable() {
        val snapshot = ResourceUsageSnapshot(
            cpuPercent = 42,
            processPssMb = 245,
            nativePssMb = 80,
            availableRamMb = 1843,
            totalRamMb = 8192,
            thermalStatus = PowerManager.THERMAL_STATUS_MODERATE,
            thermalLabel = "Moderate"
        )

        assertEquals(
            "CPU: 42% · GPU: N/A · RAM: 245 MB (80 MB native) · 1.8 GB free / 8.0 GB total",
            snapshot.format()
        )
        assertEquals("CPU: 42% · GPU: N/A · RAM: 245 MB", snapshot.formatCompact())
        assertEquals("Thermal status: Moderate", snapshot.thermalWarning)
    }

    @Test
    fun unavailableMeasurementsStayExplicitlyUnavailable() {
        val snapshot = ResourceUsageSnapshot(
            cpuPercent = null,
            processPssMb = null,
            nativePssMb = null,
            availableRamMb = null,
            totalRamMb = null,
            thermalStatus = null,
            thermalLabel = "N/A"
        )

        assertEquals("CPU: N/A · GPU: N/A · RAM: N/A", snapshot.format())
        assertNull(snapshot.thermalWarning)
    }
}
