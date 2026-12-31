package com.rootlocalghost.rook.ui.screens

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rootlocalghost.rook.BuildConfig
import com.rootlocalghost.rook.domain.chess.ChessRules
import com.rootlocalghost.rook.engine.AppFontFamily
import com.rootlocalghost.rook.engine.AppThemeMode
import com.rootlocalghost.rook.engine.BoardTheme
import com.rootlocalghost.rook.engine.DeviceCapabilities
import com.rootlocalghost.rook.engine.EffectiveEngineLimits
import com.rootlocalghost.rook.engine.EngineSettings
import com.rootlocalghost.rook.engine.PerformanceProfile
import com.rootlocalghost.rook.engine.PieceTheme
import com.rootlocalghost.rook.engine.ReviewSpeedMode
import com.rootlocalghost.rook.engine.StockfishAvailability
import com.rootlocalghost.rook.engine.ThermalBatteryState
import com.rootlocalghost.rook.ui.ChessSound
import com.rootlocalghost.rook.ui.ChessSoundEffects
import com.rootlocalghost.rook.ui.components.ChessBoard
import com.rootlocalghost.rook.ui.theme.JetBrainsMonoFamily
import com.rootlocalghost.rook.ui.theme.LocalRookColors
import kotlin.math.roundToInt

private enum class SettingsPage(
    val title: String,
    val description: String,
    val icon: ImageVector
) {
    HUB("Settings", "Choose a category", Icons.Rounded.DisplaySettings),
    APPEARANCE("Appearance & Theme", "Lime palette, fonts, modes and telemetry", Icons.Rounded.Brush),
    BOARD("Board & Pieces", "Board colors, piece style and live preview", Icons.Rounded.DisplaySettings),
    ANIMATIONS("Animations & Feel", "Board motion and navigation preferences", Icons.Rounded.MotionPhotosOn),
    ENGINE("Engine & Performance", "Stockfish resource and review controls", Icons.Rounded.Tune),
    CHANGELOG("What's New", "Version ${BuildConfig.VERSION_NAME} release notes", Icons.Rounded.History)
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalAnimationApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun SettingsScreen(
    settings: EngineSettings,
    deviceCapabilities: DeviceCapabilities,
    thermalBattery: ThermalBatteryState,
    effectiveLimits: EffectiveEngineLimits,
    stockfishAvailability: StockfishAvailability?,
    onBack: () -> Unit,
    onSelectProfile: (PerformanceProfile) -> Unit,
    onUpdateThreads: (Int) -> Unit,
    onUpdateHash: (Int) -> Unit,
    onUpdateMultiPv: (Int) -> Unit,
    onUpdateLiveMoveTime: (Int) -> Unit,
    onUpdateBatchMoveTime: (Int) -> Unit,
    onImportStockfishBinary: (Uri) -> Unit,
    onSetAutoThermalThrottle: (Boolean) -> Unit,
    onSetAutoBatteryThrottle: (Boolean) -> Unit,
    onSetBoardTheme: (BoardTheme) -> Unit,
    onSetPieceTheme: (PieceTheme) -> Unit,
    onSetMatchBoardToMaterialTheme: (Boolean) -> Unit,
    onSetShowBoardCoordinates: (Boolean) -> Unit,
    onSetShowBestMoveArrows: (Boolean) -> Unit,
    onSetPieceGlideAnimation: (Boolean) -> Unit,
    onSetPieceGlideSpeed: (Float) -> Unit,
    onSetSpringMotionIntensity: (Float) -> Unit,
    onSetAppThemeMode: (AppThemeMode) -> Unit,
    onSetFontFamily: (AppFontFamily) -> Unit,
    onSetReviewSpeedMode: (ReviewSpeedMode) -> Unit,
    onSetReviewFixedDepth: (Int) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetShowLiveResourceMonitor: (Boolean) -> Unit,
    onSetMaterialYouSplash: (Boolean) -> Unit
) {
    var page by remember { mutableStateOf(SettingsPage.HUB) }
    val binaryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onImportStockfishBinary) }
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(page.title) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (page == SettingsPage.HUB) onBack() else page = SettingsPage.HUB
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { insets ->
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val forward = targetState != SettingsPage.HUB
                val enterSlide = slideInHorizontally(spatialSpec) { width ->
                    if (forward) width / 4 else -width / 4
                } + fadeIn(effectsSpec)
                val exitSlide = slideOutHorizontally(spatialSpec) { width ->
                    if (forward) -width / 4 else width / 4
                } + fadeOut(effectsSpec)
                enterSlide togetherWith exitSlide
            },
            modifier = Modifier.fillMaxSize().padding(insets),
            label = "settings-page"
        ) { target ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (target == SettingsPage.HUB) {
                    SettingsPage.entries.filter { it != SettingsPage.HUB }.forEach { item ->
                        SettingsDestination(item) { page = item }
                    }
                } else {
                    when (target) {
                        SettingsPage.APPEARANCE -> AppearanceSettings(
                            settings, onSetAppThemeMode, onSetFontFamily, onSetUseDynamicColor,
                            onSetMaterialYouSplash, onSetShowLiveResourceMonitor
                        )
                        SettingsPage.BOARD -> BoardSettings(
                            settings, onSetBoardTheme, onSetPieceTheme,
                            onSetMatchBoardToMaterialTheme
                        )
                        SettingsPage.ANIMATIONS -> AnimationSettings(
                            settings, onSetReducedMotion, onSetPieceGlideAnimation,
                            onSetPieceGlideSpeed, onSetSpringMotionIntensity,
                            onSetShowBoardCoordinates, onSetShowBestMoveArrows,
                            onSetSoundEnabled
                        )
                        SettingsPage.ENGINE -> EngineSettingsPage(
                            settings, deviceCapabilities, thermalBattery, effectiveLimits,
                            stockfishAvailability, onSelectProfile, onUpdateThreads,
                            onUpdateHash, onUpdateMultiPv, onUpdateLiveMoveTime,
                            onUpdateBatchMoveTime, onSetReviewSpeedMode, onSetReviewFixedDepth,
                            onImportBinary = {
                                binaryPicker.launch(arrayOf("*/*"))
                            },
                            onSetAutoThermalThrottle, onSetAutoBatteryThrottle
                        )
                        SettingsPage.CHANGELOG -> ChangelogSettingsPage()
                        SettingsPage.HUB -> Unit
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun SettingsDestination(page: SettingsPage, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val rookColors = LocalRookColors.current
    Surface(
        color = cs.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(rookColors.limeSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(page.icon, contentDescription = null, tint = rookColors.limeText)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(page.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    page.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AppearanceSettings(
    settings: EngineSettings,
    onTheme: (AppThemeMode) -> Unit,
    onFont: (AppFontFamily) -> Unit,
    onDynamic: (Boolean) -> Unit,
    onSplash: (Boolean) -> Unit,
    onMonitor: (Boolean) -> Unit
) {
    SettingsSection("App theme") {
        ChoiceChips(AppThemeMode.entries, settings.appThemeMode, AppThemeMode::label, onTheme)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ToggleRow(
                "Material You dynamic color",
                "Use colors from your wallpaper instead of Rook! Lime",
                settings.useDynamicColor,
                onDynamic
            )
        }
        ToggleRow(
            "Startup splash transition",
            "Show a brief branded fade when Rook! opens",
            settings.materialYouSplash,
            onSplash
        )
        ToggleRow(
            "Show Live Resource Monitor",
            "Keep CPU, GPU and RAM sparklines visible on the analysis screen",
            settings.showLiveResourceMonitor,
            onMonitor
        )
    }
    SettingsSection("Typography") {
        ChoiceChips(AppFontFamily.entries, settings.fontFamily, AppFontFamily::label, onFont)
        Text(
            settings.fontFamily.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BoardSettings(
    settings: EngineSettings,
    onBoardTheme: (BoardTheme) -> Unit,
    onPieceTheme: (PieceTheme) -> Unit,
    onMatchTheme: (Boolean) -> Unit
) {
    SettingsSection("Live preview") {
        ChessBoard(
            state = ChessRules.initialState(),
            boardTheme = settings.boardTheme,
            pieceTheme = settings.pieceTheme,
            matchBoardToMaterialTheme = settings.matchBoardToMaterialTheme,
            isFlipped = false,
            lastMove = null,
            lastMoveClassification = null,
            bestMoveUci = null,
            showBestMoveArrow = false,
            showCoordinates = false,
            onMovePlayed = {},
            modifier = Modifier.fillMaxWidth()
        )
    }
    SettingsSection("Board colors") {
        ToggleRow(
            "Match Board to Material Theme",
            "Use tonal app colors for board squares",
            settings.matchBoardToMaterialTheme,
            onMatchTheme
        )
        ChoiceChips(BoardTheme.entries, settings.boardTheme, BoardTheme::label, onBoardTheme)
    }
    SettingsSection("Piece style") {
        ChoiceChips(PieceTheme.entries, settings.pieceTheme, PieceTheme::label, onPieceTheme)
    }
}

@Composable
private fun AnimationSettings(
    settings: EngineSettings,
    onReducedMotion: (Boolean) -> Unit,
    onGlide: (Boolean) -> Unit,
    onGlideSpeed: (Float) -> Unit,
    onSpring: (Float) -> Unit,
    onCoordinates: (Boolean) -> Unit,
    onArrows: (Boolean) -> Unit,
    onSoundEnabled: (Boolean) -> Unit
) {
    SettingsSection("Motion") {
        ToggleRow("Reduced motion", "Use minimal animation", settings.reducedMotion, onReducedMotion)
        ToggleRow("Piece glide animation", "Animate board moves between squares", settings.pieceGlideAnimation, onGlide)
        LabeledSlider("Glide speed", settings.pieceGlideSpeed, 0.5f..1.5f) { onGlideSpeed(it) }
        LabeledSlider("Spring intensity", settings.springMotionIntensity, 0f..2f) { onSpring(it) }
    }
    SettingsSection("Board aids & sound") {
        ToggleRow("Coordinate labels", "Show rank and file labels", settings.showBoardCoordinates, onCoordinates)
        ToggleRow("Best-move arrows", "Show the engine's top move on the board", settings.showBestMoveArrows, onArrows)
        ToggleRow("Synthesized sound effects", "Play move, capture, castle, check, and mate sounds", settings.soundEnabled, onSoundEnabled)
        FilledTonalButton(onClick = { ChessSoundEffects.play(ChessSound.CAPTURE, enabled = true) }) {
            Text("Test sound")
        }
    }
}

@Composable
private fun EngineSettingsPage(
    settings: EngineSettings,
    capabilities: DeviceCapabilities,
    thermal: ThermalBatteryState,
    effective: EffectiveEngineLimits,
    availability: StockfishAvailability?,
    onProfile: (PerformanceProfile) -> Unit,
    onThreads: (Int) -> Unit,
    onHash: (Int) -> Unit,
    onMultiPv: (Int) -> Unit,
    onLiveTime: (Int) -> Unit,
    onBatchTime: (Int) -> Unit,
    onReviewSpeedMode: (ReviewSpeedMode) -> Unit,
    onReviewFixedDepth: (Int) -> Unit,
    onImportBinary: () -> Unit,
    onThermal: (Boolean) -> Unit,
    onBattery: (Boolean) -> Unit
) {
    val rookColors = LocalRookColors.current
    SettingsSection("Stockfish") {
        Text(
            if (availability?.isReadyToRun == true) "Stockfish is ready" else "Stockfish is unavailable",
            color = if (availability?.isReadyToRun == true) rookColors.success else MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            "Stockfish runs on CPU cores and RAM Hash (not GPU).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FilledTonalButton(onClick = onImportBinary) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
            Text(
                if (availability?.isReadyToRun == true) "Replace engine binary" else "Import engine binary",
                Modifier.padding(start = 8.dp)
            )
        }
    }
    SettingsSection("Game review speed") {
        ChoiceChips(ReviewSpeedMode.entries, settings.reviewSpeedMode, ReviewSpeedMode::label, onReviewSpeedMode)
        Text(
            settings.reviewSpeedMode.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (settings.reviewSpeedMode == ReviewSpeedMode.FIXED_DEPTH) {
            LabeledSlider(
                "Review depth · ${settings.reviewFixedDepth}",
                settings.reviewFixedDepth.toFloat(),
                10f..28f,
                steps = 17
            ) { onReviewFixedDepth(it.roundToInt()) }
        }
    }
    SettingsSection("Performance profile") {
        ChoiceChips(PerformanceProfile.entries, settings.performanceProfile, PerformanceProfile::label, onProfile)
        Text(settings.performanceProfile.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val maxThreads = capabilities.safeMaxThreads.coerceAtLeast(1)
        LabeledSlider("Threads · ${settings.threads}", settings.threads.toFloat(), 1f..maxThreads.toFloat()) {
            onThreads(it.roundToInt())
        }
        LabeledSlider("Hash size · ${settings.hashMb} MB", settings.hashMb.toFloat(), 16f..capabilities.safeMaxHashMb.coerceAtLeast(16).toFloat()) {
            onHash(((it / 16).roundToInt() * 16).coerceIn(16, capabilities.safeMaxHashMb.coerceAtLeast(16)))
        }
        LabeledSlider("MultiPV lines · ${settings.multiPv}", settings.multiPv.toFloat(), 1f..3f, steps = 1) {
            onMultiPv(it.roundToInt())
        }
        LabeledSlider("Live search · ${settings.liveMoveTimeMs} ms", settings.liveMoveTimeMs.toFloat(), 300f..6000f) {
            onLiveTime(((it / 100).roundToInt() * 100).coerceIn(300, 6000))
        }
        LabeledSlider("Game review · ${settings.batchMoveTimeMs} ms / ply", settings.batchMoveTimeMs.toFloat(), 150f..2000f) {
            onBatchTime(((it / 50).roundToInt() * 50).coerceIn(150, 2000))
        }
    }
    SettingsSection("Device guardrails") {
        Text("Thermal: ${thermal.thermalLabel} · Battery: ${thermal.batteryPercent}% · ${capabilities.availableRamMb}/${capabilities.totalRamMb} MB RAM")
        effective.throttleReason?.let { Text("Active: $it", color = MaterialTheme.colorScheme.tertiary) }
        ToggleRow("Thermal guardrail", "Reduce engine load when the device heats up", settings.autoThermalThrottle, onThermal)
        ToggleRow("Battery guardrail", "Throttle search while unplugged or in power saver", settings.autoBatteryThrottle, onBattery)
    }
}

@Composable
private fun ChangelogSettingsPage() {
    val cs = MaterialTheme.colorScheme
    val rookColors = LocalRookColors.current
    SettingsSection("Installed version") {
        Text(
            text = "Rook! v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelLarge,
            color = cs.onSurface
        )
    }
    RookChangelog.releases.forEach { release ->
        SettingsSection("v${release.version} · ${release.title}") {
            Text(
                text = release.date,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = rookColors.limeText
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                release.items.forEach { item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•", color = rookColors.limeText, fontWeight = FontWeight.Bold)
                        Text(item, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    val rookColors = LocalRookColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = rookColors.limeText)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceChips(
    values: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        values.forEach { value ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label(value)) }
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValue: (Float) -> Unit
) {
    val clamped = value.coerceIn(range)
    val sliderState = remember(range, steps) {
        SliderState(
            value = clamped,
            steps = steps,
            trackRange = range
        )
    }
    if (sliderState.value != clamped) {
        sliderState.value = clamped
    }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Slider(
            state = sliderState,
            onValueChange = { next ->
                sliderState.value = next
                onValue(next)
            }
        )
    }
}
