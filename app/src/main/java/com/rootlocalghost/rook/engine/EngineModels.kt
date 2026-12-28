package com.rootlocalghost.rook.engine

import androidx.compose.runtime.Immutable
import com.rootlocalghost.rook.domain.model.MoveEval

enum class PerformanceProfile(val label: String, val description: String) {
    BATTERY_SAFE(
        label = "Battery Safe",
        description = "Minimal threads, 32 MB hash, and shorter search time to stay cool"
    ),
    BALANCED(
        label = "Balanced",
        description = "Leaves efficiency-core headroom and moderate RAM for smooth UI"
    ),
    MAX_ANALYSIS(
        label = "Max Analysis",
        description = "Uses maximum safe threads & hash while still guarding against OOM"
    ),
    CUSTOM(
        label = "Custom",
        description = "Manual thread, hash, and search-time configuration"
    )
}

enum class BoardTheme(val label: String) {
    SAGE_IVORY("Sage / Ivory"),
    GREEN("Green"),
    PURPLE("Purple"),
    EIGHT_BIT("8-Bit"),
    BUBBLEGUM("Bubblegum"),
    RED("Red"),
    PINK("Pink"),
    BLUE("Blue")
}

enum class PieceTheme(val label: String) {
    NEO("Neo"),
    NEO_ANGLE("Neo Angle"),
    LIGHT("Light"),
    ICY("Icy")
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    BLACK("Black")
}

enum class AppFontFamily(val label: String, val description: String) {
    GOOGLE_SANS_ROUNDED("Google Sans Rounded", "Default rounded Rook! typeface"),
    EDITORIAL("Jakarta + Inter", "Plus Jakarta Sans headings with Inter body"),
    SYSTEM("System", "Use your device system typeface")
}

enum class EngineStatus {
    IDLE,
    INITIALIZING,
    READY,
    ANALYZING,
    MISSING_BINARY,
    ERROR
}

@Immutable
data class WdlProbabilities(
    val winPerMille: Int,
    val drawPerMille: Int,
    val lossPerMille: Int
) {
    val winPct: Float get() = winPerMille / 10f
    val drawPct: Float get() = drawPerMille / 10f
    val lossPct: Float get() = lossPerMille / 10f
}

@Immutable
data class PvLine(
    val multiPvIndex: Int,
    val depth: Int,
    val selDepth: Int,
    val nodes: Long,
    val nps: Long,
    val eval: MoveEval,
    val wdl: WdlProbabilities? = null,
    val uciMoves: List<String> = emptyList(),
    val sanMoves: List<String> = emptyList()
)

@Immutable
data class DeviceCapabilities(
    val totalCores: Int,
    val totalRamMb: Int,
    val availableRamMb: Int,
    val safeMaxThreads: Int,
    val safeMaxHashMb: Int
)

enum class ThrottleLevel(val label: String) {
    NONE("Normal"),
    MODERATE("Thermal/Battery Guardrail Active"),
    SEVERE("Paused / Heavy Throttle")
}

@Immutable
data class ThermalBatteryState(
    val thermalStatusCode: Int = 0,
    val thermalLabel: String = "Nominal",
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val isPowerSaveMode: Boolean = false,
    val throttleLevel: ThrottleLevel = ThrottleLevel.NONE
)

@Immutable
data class BinaryDiagnostics(
    val nativeLibPathChecked: String,
    val nativeLibExists: Boolean,
    val nativeLibExecutable: Boolean,
    val filesDirPathChecked: String,
    val filesDirExists: Boolean,
    val supportedAbis: List<String>,
    val isArm64Supported: Boolean,
    val isX86_64Supported: Boolean
) {
    fun formatSummary(): String = buildString {
        appendLine("Checked nativeLibraryDir: $nativeLibPathChecked (exists=$nativeLibExists, exec=$nativeLibExecutable)")
        appendLine("Checked filesDir fallback: $filesDirPathChecked (exists=$filesDirExists)")
        append(
            "Device ABIs: ${supportedAbis.joinToString(", ")} " +
                "(arm64-v8a supported=$isArm64Supported, x86_64 supported=$isX86_64Supported)"
        )
    }
}

@Immutable
data class EngineSettings(
    val performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val threads: Int = 2,
    val hashMb: Int = 64,
    val multiPv: Int = 2,
    val liveMoveTimeMs: Int = 1800,
    val batchMoveTimeMs: Int = 450,
    val customBinaryPath: String? = null,
    val autoThermalThrottle: Boolean = true,
    val autoBatteryThrottle: Boolean = true,
    val boardTheme: BoardTheme = BoardTheme.SAGE_IVORY,
    val pieceTheme: PieceTheme = PieceTheme.NEO,
    val matchBoardToMaterialTheme: Boolean = false,
    val showBoardCoordinates: Boolean = true,
    val showBestMoveArrows: Boolean = true,
    val pieceGlideAnimation: Boolean = true,
    val pieceGlideSpeed: Float = 1f,
    val springMotionIntensity: Float = 1f,
    val appThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val fontFamily: AppFontFamily = AppFontFamily.GOOGLE_SANS_ROUNDED,
    val useDynamicColor: Boolean = false,
    val reducedMotion: Boolean = false,
    val showLiveResourceMonitor: Boolean = true,
    val materialYouSplash: Boolean = true
)

@Immutable
data class EffectiveEngineLimits(
    val threads: Int,
    val hashMb: Int,
    val liveMoveTimeMs: Int,
    val batchMoveTimeMs: Int,
    val pauseBatchAnalysis: Boolean,
    val throttleReason: String? = null
)
