package com.rootlocalghost.rook.data

import android.content.Context
import android.content.SharedPreferences
import com.rootlocalghost.rook.engine.AppFontFamily
import com.rootlocalghost.rook.engine.AppThemeMode
import com.rootlocalghost.rook.engine.BoardTheme
import com.rootlocalghost.rook.engine.DeviceCapabilities
import com.rootlocalghost.rook.engine.DeviceCapabilitiesProvider
import com.rootlocalghost.rook.engine.EngineSettings
import com.rootlocalghost.rook.engine.PerformanceProfile
import com.rootlocalghost.rook.engine.PieceTheme
import com.rootlocalghost.rook.engine.ReviewSpeedMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SettingsRepository(
    context: Context,
    private val capabilities: DeviceCapabilities
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("rook_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<EngineSettings> = _settings.asStateFlow()

    private fun load(): EngineSettings {
        val profile = prefs.getString("performanceProfile", PerformanceProfile.BALANCED.name)
            ?.let { runCatching { PerformanceProfile.valueOf(it) }.getOrNull() }
            ?: PerformanceProfile.BALANCED

        val (defThreads, defHash, defMoveTime) =
            DeviceCapabilitiesProvider.defaultsForProfile(profile, capabilities)

        val threads = prefs.getInt("threads", defThreads).coerceIn(1, capabilities.safeMaxThreads)
        val hashMb = prefs.getInt("hashMb", defHash).coerceIn(16, capabilities.safeMaxHashMb)
        val multiPv = prefs.getInt("multiPv", 2).coerceIn(1, 3)
        val liveMoveTime = prefs.getInt("liveMoveTimeMs", defMoveTime).coerceIn(300, 10000)
        val batchMoveTime = prefs.getInt("batchMoveTimeMs", 400).coerceIn(150, 3000)
        val reviewSpeedMode = prefs.getString("reviewSpeedMode", ReviewSpeedMode.BALANCED.name)
            ?.let { runCatching { ReviewSpeedMode.valueOf(it) }.getOrNull() }
            ?: ReviewSpeedMode.BALANCED
        val reviewFixedDepth = prefs.getInt("reviewFixedDepth", 14).coerceIn(10, 28)

        val storedBoardTheme = prefs.getString("boardTheme", BoardTheme.ROOK_LIME.name)
        val boardTheme = storedBoardTheme
            ?.let { runCatching { BoardTheme.valueOf(it) }.getOrNull() }
            ?: when (storedBoardTheme) {
                "SAGE_IVORY", "WARM_WALNUT_CREAM", "WARM_WOOD" -> BoardTheme.ROOK_SAGE
                "GREEN", "CLASSIC_TOURNAMENT", "CLASSIC_SLATE" -> BoardTheme.ROOK_LIME
                "BLUE", "SLATE_ICE" -> BoardTheme.SLATE_BLUE
                "EIGHT_BIT", "EIGHT_BIT_ARCADE" -> BoardTheme.WALNUT_FOREST
                "RED", "MIDNIGHT_SAND", "HIGH_CONTRAST" -> BoardTheme.CLASSIC_WOOD
                else -> BoardTheme.ROOK_LIME
            }

        val storedPieceTheme = prefs.getString("pieceTheme", PieceTheme.NEO.name)
        val pieceTheme = storedPieceTheme
            ?.let { runCatching { PieceTheme.valueOf(it) }.getOrNull() }
            ?: when (storedPieceTheme) {
                "NEO_ANGLE" -> PieceTheme.CLASSIC
                "LIGHT" -> PieceTheme.SOLID
                "ICY" -> PieceTheme.MINIMAL
                else -> PieceTheme.NEO
            }

        val appThemeMode = prefs.getString("appThemeMode", AppThemeMode.SYSTEM.name)
            ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
            ?: AppThemeMode.SYSTEM
        val fontFamily = prefs.getString("fontFamily", AppFontFamily.GOOGLE_SANS_ROUNDED.name)
            ?.let { runCatching { AppFontFamily.valueOf(it) }.getOrNull() }
            ?: AppFontFamily.GOOGLE_SANS_ROUNDED

        return EngineSettings(
            performanceProfile = profile,
            threads = threads,
            hashMb = hashMb,
            multiPv = multiPv,
            liveMoveTimeMs = liveMoveTime,
            batchMoveTimeMs = batchMoveTime,
            reviewSpeedMode = reviewSpeedMode,
            reviewFixedDepth = reviewFixedDepth,
            customBinaryPath = prefs.getString("customBinaryPath", null),
            autoThermalThrottle = prefs.getBoolean("autoThermalThrottle", true),
            autoBatteryThrottle = prefs.getBoolean("autoBatteryThrottle", true),
            boardTheme = boardTheme,
            pieceTheme = pieceTheme,
            matchBoardToMaterialTheme = prefs.getBoolean("matchBoardToMaterialTheme", false),
            showBoardCoordinates = prefs.getBoolean("showBoardCoordinates", true),
            showBestMoveArrows = prefs.getBoolean("showBestMoveArrows", true),
            showThreatArrow = prefs.getBoolean("showThreatArrow", false),
            pieceGlideAnimation = prefs.getBoolean("pieceGlideAnimation", true),
            pieceGlideSpeed = prefs.getFloat("pieceGlideSpeed", 1f).coerceIn(0.5f, 1.5f),
            springMotionIntensity = prefs.getFloat("springMotionIntensity", 1f).coerceIn(0f, 2f),
            appThemeMode = appThemeMode,
            fontFamily = fontFamily,
            useDynamicColor = prefs.getBoolean("useDynamicColor", false),
            reducedMotion = prefs.getBoolean("reducedMotion", false),
            showLiveResourceMonitor = prefs.getBoolean("showLiveResourceMonitor", false),
            materialYouSplash = prefs.getBoolean("materialYouSplash", true),
            soundEnabled = prefs.getBoolean("soundEnabled", true),
            infiniteAnalysis = prefs.getBoolean("infiniteAnalysis", false)
        )
    }

    fun update(transform: (EngineSettings) -> EngineSettings) {
        _settings.update { current ->
            val next = transform(current).let { s ->
                s.copy(
                    threads = s.threads.coerceIn(1, capabilities.safeMaxThreads),
                    hashMb = s.hashMb.coerceIn(16, capabilities.safeMaxHashMb),
                    multiPv = s.multiPv.coerceIn(1, 3),
                    reviewFixedDepth = s.reviewFixedDepth.coerceIn(10, 28)
                )
            }
            save(next)
            next
        }
    }

    private fun save(s: EngineSettings) {
        prefs.edit()
            .putString("performanceProfile", s.performanceProfile.name)
            .putInt("threads", s.threads)
            .putInt("hashMb", s.hashMb)
            .putInt("multiPv", s.multiPv)
            .putInt("liveMoveTimeMs", s.liveMoveTimeMs)
            .putInt("batchMoveTimeMs", s.batchMoveTimeMs)
            .putString("reviewSpeedMode", s.reviewSpeedMode.name)
            .putInt("reviewFixedDepth", s.reviewFixedDepth)
            .putString("customBinaryPath", s.customBinaryPath)
            .putBoolean("autoThermalThrottle", s.autoThermalThrottle)
            .putBoolean("autoBatteryThrottle", s.autoBatteryThrottle)
            .putString("boardTheme", s.boardTheme.name)
            .putString("pieceTheme", s.pieceTheme.name)
            .putBoolean("matchBoardToMaterialTheme", s.matchBoardToMaterialTheme)
            .putBoolean("showBoardCoordinates", s.showBoardCoordinates)
            .putBoolean("showBestMoveArrows", s.showBestMoveArrows)
            .putBoolean("showThreatArrow", s.showThreatArrow)
            .putBoolean("pieceGlideAnimation", s.pieceGlideAnimation)
            .putFloat("pieceGlideSpeed", s.pieceGlideSpeed)
            .putFloat("springMotionIntensity", s.springMotionIntensity)
            .putString("appThemeMode", s.appThemeMode.name)
            .putString("fontFamily", s.fontFamily.name)
            .putBoolean("useDynamicColor", s.useDynamicColor)
            .putBoolean("reducedMotion", s.reducedMotion)
            .putBoolean("showLiveResourceMonitor", s.showLiveResourceMonitor)
            .putBoolean("materialYouSplash", s.materialYouSplash)
            .putBoolean("soundEnabled", s.soundEnabled)
            .putBoolean("infiniteAnalysis", s.infiniteAnalysis)
            .apply()
    }
}
