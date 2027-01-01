package com.rootlocalghost.rook.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LastPage
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FirstPage
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rootlocalghost.rook.domain.model.PgnGame
import com.rootlocalghost.rook.domain.model.ImmutableSnapshotList
import com.rootlocalghost.rook.engine.EffectiveEngineLimits
import com.rootlocalghost.rook.engine.EngineRunnerState
import com.rootlocalghost.rook.engine.EngineSettings
import com.rootlocalghost.rook.engine.EngineStatus
import com.rootlocalghost.rook.engine.PvLine
import com.rootlocalghost.rook.engine.ResourceMonitor
import com.rootlocalghost.rook.engine.ResourceUsageSnapshot
import com.rootlocalghost.rook.R
import com.rootlocalghost.rook.ui.AnalysisUiState
import com.rootlocalghost.rook.ui.PvPreviewState
import com.rootlocalghost.rook.data.SavedLibraryEntry
import com.rootlocalghost.rook.domain.chess.GameReviewAnalysis
import com.rootlocalghost.rook.domain.model.MoveClassification
import com.rootlocalghost.rook.domain.model.PieceColor
import com.rootlocalghost.rook.ui.components.ChessBoard
import com.rootlocalghost.rook.ui.components.EvalGraph
import com.rootlocalghost.rook.ui.components.EvaluationBar
import com.rootlocalghost.rook.ui.components.MoveListPanel
import com.rootlocalghost.rook.ui.components.RookBrandMark
import com.rootlocalghost.rook.ui.theme.LocalReducedMotion
import com.rootlocalghost.rook.ui.theme.LocalRookColors
import com.rootlocalghost.rook.ui.theme.rookMonoStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AnalysisScreen(
    uiState: AnalysisUiState,
    settings: EngineSettings,
    engineStatusFlow: StateFlow<Pair<EngineStatus, String?>>,
    engineStateFlow: StateFlow<EngineRunnerState>,
    effectiveLimits: EffectiveEngineLimits,
    onOpenSettings: () -> Unit,
    onImportPgnText: (String) -> Unit,
    onClearImportError: () -> Unit,
    onSelectGame: (Int) -> Unit,
    onSelectNode: (com.rootlocalghost.rook.domain.model.MoveNode) -> Unit,
    onFirst: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onLast: () -> Unit,
    onFlipBoard: () -> Unit,
    onToggleLiveEngine: () -> Unit,
    onPlayBoardMove: (com.rootlocalghost.rook.domain.model.Move) -> Unit,
    onPreviewPvMove: (PvLine, Int) -> Unit,
    onClearPvPreview: () -> Unit,
    onStartBatchAnalysis: () -> Unit,
    onCancelBatchAnalysis: () -> Unit,
    onCycleThemeMode: () -> Unit = {},
    onToggleThreatArrow: () -> Unit = {},
    onToggleAutoPlay: () -> Unit = {},
    onShowFollowUp: () -> Unit = {},
    onLoadFen: (String) -> Unit = {},
    onSaveToLibrary: () -> Unit = {},
    onLoadFromLibrary: (SavedLibraryEntry) -> Unit = {},
    onDeleteFromLibrary: (String) -> Unit = {},
    onStartRetryDrill: (PieceColor?) -> Unit = {},
    onRevealRetryBest: () -> Unit = {},
    onNextRetryMistake: () -> Unit = {},
    onExitRetryDrill: () -> Unit = {},
    onSetBadgeFilter: (MoveClassification?) -> Unit = {},
    onRetryEngineInit: () -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val rookColors = LocalRookColors.current
    val engineStatus by engineStatusFlow.collectAsStateWithLifecycle()
    var showImportSheet by remember { mutableStateOf(false) }
    var showGameSelectorSheet by remember { mutableStateOf(false) }
    var showReportSheet by remember { mutableStateOf(false) }
    var showLibrarySheet by remember { mutableStateOf(false) }
    var importWasStarted by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    LaunchedEffect(uiState.isImportingPgn, uiState.importError) {
        if (uiState.isImportingPgn) {
            importWasStarted = true
        } else if (importWasStarted) {
            importWasStarted = false
            if (uiState.importError == null) showImportSheet = false
        }
    }

    val activeGame = uiState.activeGame
    val currentEval = uiState.currentNode?.eval
    val activeMainline by produceState(
        initialValue = ImmutableSnapshotList.empty<com.rootlocalghost.rook.domain.model.MoveNode>(),
        activeGame
    ) {
        value = ImmutableSnapshotList.copyOf(
            withContext(Dispatchers.Default) { activeGame?.mainline().orEmpty() }
        )
    }
    val canAnalyzeGame by remember {
        derivedStateOf { activeMainline.isNotEmpty() }
    }
    val useLiveEval = engineStatus.first == EngineStatus.ANALYZING && !uiState.batchProgress.isRunning
    val bestMoveUci = currentEval?.bestMoveUci.takeIf { uiState.pvPreview == null }
    val savedPvLine = currentEval?.takeIf { it.pvUciMoves.isNotEmpty() }?.let { eval ->
        PvLine(
            multiPvIndex = 1,
            depth = eval.depth,
            selDepth = eval.depth,
            nodes = 0,
            nps = 0,
            eval = eval,
            uciMoves = eval.pvUciMoves,
            sanMoves = eval.pvSanMoves
        )
    }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = cs.surface,
                    titleContentColor = cs.onSurface
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RookBrandMark(
                            useDynamicColor = settings.useDynamicColor,
                            modifier = Modifier.size(34.dp)
                        )
                        Column {
                            Text(
                                text = "Rook!",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1
                            )
                            val engineName by remember(engineStateFlow) {
                                engineStateFlow.map { it.engineName }.distinctUntilChanged()
                            }.collectAsStateWithLifecycle(initialValue = null)
                            Text(
                                text = engineName ?: "Stockfish NNUE",
                                style = rookMonoStyle(MaterialTheme.typography.labelSmall.fontSize),
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onCycleThemeMode) {
                        Icon(
                            imageVector = Icons.Rounded.Contrast,
                            contentDescription = "Switch theme mode (${settings.appThemeMode.label})",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = { showLibrarySheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmarks,
                            contentDescription = "Library and FEN",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = { showImportSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = "Import PGN",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (settings.showLiveResourceMonitor) {
                LiveResourceMonitorStrip()
            }

            // Engine missing/error or thermal throttle banner
            EngineAndThermalBanner(
                engineStatus = engineStatus.first,
                statusDetail = engineStatus.second,
                effectiveLimits = effectiveLimits,
                onOpenSettings = onOpenSettings,
                onRetry = onRetryEngineInit
            )

            // Retry Mistakes Drill banner
            uiState.retryDrill?.let { drill ->
                RetryDrillBanner(
                    drill = drill,
                    onRevealBest = onRevealRetryBest,
                    onNext = onNextRetryMistake,
                    onExit = onExitRetryDrill
                )
            }

            if (activeGame == null) {
                EmptyGamePrompt(onImport = { showImportSheet = true })
            } else {
            // PV preview indicator with M3 Expressive spatial expand/collapse
            val reducedMotion = LocalReducedMotion.current
            val motion = MaterialTheme.motionScheme
            AnimatedVisibility(
                visible = uiState.pvPreview != null,
                enter = if (reducedMotion) fadeIn(snap()) else fadeIn(motion.fastEffectsSpec()) + expandVertically(motion.defaultSpatialSpec()),
                exit = if (reducedMotion) fadeOut(snap()) else fadeOut(motion.fastEffectsSpec()) + shrinkVertically(motion.fastSpatialSpec())
            ) {
                uiState.pvPreview?.let { preview ->
                    PvPreviewBanner(
                        preview = preview,
                        onClear = onClearPvPreview
                    )
                }
            }

            val inDrill = uiState.retryDrill != null && uiState.retryDrill.isComplete.not()
            val drillShowBest = uiState.retryDrill?.showBestArrow == true
            val whitePlayer = playerName(activeGame.headers.white, "White")
            val blackPlayer = playerName(activeGame.headers.black, "Black")
            val material = remember(uiState.displayedState.fen) {
                GameReviewAnalysis.materialSummary(uiState.displayedState)
            }
            val topIsWhite = uiState.isFlipped
            val topPlayer = if (topIsWhite) whitePlayer else blackPlayer
            val bottomPlayer = if (topIsWhite) blackPlayer else whitePlayer
            val topElo = if (topIsWhite) activeGame.headers.whiteElo else activeGame.headers.blackElo
            val bottomElo = if (topIsWhite) activeGame.headers.blackElo else activeGame.headers.whiteElo
            val topAdv = if (topIsWhite) material.whiteAdvantage else -material.whiteAdvantage
            val bottomAdv = -topAdv
            val secondaryBestMoveUci by remember(engineStateFlow, uiState.pvPreview, inDrill) {
                engineStateFlow.map { st ->
                    if (uiState.pvPreview == null && !inDrill) {
                        st.pvLines.getOrNull(1)?.uciMoves?.firstOrNull()
                    } else null
                }.distinctUntilChanged()
            }.collectAsStateWithLifecycle(initialValue = null)
            val gameReport by produceState<com.rootlocalghost.rook.domain.chess.GameReport?>(
                initialValue = null,
                activeMainline
            ) {
                value = withContext(Dispatchers.Default) {
                    GameReviewAnalysis.buildReport(activeMainline)
                }
            }

            // Chessboard + Evaluation Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EvaluationBar(
                    eval = currentEval,
                    isFlipped = uiState.isFlipped,
                    engineStateFlow = engineStateFlow,
                    useLiveEval = useLiveEval,
                    modifier = Modifier.height(336.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.Start
                ) {
                    PlayerNameLabel(name = topPlayer, elo = topElo, isWhite = topIsWhite, materialAdvantage = topAdv)
                    ChessBoard(
                        state = uiState.displayedState,
                        boardTheme = settings.boardTheme,
                        pieceTheme = settings.pieceTheme,
                        matchBoardToMaterialTheme = settings.matchBoardToMaterialTheme,
                        isFlipped = uiState.isFlipped,
                        lastMove = uiState.displayedLastMove,
                        lastMoveClassification = if (uiState.pvPreview == null) {
                            currentEval?.classification
                        } else {
                            null
                        },
                        bestMoveUci = if (inDrill && !drillShowBest) null else bestMoveUci,
                        secondaryBestMoveUci = secondaryBestMoveUci,
                        threatMoveUci = if (inDrill) null else uiState.threatMoveUci,
                        suppressAnnotations = inDrill && !drillShowBest,
                        showCoordinates = settings.showBoardCoordinates,
                        showBestMoveArrow = settings.showBestMoveArrows,
                        animatePieceGlide = settings.pieceGlideAnimation,
                        pieceGlideSpeed = settings.pieceGlideSpeed,
                        springMotionIntensity = settings.springMotionIntensity,
                        onMovePlayed = onPlayBoardMove,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PlayerNameLabel(name = bottomPlayer, elo = bottomElo, isWhite = !topIsWhite, materialAdvantage = bottomAdv)
                }
            }

            // Navigation Controls
            NavigationControlBar(
                onFirst = onFirst,
                onPrev = onPrev,
                onNext = onNext,
                onLast = onLast,
                onFlipBoard = onFlipBoard,
                isAutoPlaying = uiState.isAutoPlaying,
                onToggleAutoPlay = onToggleAutoPlay,
                showThreatArrow = settings.showThreatArrow,
                onToggleThreatArrow = onToggleThreatArrow,
                isAnalyzingGame = uiState.batchProgress.isRunning,
                canAnalyzeGame = canAnalyzeGame,
                onAnalyzeGame = onStartBatchAnalysis,
                onCancelAnalyze = onCancelBatchAnalysis
            )

            // Coach Banner with animated Show Follow-Up button
            if (!inDrill) {
                val hasLivePv by remember(engineStateFlow) {
                    engineStateFlow.map { it.pvLines.firstOrNull()?.uciMoves?.isNotEmpty() == true }
                        .distinctUntilChanged()
                }.collectAsStateWithLifecycle(initialValue = false)
                val canFollowUp = (currentEval?.pvUciMoves?.isNotEmpty() == true) || hasLivePv
                CoachBanner(
                    message = GameReviewAnalysis.coachMessageFor(uiState.currentNode),
                    canShowFollowUp = canFollowUp,
                    isPlayingFollowUp = uiState.isPlayingFollowUp,
                    onShowFollowUp = onShowFollowUp
                )
            }

            // Key Moments quick-jump strip
            if (!inDrill) {
                KeyMomentsStrip(
                    mainline = activeMainline,
                    currentNodeId = uiState.currentNodeId,
                    onSelectNode = onSelectNode
                )
            }

            // Game Report shortcut + live engine toggle row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onToggleLiveEngine,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.liveEngineEnabled) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (uiState.liveEngineEnabled) "Live Engine On" else "Live Engine Off", style = MaterialTheme.typography.labelSmall)
                }

                if (gameReport != null) {
                    FilledTonalButton(
                        onClick = { showReportSheet = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Game Report", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Principal Variation (PV) Best-Line Preview
            PvLinesPanel(
                engineStateFlow = engineStateFlow,
                useLiveEval = useLiveEval,
                savedPvLine = savedPvLine,
                pvPreview = uiState.pvPreview,
                onPreviewMove = onPreviewPvMove
            )

            // Batch Full-Game Analysis Bar + Graph
            BatchAnalysisSection(
                uiState = uiState,
                mainline = activeMainline,
                onCancelBatch = onCancelBatchAnalysis,
                onSelectNode = onSelectNode,
                onOpenGameSelector = { showGameSelectorSheet = true }
            )

            // Move List & Variations (two-column White / Black layout)
            if (uiState.retryDrill == null || uiState.retryDrill.isComplete) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Moves",
                                style = MaterialTheme.typography.titleSmall,
                                color = cs.onSurface
                            )
                            uiState.badgeFilter?.let { filter ->
                                TextButton(
                                    onClick = { onSetBadgeFilter(null) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text("Clear: ${filter.label}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        MoveListPanel(
                            root = activeGame.root,
                            currentNodeId = uiState.currentNodeId,
                            onSelectNode = onSelectNode,
                            badgeFilter = uiState.badgeFilter
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showImportSheet) {
        PgnImportBottomSheet(
            isImporting = uiState.isImportingPgn,
            importError = uiState.importError,
            onDismiss = {
                onClearImportError()
                showImportSheet = false
            },
            onImportText = { text ->
                onImportPgnText(text)
                showImportSheet = false
            }
        )
    }

    if (showGameSelectorSheet && uiState.games.size > 1) {
        GameSelectorBottomSheet(
            games = uiState.games,
            selectedIndex = uiState.selectedGameIndex,
            onSelectGame = { idx ->
                onSelectGame(idx)
                showGameSelectorSheet = false
            },
            onDismiss = { showGameSelectorSheet = false }
        )
    }

    if (showReportSheet && activeGame != null) {
        val report = remember(activeMainline) { GameReviewAnalysis.buildReport(activeMainline) }
        if (report != null) {
            GameReportSheet(
                game = activeGame,
                report = report,
                onStartRetryDrill = onStartRetryDrill,
                onFilterBadge = onSetBadgeFilter,
                onDismiss = { showReportSheet = false }
            )
        }
    }

    if (showLibrarySheet) {
        LibraryAndFenSheet(
            entries = uiState.libraryEntries,
            hasActiveGame = activeGame != null,
            currentFen = uiState.currentNode?.stateAfter?.fen,
            onSaveCurrent = onSaveToLibrary,
            onLoadEntry = onLoadFromLibrary,
            onDeleteEntry = onDeleteFromLibrary,
            onLoadFen = onLoadFen,
            onDismiss = { showLibrarySheet = false }
        )
    }
}

@Composable
private fun EngineAndThermalBanner(
    engineStatus: EngineStatus,
    statusDetail: String?,
    effectiveLimits: EffectiveEngineLimits,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val showEngineIssue = engineStatus in listOf(
        EngineStatus.MISSING_BINARY,
        EngineStatus.ERROR
    )

    if (showEngineIssue) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(cs.errorContainer)
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = cs.onErrorContainer
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (engineStatus) {
                        EngineStatus.MISSING_BINARY -> "Stockfish binary not found"
                        else -> "Stockfish initialization issue"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onErrorContainer
                )
                statusDetail?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onErrorContainer
                    )
                }
            }
            TextButton(onClick = onRetry, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("Retry", color = cs.onErrorContainer, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "Setup",
                style = MaterialTheme.typography.labelLarge,
                color = cs.onErrorContainer,
                fontWeight = FontWeight.Bold
            )
        }
    } else if (effectiveLimits.throttleReason != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(cs.tertiaryContainer)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = cs.onTertiaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Throttled: ${effectiveLimits.throttleReason} (${effectiveLimits.threads}T)",
                style = MaterialTheme.typography.labelMedium,
                color = cs.onTertiaryContainer
            )
        }
    }
}

@Composable
private fun PvPreviewBanner(
    preview: PvPreviewState,
    onClear: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(cs.secondaryContainer)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Previewing PV line #${preview.pvLineIndex}: ${preview.san}",
            style = MaterialTheme.typography.labelMedium,
            color = cs.onSecondaryContainer
        )
        TextButton(onClick = onClear, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
            Text("Exit Preview", color = cs.onSecondaryContainer)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyGamePrompt(onImport: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val rookColors = LocalRookColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // M3 Expressive hero moment: decorative Cookie9Sided shape container.
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(rookColors.limeSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    tint = rookColors.limeText,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "No game loaded",
                style = MaterialTheme.typography.titleLarge,
                color = cs.onSurface
            )
            Text(
                text = "Import a PGN to review moves and engine evaluations.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onImport,
                colors = ButtonDefaults.buttonColors(
                    containerColor = rookColors.limeAccent,
                    contentColor = rookColors.onLime
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import PGN", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PlayerNameLabel(
    name: String,
    elo: String? = null,
    isWhite: Boolean = true,
    materialAdvantage: Int = 0
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    if (isWhite) androidx.compose.ui.graphics.Color(0xFFFAFAF7)
                    else androidx.compose.ui.graphics.Color(0xFF3E3B38)
                )
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        elo?.takeIf { it.isNotBlank() && it != "?" }?.let {
            Text(
                text = "($it)",
                style = rookMonoStyle(MaterialTheme.typography.labelSmall.fontSize),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (materialAdvantage > 0) {
            Text(
                text = "+$materialAdvantage",
                style = rookMonoStyle(MaterialTheme.typography.labelSmall.fontSize, FontWeight.Bold),
                color = LocalRookColors.current.limeText,
                maxLines = 1
            )
        }
    }
}

private fun playerName(name: String?, fallback: String): String =
    name?.trim()?.takeIf { it.isNotEmpty() && it !in setOf("?", "*", "-") } ?: fallback

@Composable
private fun LiveResourceMonitorStrip() {
    val context = LocalContext.current.applicationContext
    val resourceMonitor = remember(context) { ResourceMonitor(context) }
    var resourceUsage by remember { mutableStateOf<ResourceUsageSnapshot?>(null) }
    val resourceHistory = remember { mutableStateListOf<ResourceUsageSnapshot>() }

    LaunchedEffect(resourceMonitor) {
        withContext(Dispatchers.IO) { resourceMonitor.resetCpuBaseline() }
        while (isActive) {
            val sample = withContext(Dispatchers.IO) { resourceMonitor.sample() }
            resourceUsage = sample
            resourceHistory.add(sample)
            if (resourceHistory.size > 30) resourceHistory.removeAt(0)
            delay(1_000)
        }
    }

    ResourceUsageStatus(usage = resourceUsage, history = resourceHistory)
}

@Composable
private fun ResourceUsageStatus(
    usage: ResourceUsageSnapshot?,
    history: List<ResourceUsageSnapshot>
) {
    val cs = MaterialTheme.colorScheme
    val ramCeiling = history.mapNotNull { it.processPssMb }.maxOrNull()?.coerceAtLeast(1) ?: 1
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cs.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = usage?.formatCompact() ?: "CPU: N/A · GPU: N/A · RAM: N/A",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                usage?.thermalWarning?.let { warning ->
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.error,
                        maxLines = 1
                    )
                }
            }
            Column(
                modifier = Modifier.width(92.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ResourceSparkline(
                    label = "CPU",
                    values = history.map { it.cpuPercent?.div(100f) },
                    color = cs.primary
                )
                ResourceSparkline(
                    label = "RAM",
                    values = history.map { it.processPssMb?.toFloat()?.div(ramCeiling) },
                    color = cs.tertiary
                )
            }
        }
    }
}

@Composable
private fun ResourceSparkline(
    label: String,
    values: List<Float?>,
    color: androidx.compose.ui.graphics.Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(16.dp)
        ) {
            val validValues = values.mapIndexedNotNull { index, value ->
                value?.let { index to it.coerceIn(0f, 1f) }
            }
            if (validValues.isEmpty() || size.width <= 1f || size.height <= 1f) {
                return@Canvas
            }
            val path = Path()
            validValues.forEachIndexed { pointIndex, (sampleIndex, value) ->
                val x = if (values.size <= 1) size.width else {
                    sampleIndex * size.width / (values.size - 1)
                }
                val y = size.height - value * size.height
                if (pointIndex == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )
            val lastValue = validValues.last()
            val lastX = if (values.size <= 1) size.width else {
                lastValue.first * size.width / (values.size - 1)
            }
            drawCircle(
                color = color,
                radius = 2.dp.toPx(),
                center = Offset(
                    lastX,
                    size.height - lastValue.second * size.height
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NavigationControlBar(
    onFirst: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onLast: () -> Unit,
    onFlipBoard: () -> Unit,
    isAutoPlaying: Boolean = false,
    onToggleAutoPlay: () -> Unit = {},
    showThreatArrow: Boolean = false,
    onToggleThreatArrow: () -> Unit = {},
    isAnalyzingGame: Boolean,
    canAnalyzeGame: Boolean,
    onAnalyzeGame: () -> Unit,
    onCancelAnalyze: () -> Unit = {}
) {
    val rookColors = LocalRookColors.current
    val reducedMotion = LocalReducedMotion.current
    val motion = MaterialTheme.motionScheme
    val autoPlayRadius by animateDpAsState(
        targetValue = if (isAutoPlaying) 12.dp else 24.dp,
        animationSpec = if (reducedMotion) snap() else motion.fastSpatialSpec(),
        label = "autoplay-radius"
    )
    val threatRadius by animateDpAsState(
        targetValue = if (showThreatArrow) 12.dp else 24.dp,
        animationSpec = if (reducedMotion) snap() else motion.fastSpatialSpec(),
        label = "threat-radius"
    )
    val autoPlayBg by animateColorAsState(
        targetValue = if (isAutoPlaying) rookColors.limeAccent else MaterialTheme.colorScheme.secondaryContainer,
        animationSpec = if (reducedMotion) snap() else motion.fastEffectsSpec(),
        label = "autoplay-bg"
    )
    val threatBg by animateColorAsState(
        targetValue = if (showThreatArrow) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        animationSpec = if (reducedMotion) snap() else motion.fastEffectsSpec(),
        label = "threat-bg"
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalIconButton(onClick = onFirst) {
                Icon(Icons.Rounded.FirstPage, contentDescription = "First move")
            }
            FilledTonalIconButton(onClick = onPrev) {
                Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous move")
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(autoPlayRadius))
                    .background(autoPlayBg)
                    .clickable(onClick = onToggleAutoPlay)
                    .semantics {
                        contentDescription = if (isAutoPlaying) "Pause auto-play" else "Start auto-play"
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isAutoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (isAutoPlaying) rookColors.onLime else MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            FilledTonalIconButton(onClick = onNext) {
                Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next move")
            }
            FilledTonalIconButton(onClick = onLast) {
                Icon(Icons.AutoMirrored.Rounded.LastPage, contentDescription = "Last move")
            }
            FilledTonalIconButton(onClick = onFlipBoard) {
                Icon(
                    Icons.Rounded.FlipCameraAndroid,
                    contentDescription = "Flip board orientation"
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(threatRadius))
                    .background(threatBg)
                    .clickable(onClick = onToggleThreatArrow)
                    .semantics {
                        contentDescription = if (showThreatArrow) "Hide threat arrow" else "Show threat arrow"
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = if (showThreatArrow) rookColors.danger else MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        if (isAnalyzingGame) {
            OutlinedButton(
                onClick = onCancelAnalyze,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Stop Analysis")
            }
        } else {
            Button(
                onClick = onAnalyzeGame,
                enabled = canAnalyzeGame,
                colors = ButtonDefaults.buttonColors(
                    containerColor = rookColors.limeAccent,
                    contentColor = rookColors.onLime
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Analyze Game", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PvLinesPanel(
    engineStateFlow: StateFlow<EngineRunnerState>,
    useLiveEval: Boolean,
    savedPvLine: PvLine?,
    pvPreview: PvPreviewState?,
    onPreviewMove: (PvLine, Int) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val engineState by engineStateFlow.collectAsStateWithLifecycle()
    val pvLines = if (useLiveEval && engineState.pvLines.isNotEmpty()) {
        engineState.pvLines
    } else {
        listOfNotNull(savedPvLine)
    }
    if (pvLines.isEmpty()) return

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            pvLines.forEach { pv ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val evalBg by animateColorAsState(
                        targetValue = if ((pv.eval.centipawns ?: 0) >= 0 || (pv.eval.mateIn ?: 0) > 0) {
                            cs.primaryContainer
                        } else {
                            cs.surfaceContainerHighest
                        },
                        label = "pvEvalBg"
                    )
                    Text(
                        text = pv.eval.formatShort(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(evalBg)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )

                    Text(
                        text = "d${pv.depth}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        pv.sanMoves.forEachIndexed { idx, san ->
                            val isPreviewed = pvPreview?.pvLineIndex == pv.multiPvIndex &&
                                pvPreview.moveIndex == idx
                            Text(
                                text = san,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isPreviewed) FontWeight.Bold else FontWeight.Medium,
                                color = if (isPreviewed) cs.primary else cs.onSurface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isPreviewed) cs.primaryContainer else cs.surfaceContainerHigh
                                    )
                                    .clickable { onPreviewMove(pv, idx) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Optional WDL bar from top line if available (Stockfish / Lc0)
            pvLines.firstOrNull()?.wdl?.let { wdl ->
                Text(
                    text = "WDL: W ${wdl.winPct.toInt()}% • D ${wdl.drawPct.toInt()}% • L ${wdl.lossPct.toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BatchAnalysisSection(
    uiState: AnalysisUiState,
    mainline: List<com.rootlocalghost.rook.domain.model.MoveNode>,
    onCancelBatch: () -> Unit,
    onSelectNode: (com.rootlocalghost.rook.domain.model.MoveNode) -> Unit,
    onOpenGameSelector: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val game = uiState.activeGame ?: return
    val batch = uiState.batchProgress

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Game Evaluation",
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurface
                )
                if (uiState.games.size > 1) {
                    TextButton(
                        onClick = onOpenGameSelector,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Game ${uiState.selectedGameIndex + 1}/${uiState.games.size}")
                    }
                }
            }

            if (batch.isRunning) {
                OutlinedButton(
                    onClick = onCancelBatch,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Cancel (${batch.completedPlies}/${batch.totalPlies})")
                }
            }
        }

        if (batch.isRunning && batch.totalPlies > 0) {
            LinearWavyProgressIndicator(
                progress = {
                    (batch.completedPlies.toFloat() / batch.totalPlies.toFloat()).coerceIn(0f, 1f)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (batch.isRunning) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LoadingIndicator(modifier = Modifier.size(20.dp))
                Text(
                    text = batch.message ?: "Analyzing move ${batch.completedPlies} / ${batch.totalPlies}...",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }

        batch.pausedReason?.let { reason ->
            Text(
                text = "Batch analysis paused: $reason",
                style = MaterialTheme.typography.bodySmall,
                color = cs.error
            )
        }

        uiState.gameAccuracies.getOrNull(uiState.selectedGameIndex)?.let { accuracy ->
            Text(
                text = "Accuracy  White ${accuracy.white.toInt()}%  ·  Black ${accuracy.black.toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = cs.onSurfaceVariant
            )
        }

        uiState.reviewError?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = cs.error
            )
        }

        EvalGraph(
            mainline = remember(game.root, mainline) { listOf(game.root) + mainline },
            currentNodeId = uiState.currentNodeId,
            onSelectNode = onSelectNode
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PgnImportBottomSheet(
    isImporting: Boolean,
    importError: String?,
    onDismiss: () -> Unit,
    onImportText: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var pgnText by remember { mutableStateOf("") }
    var fileReadError by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            fileReadError = null
            coroutineScope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val maxBytes = 5 * 1024 * 1024
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val buffer = ByteArray(8192)
                            val out = java.io.ByteArrayOutputStream()
                            var total = 0
                            while (true) {
                                val read = stream.read(buffer)
                                if (read <= 0) break
                                total += read
                                if (total > maxBytes) {
                                    throw IllegalArgumentException("PGN file exceeds the 5 MB limit.")
                                }
                                out.write(buffer, 0, read)
                            }
                            out.toString(Charsets.UTF_8.name())
                        }
                    }
                }
                result.onSuccess { content ->
                    if (!content.isNullOrBlank()) {
                        onImportText(content)
                    } else {
                        fileReadError = "The selected file is empty."
                    }
                }.onFailure { error ->
                    fileReadError = error.message ?: "Could not read the selected file."
                }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Import PGN",
                style = MaterialTheme.typography.titleLarge
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = cm?.primaryClip?.getItemAt(0)?.text?.toString()
                        if (!clip.isNullOrBlank()) {
                            pgnText = clip
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clipboard")
                }

                FilledTonalButton(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick .pgn")
                }
            }

            OutlinedTextField(
                value = pgnText,
                onValueChange = { pgnText = it },
                label = { Text("Paste single or multi-game PGN") },
                minLines = 5,
                maxLines = 9,
                modifier = Modifier.fillMaxWidth()
            )

            (fileReadError ?: importError)?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onImportText(pgnText) },
                    enabled = pgnText.isNotBlank() && !isImporting
                ) {
                    Text(if (isImporting) "Parsing..." else "Import")
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GameSelectorBottomSheet(
    games: List<PgnGame>,
    selectedIndex: Int,
    onSelectGame: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Select Game (${games.size})",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((games.size * 68).coerceAtMost(360).dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(games, key = { idx, game -> "${game.id}_$idx" }) { idx, game ->
                    val selected = idx == selectedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) cs.primaryContainer else cs.surfaceContainerLow)
                            .clickable { onSelectGame(idx) }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. ${game.headers.white} vs ${game.headers.black}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) cs.onPrimaryContainer else cs.onSurface
                            )
                            Text(
                                text = "${game.headers.event} • ${game.headers.date} • ${game.headers.result}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
