package com.rootlocalghost.rook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rootlocalghost.rook.ui.RookViewModel
import com.rootlocalghost.rook.ui.components.RookBrandMark
import com.rootlocalghost.rook.ui.screens.AnalysisScreen
import com.rootlocalghost.rook.ui.screens.SettingsScreen
import com.rootlocalghost.rook.ui.theme.RookTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: RookViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val thermalBattery by viewModel.thermalBattery.collectAsStateWithLifecycle()
            val effectiveLimits by viewModel.effectiveLimits.collectAsStateWithLifecycle()

            RookTheme(
                themeMode = settings.appThemeMode,
                fontFamily = settings.fontFamily,
                dynamicColor = settings.useDynamicColor,
                reducedMotionOverride = settings.reducedMotion
            ) {
                val navController = rememberNavController()
                val navigationMotion =
                    MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
                Box(Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = "analysis",
                        enterTransition = {
                            slideIntoContainer(
                                AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = navigationMotion
                            )
                        },
                        exitTransition = {
                            slideOutOfContainer(
                                AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = navigationMotion
                            )
                        },
                        popEnterTransition = {
                            slideIntoContainer(
                                AnimatedContentTransitionScope.SlideDirection.End,
                                animationSpec = navigationMotion
                            )
                        },
                        popExitTransition = {
                            slideOutOfContainer(
                                AnimatedContentTransitionScope.SlideDirection.End,
                                animationSpec = navigationMotion
                            )
                        }
                    ) {
                        composable("analysis") {
                            AnalysisScreen(
                                uiState = uiState,
                                settings = settings,
                                engineStatusFlow = viewModel.engineStatus,
                                engineStateFlow = viewModel.engineState,
                                effectiveLimits = effectiveLimits,
                                onOpenSettings = { navController.navigate("settings") },
                                onImportPgnText = viewModel::importPgnText,
                                onClearImportError = viewModel::clearImportError,
                                onSelectGame = viewModel::selectGame,
                                onSelectNode = { viewModel.selectNode(it) },
                                onFirst = viewModel::goFirst,
                                onPrev = viewModel::goPrev,
                                onNext = viewModel::goNext,
                                onLast = viewModel::goLast,
                                onFlipBoard = viewModel::flipBoard,
                                onToggleLiveEngine = viewModel::toggleLiveEngine,
                                onPlayBoardMove = viewModel::playBoardMove,
                                onPreviewPvMove = viewModel::previewPvMove,
                                onClearPvPreview = viewModel::clearPvPreview,
                                onStartBatchAnalysis = viewModel::startBatchAnalysis,
                                onCancelBatchAnalysis = viewModel::cancelBatchAnalysis,
                                onCycleThemeMode = viewModel::cycleThemeMode,
                                onToggleThreatArrow = viewModel::toggleThreatArrow,
                                onToggleAutoPlay = viewModel::toggleAutoPlay,
                                onShowFollowUp = viewModel::showFollowUp,
                                onLoadFen = viewModel::loadFen,
                                onSaveToLibrary = viewModel::saveCurrentToLibrary,
                                onLoadFromLibrary = viewModel::loadFromLibrary,
                                onDeleteFromLibrary = viewModel::deleteFromLibrary,
                                onStartRetryDrill = viewModel::startRetryDrill,
                                onRevealRetryBest = viewModel::revealRetryBest,
                                onNextRetryMistake = viewModel::nextRetryMistake,
                                onExitRetryDrill = viewModel::exitRetryDrill,
                                onSetBadgeFilter = viewModel::setBadgeFilter,
                                onRetryEngineInit = viewModel::retryEngineInit
                            )
                        }

                        composable("settings") {
                            SettingsScreen(
                                settings = settings,
                                deviceCapabilities = viewModel.deviceCapabilities,
                                thermalBattery = thermalBattery,
                                effectiveLimits = effectiveLimits,
                                stockfishAvailability = uiState.stockfishAvailability,
                                onBack = { navController.popBackStack() },
                                onSelectProfile = viewModel::selectPerformanceProfile,
                                onUpdateThreads = viewModel::updateCustomThreads,
                                onUpdateHash = viewModel::updateCustomHash,
                                onUpdateMultiPv = viewModel::updateMultiPv,
                                onUpdateLiveMoveTime = viewModel::updateLiveMoveTime,
                                onUpdateBatchMoveTime = viewModel::updateBatchMoveTime,
                                onImportStockfishBinary = viewModel::importStockfishBinary,
                                onSetAutoThermalThrottle = viewModel::setAutoThermalThrottle,
                                onSetAutoBatteryThrottle = viewModel::setAutoBatteryThrottle,
                                onSetBoardTheme = viewModel::setBoardTheme,
                                onSetPieceTheme = viewModel::setPieceTheme,
                                onSetMatchBoardToMaterialTheme = viewModel::setMatchBoardToMaterialTheme,
                                onSetShowBoardCoordinates = viewModel::setShowBoardCoordinates,
                                onSetShowBestMoveArrows = viewModel::setShowBestMoveArrows,
                                onSetPieceGlideAnimation = viewModel::setPieceGlideAnimation,
                                onSetPieceGlideSpeed = viewModel::setPieceGlideSpeed,
                                onSetSpringMotionIntensity = viewModel::setSpringMotionIntensity,
                                onSetAppThemeMode = viewModel::setAppThemeMode,
                                onSetFontFamily = viewModel::setFontFamily,
                                onSetReviewSpeedMode = viewModel::setReviewSpeedMode,
                                onSetReviewFixedDepth = viewModel::setReviewFixedDepth,
                                onSetSoundEnabled = viewModel::setSoundEnabled,
                                onSetUseDynamicColor = viewModel::setUseDynamicColor,
                                onSetReducedMotion = viewModel::setReducedMotion,
                                onSetShowLiveResourceMonitor = viewModel::setShowLiveResourceMonitor,
                                onSetMaterialYouSplash = viewModel::setMaterialYouSplash
                            )
                        }
                    }
                    StartupSplashOverlay(
                        enabled = settings.materialYouSplash,
                        reducedMotion = settings.reducedMotion,
                        useDynamicColor = settings.useDynamicColor
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StartupSplashOverlay(
    enabled: Boolean,
    reducedMotion: Boolean,
    useDynamicColor: Boolean
) {
    var visible by rememberSaveable { mutableStateOf(enabled) }
    var started by rememberSaveable { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (started || reducedMotion) 1f else 0.84f,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "splash-logo-scale"
    )
    LaunchedEffect(Unit) {
        started = true
        if (visible) {
            delay(if (reducedMotion) 0 else 280)
            visible = false
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.fillMaxSize(),
        enter = fadeIn(tween(if (reducedMotion) 0 else 100)),
        exit = fadeOut(tween(if (reducedMotion) 0 else 200))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
            ) {
                RookBrandMark(
                    useDynamicColor = useDynamicColor,
                    modifier = Modifier.size(116.dp),
                    contentDescription = null
                )
                Text(
                    text = "Rook!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
