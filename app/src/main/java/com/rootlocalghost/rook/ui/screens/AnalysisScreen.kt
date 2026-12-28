package com.rootlocalghost.rook.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FirstPage
import androidx.compose.material.icons.rounded.FlipCameraAndroid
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
import androidx.compose.material3.MaterialTheme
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
import com.rootlocalghost.rook.ui.components.ChessBoard
import com.rootlocalghost.rook.ui.components.EvalGraph
import com.rootlocalghost.rook.ui.components.EvaluationBar
import com.rootlocalghost.rook.ui.components.MoveListPanel
import com.rootlocalghost.rook.ui.components.RookBrandMark
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.StateFlow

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
    onCancelBatchAnalysis: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val engineStatus by engineStatusFlow.collectAsStateWithLifecycle()
    var showImportSheet by remember { mutableStateOf(false) }
    var showGameSelectorSheet by remember { mutableStateOf(false) }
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
                            Text(
                                text = "Stockfish NNUE",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showImportSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = "Import PGN",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings"
                        )
                    }
                    FilledTonalButton(
                        onClick = onToggleLiveEngine,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.semantics(mergeDescendants = true) {
                            contentDescription = if (uiState.liveEngineEnabled) {
                                "Live engine on. Turn off"
                            } else {
                                "Live engine off. Turn on"
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (uiState.liveEngineEnabled) {
                                Icons.Rounded.Stop
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (uiState.liveEngineEnabled) "On" else "Off")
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
                onOpenSettings = onOpenSettings
            )

            if (activeGame == null) {
                EmptyGamePrompt(onImport = { showImportSheet = true })
            } else {
            // PV preview indicator
            AnimatedVisibility(visible = uiState.pvPreview != null) {
                uiState.pvPreview?.let { preview ->
                    PvPreviewBanner(
                        preview = preview,
                        onClear = onClearPvPreview
                    )
                }
            }

            val whitePlayer = playerName(activeGame.headers.white, "White")
            val blackPlayer = playerName(activeGame.headers.black, "Black")
            val topPlayer = if (uiState.isFlipped) whitePlayer else blackPlayer
            val bottomPlayer = if (uiState.isFlipped) blackPlayer else whitePlayer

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
                    modifier = Modifier.height(320.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PlayerNameLabel(topPlayer)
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
                        bestMoveUci = bestMoveUci,
                        showCoordinates = settings.showBoardCoordinates,
                        showBestMoveArrow = settings.showBestMoveArrows,
                        animatePieceGlide = settings.pieceGlideAnimation,
                        pieceGlideSpeed = settings.pieceGlideSpeed,
                        springMotionIntensity = settings.springMotionIntensity,
                        onMovePlayed = onPlayBoardMove,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PlayerNameLabel(bottomPlayer)
                }
            }

            // Navigation Controls
            NavigationControlBar(
                onFirst = onFirst,
                onPrev = onPrev,
                onNext = onNext,
                onLast = onLast,
                onFlipBoard = onFlipBoard,
                isAnalyzingGame = uiState.batchProgress.isRunning,
                canAnalyzeGame = canAnalyzeGame,
                onAnalyzeGame = onStartBatchAnalysis
            )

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

            // Move List & Variations
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Moves",
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onSurface,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    MoveListPanel(
                        root = activeGame.root,
                        currentNodeId = uiState.currentNodeId,
                        onSelectNode = onSelectNode
                    )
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
}

@Composable
private fun EngineAndThermalBanner(
    engineStatus: EngineStatus,
    statusDetail: String?,
    effectiveLimits: EffectiveEngineLimits,
    onOpenSettings: () -> Unit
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

@Composable
private fun EmptyGamePrompt(onImport: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "No game loaded",
                style = MaterialTheme.typography.titleMedium,
                color = cs.onSurface
            )
            Text(
                text = "Import a PGN to review moves and engine evaluations.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            FilledTonalButton(onClick = onImport) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import PGN")
            }
        }
    }
}

@Composable
private fun PlayerNameLabel(name: String) {
    Text(
        text = name,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    )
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
    isAnalyzingGame: Boolean,
    canAnalyzeGame: Boolean,
    onAnalyzeGame: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availableWidth = maxWidth
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                FilledTonalIconButton(onClick = onFirst) {
                    Icon(Icons.Rounded.FirstPage, contentDescription = "First move")
                }
                FilledTonalIconButton(onClick = onPrev) {
                    Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous move")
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
            }

            if (!isAnalyzingGame) {
                when {
                    availableWidth >= 332.dp -> FilledTonalButton(
                        onClick = onAnalyzeGame,
                        enabled = canAnalyzeGame,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        modifier = Modifier
                            .widthIn(max = (availableWidth - 240.dp).coerceAtLeast(48.dp))
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            "Analyze Game",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    availableWidth >= 300.dp -> FilledTonalButton(
                        onClick = onAnalyzeGame,
                        enabled = canAnalyzeGame,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        modifier = Modifier
                            .widthIn(max = (availableWidth - 240.dp).coerceAtLeast(48.dp))
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            "Analyze",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    else -> FilledTonalIconButton(
                        onClick = onAnalyzeGame,
                        enabled = canAnalyzeGame,
                        modifier = Modifier.semantics {
                            contentDescription = "Analyze Game"
                        }
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    }
                }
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
            Text(
                text = batch.message ?: "Analyzing move ${batch.completedPlies} / ${batch.totalPlies}...",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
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
