package com.rootlocalghost.rook.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rootlocalghost.rook.RookApplication
import com.rootlocalghost.rook.domain.chess.ChessRules
import com.rootlocalghost.rook.domain.chess.GameAccuracy
import com.rootlocalghost.rook.domain.chess.GameReviewAnalysis
import com.rootlocalghost.rook.domain.model.GameState
import com.rootlocalghost.rook.domain.model.ImmutableSnapshotList
import com.rootlocalghost.rook.domain.model.Move
import com.rootlocalghost.rook.domain.model.MoveEval
import com.rootlocalghost.rook.domain.model.MoveNode
import com.rootlocalghost.rook.domain.model.PgnGame
import com.rootlocalghost.rook.domain.pgn.PgnParser
import com.rootlocalghost.rook.data.GameLibraryRepository
import com.rootlocalghost.rook.data.SavedGamesRepository
import com.rootlocalghost.rook.data.SavedLibraryEntry
import com.rootlocalghost.rook.data.SavedPgnReview
import com.rootlocalghost.rook.domain.model.MoveClassification
import com.rootlocalghost.rook.domain.model.PieceColor
import com.rootlocalghost.rook.engine.ReviewSpeedMode
import com.rootlocalghost.rook.engine.AppFontFamily
import com.rootlocalghost.rook.engine.AppThemeMode
import com.rootlocalghost.rook.engine.BoardTheme
import com.rootlocalghost.rook.engine.DeviceCapabilities
import com.rootlocalghost.rook.engine.DeviceCapabilitiesProvider
import com.rootlocalghost.rook.engine.EffectiveEngineLimits
import com.rootlocalghost.rook.engine.EngineRunnerState
import com.rootlocalghost.rook.engine.EngineSettings
import com.rootlocalghost.rook.engine.PerformanceProfile
import com.rootlocalghost.rook.engine.PieceTheme
import com.rootlocalghost.rook.engine.PvLine
import com.rootlocalghost.rook.engine.StockfishAvailability
import com.rootlocalghost.rook.engine.ThermalBatteryState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class BatchAnalysisProgress(
    val isRunning: Boolean = false,
    val completedPlies: Int = 0,
    val totalPlies: Int = 0,
    val pausedReason: String? = null,
    val message: String? = null
)

@Immutable
data class PvPreviewState(
    val pvLineIndex: Int,
    val moveIndex: Int,
    val san: String,
    val state: GameState,
    val lastMove: Move?
)

@Immutable
data class RetryDrillState(
    val mistakeNodeIds: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val sideFilter: PieceColor? = null,
    val feedback: String? = null,
    val solvedCurrent: Boolean = false,
    val showBestArrow: Boolean = false
) {
    val total: Int get() = mistakeNodeIds.size
    val isComplete: Boolean get() = currentIndex >= mistakeNodeIds.size
}

@Immutable
data class AnalysisUiState(
    val games: ImmutableSnapshotList<PgnGame> = ImmutableSnapshotList.empty(),
    val selectedGameIndex: Int = 0,
    val currentNodeId: String = "",
    val currentNode: MoveNode? = null,
    val isFlipped: Boolean = false,
    val liveEngineEnabled: Boolean = true,
    val isImportingPgn: Boolean = false,
    val importError: String? = null,
    val pvPreview: PvPreviewState? = null,
    val batchProgress: BatchAnalysisProgress = BatchAnalysisProgress(),
    val stockfishAvailability: StockfishAvailability? = null,
    val gameAccuracies: ImmutableSnapshotList<GameAccuracy?> = ImmutableSnapshotList.empty(),
    val reviewError: String? = null,
    val threatMoveUci: String? = null,
    val isAutoPlaying: Boolean = false,
    val isPlayingFollowUp: Boolean = false,
    val retryDrill: RetryDrillState? = null,
    val libraryEntries: ImmutableSnapshotList<SavedLibraryEntry> = ImmutableSnapshotList.empty(),
    val badgeFilter: MoveClassification? = null
) {
    val activeGame: PgnGame? get() = games.getOrNull(selectedGameIndex)
    val displayedState: GameState
        get() = pvPreview?.state ?: currentNode?.stateAfter ?: ChessRules.initialState()
    val displayedLastMove: Move?
        get() = pvPreview?.lastMove ?: currentNode?.move
}

class RookViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        private const val TAG = "RookViewModel"
    }


    private val app = application as RookApplication
    private val settingsRepo = app.settingsRepository
    private val locator = app.binaryLocator
    private val engineRunner = app.engineRunner
    private val savedGamesRepository = SavedGamesRepository(application)
    private val libraryRepository = GameLibraryRepository(application)
    private val thermalMonitor = app.thermalBatteryMonitor

    val deviceCapabilities: DeviceCapabilities = app.deviceCapabilities
    val settings: StateFlow<EngineSettings> = settingsRepo.settings
    val thermalBattery: StateFlow<ThermalBatteryState> = thermalMonitor.state
    val engineState: StateFlow<EngineRunnerState> = engineRunner.state
    val engineStatus = engineRunner.state
        .map { it.status to it.statusDetail }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            engineRunner.state.value.status to engineRunner.state.value.statusDetail
        )

    val effectiveLimits: StateFlow<EffectiveEngineLimits> = combine(
        settings,
        thermalBattery
    ) { s, tb ->
        DeviceCapabilitiesProvider.computeEffectiveLimits(s, deviceCapabilities, tb)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DeviceCapabilitiesProvider.computeEffectiveLimits(
            settings.value,
            deviceCapabilities,
            thermalBattery.value
        )
    )

    private val _uiState = MutableStateFlow(AnalysisUiState())
    val uiState: StateFlow<AnalysisUiState> = _uiState

    private val engineExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, error ->
        Log.e(TAG, "Uncaught engine coroutine failure", error)
        _uiState.update {
            it.copy(
                reviewError = "Engine failure: ${error.message ?: error.javaClass.simpleName}",
                batchProgress = it.batchProgress.copy(isRunning = false)
            )
        }
    }

    private var liveAnalysisJob: Job? = null
    private var batchAnalysisJob: Job? = null
    private var autoPlayJob: Job? = null
    private var followUpJob: Job? = null
    private var threatJob: Job? = null
    private var importedPgnText: String? = null

    init {
        refreshEngineAvailabilities()
        loadLibrary()
        restoreSavedReview()
    }

    private fun restoreSavedReview() {
        viewModelScope.launch(engineExceptionHandler) {
            val savedReview = try {
                savedGamesRepository.load()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e(TAG, "Failed to load saved game review", error)
                _uiState.update {
                    it.copy(reviewError = "Could not load the saved game review: ${error.message}")
                }
                null
            }
            if (savedReview != null) {
                try {
                    val parsed = withContext(Dispatchers.Default) {
                        PgnParser.parseGames(savedReview.pgnText)
                    }
                    if (parsed.isNotEmpty()) {
                        importedPgnText = savedReview.pgnText
                        val restoredGames = withContext(Dispatchers.Default) {
                            parsed.mapIndexed { index, game ->
                                restoreGameAnnotations(game, savedReview.games.getOrNull(index))
                            }
                        }
                        val selectedIndex = savedReview.selectedGameIndex
                            .coerceIn(0, restoredGames.lastIndex)
                        val selectedGame = restoredGames[selectedIndex]
                        val selectedNode = withContext(Dispatchers.Default) {
                            selectedGame.mainline().firstOrNull() ?: selectedGame.root
                        }
                        _uiState.update {
                            it.copy(
                                games = ImmutableSnapshotList.copyOf(restoredGames),
                                selectedGameIndex = selectedIndex,
                                currentNodeId = selectedNode.id,
                                currentNode = selectedNode,
                                gameAccuracies = ImmutableSnapshotList.copyOf(restoredGames.indices.map { gameIndex ->
                                    savedReview.games.getOrNull(gameIndex)?.accuracy
                                })
                            )
                        }
                        if (selectedNode.eval == null) triggerLiveAnalysisIfEnabled()
                        return@launch
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.e(TAG, "Failed to restore saved PGN review", error)
                    _uiState.update {
                        it.copy(reviewError = "Could not restore the saved game: ${error.message}")
                    }
                }
            }

        }
    }

    fun refreshEngineAvailabilities() {
        val avail = locator.checkAvailability(settings.value.customBinaryPath)
        _uiState.update { it.copy(stockfishAvailability = avail) }
    }

    fun importPgnText(rawText: String) {
        viewModelScope.launch(engineExceptionHandler) {
            _uiState.update { it.copy(isImportingPgn = true, importError = null) }

            val parsed = try {
                withContext(Dispatchers.Default) { PgnParser.parseGames(rawText) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse imported PGN", e)
                _uiState.update {
                    it.copy(isImportingPgn = false, importError = e.message ?: "Failed to parse PGN")
                }
                return@launch
            }

            if (parsed.isEmpty()) {
                _uiState.update {
                    it.copy(isImportingPgn = false, importError = "No valid chess games found in PGN")
                }
                return@launch
            }

            cancelTransientPlayback()
            cancelBatchAnalysis()
            batchAnalysisJob?.cancelAndJoin()
            val firstGame = parsed.first()
            // Always open newly loaded games at ply 0.
            val startNode = firstGame.root
            importedPgnText = rawText
            _uiState.update {
                it.copy(
                    games = ImmutableSnapshotList.copyOf(parsed),
                    selectedGameIndex = 0,
                    currentNodeId = startNode.id,
                    currentNode = startNode,
                    isImportingPgn = false,
                    importError = null,
                    pvPreview = null,
                    threatMoveUci = null,
                    retryDrill = null,
                    badgeFilter = null,
                    gameAccuracies = ImmutableSnapshotList.copyOf(List(parsed.size) { null }),
                    reviewError = null,
                    batchProgress = BatchAnalysisProgress()
                )
            }
            persistCurrentReview()
            triggerLiveAnalysisIfEnabled()
        }
    }

    fun clearImportError() {
        _uiState.update { it.copy(importError = null) }
    }

    fun selectGame(index: Int) {
        val game = _uiState.value.games.getOrNull(index) ?: return
        cancelTransientPlayback()
        cancelBatchAnalysis()
        val startNode = game.root
        _uiState.update {
            it.copy(
                selectedGameIndex = index,
                currentNodeId = startNode.id,
                currentNode = startNode,
                pvPreview = null,
                threatMoveUci = null,
                retryDrill = null,
                badgeFilter = null
            )
        }
        viewModelScope.launch(engineExceptionHandler) { persistCurrentReview() }
        triggerLiveAnalysisIfEnabled()
    }

    fun selectNode(node: MoveNode, fromAutoPlay: Boolean = false) {
        if (!fromAutoPlay) cancelTransientPlayback()
        _uiState.update {
            it.copy(
                currentNodeId = node.id,
                currentNode = node,
                pvPreview = null,
                threatMoveUci = null
            )
        }
        playNodeSound(node)
        if (settings.value.showThreatArrow) refreshThreatArrow()
        triggerLiveAnalysisIfEnabled()
    }

    fun goFirst() {
        val game = _uiState.value.activeGame ?: return
        selectNode(game.root)
    }

    fun goPrev() {
        val snapshot = _uiState.value
        val game = snapshot.activeGame ?: return
        val current = snapshot.currentNode ?: return
        val parentId = current.parentId ?: return
        viewModelScope.launch(engineExceptionHandler) {
            val parent = withContext(Dispatchers.Default) { game.findNode(parentId) } ?: return@launch
            if (_uiState.value.currentNodeId == current.id &&
                _uiState.value.selectedGameIndex == snapshot.selectedGameIndex
            ) {
                selectNode(parent)
            }
        }
    }

    fun goNext() {
        val current = _uiState.value.currentNode ?: return
        val next = current.children.firstOrNull() ?: return
        selectNode(next)
    }

    fun goLast() {
        val snapshot = _uiState.value
        val game = snapshot.activeGame ?: return
        viewModelScope.launch(engineExceptionHandler) {
            val last = withContext(Dispatchers.Default) {
                game.mainline().lastOrNull() ?: game.root
            }
            if (_uiState.value.selectedGameIndex == snapshot.selectedGameIndex) {
                selectNode(last)
            }
        }
    }

    fun flipBoard() {
        _uiState.update { it.copy(isFlipped = !it.isFlipped) }
    }

    fun toggleLiveEngine() {
        val next = !_uiState.value.liveEngineEnabled
        _uiState.update { it.copy(liveEngineEnabled = next) }
        if (next) {
            triggerLiveAnalysisIfEnabled()
        } else {
            liveAnalysisJob?.cancel()
            viewModelScope.launch(engineExceptionHandler) { engineRunner.stopSearch() }
        }
    }

    fun playBoardMove(move: Move) {
        val snapshot = _uiState.value
        val game = snapshot.activeGame ?: return
        val drill = snapshot.retryDrill
        if (drill != null && !drill.isComplete) {
            val mistakeNode = game.findNode(drill.mistakeNodeIds[drill.currentIndex])
            val parent = mistakeNode?.parentId?.let(game::findNode) ?: game.root
            val bestUci = parent.eval?.bestMoveUci
            val playedOriginalMistake = mistakeNode?.move?.uci.equals(move.uci, ignoreCase = true)
            val matchedBest = bestUci?.equals(move.uci, ignoreCase = true) == true
            when {
                matchedBest -> {
                    ChessSoundEffects.play(ChessSound.MOVE, settings.value.soundEnabled)
                    _uiState.update {
                        it.copy(
                            retryDrill = drill.copy(
                                solvedCurrent = true,
                                feedback = "Correct! You found the best move."
                            )
                        )
                    }
                }
                playedOriginalMistake -> {
                    ChessSoundEffects.play(ChessSound.CLICK, settings.value.soundEnabled)
                    _uiState.update {
                        it.copy(
                            retryDrill = drill.copy(
                                feedback = "That was the original mistake. Try another move."
                            )
                        )
                    }
                }
                else -> {
                    ChessSoundEffects.play(ChessSound.MOVE, settings.value.soundEnabled)
                    _uiState.update {
                        it.copy(
                            retryDrill = drill.copy(
                                solvedCurrent = true,
                                feedback = "Good try! Tap Show Best to compare with the engine line."
                            )
                        )
                    }
                }
            }
            return
        }

        val current = snapshot.currentNode ?: return
        val selectedGameIndex = snapshot.selectedGameIndex

        // Clear PV preview if active and play from current node
        val existingChild = current.children.firstOrNull { it.move == move }
        if (existingChild != null) {
            selectNode(existingChild)
            return
        }

        viewModelScope.launch(engineExceptionHandler) {
            val moveResult = withContext(Dispatchers.Default) {
                val state = current.stateAfter
                if (!ChessRules.isLegalMove(state, move)) {
                    null
                } else {
                    val historyMoves = collectMovesToNode(game.root, current.id) + move
                    val nextState = ChessRules.stateAfterHistory(game.root.stateAfter.fen, historyMoves)
                    val newNode = MoveNode(
                        id = "${current.id}_var_${current.children.size}_${current.ply + 1}",
                        ply = current.ply + 1,
                        move = move,
                        san = ChessRules.toSan(move, state),
                        stateAfter = nextState,
                        parentId = current.id
                    )
                    newNode to insertChildNode(game.root, current.id, newNode)
                }
            } ?: return@launch
            if (_uiState.value.currentNodeId != current.id ||
                _uiState.value.selectedGameIndex != selectedGameIndex
            ) {
                return@launch
            }

            val newNode = moveResult.first
            val updatedRoot = moveResult.second
            val updatedGames = _uiState.value.games.toMutableList()
            updatedGames[selectedGameIndex] = game.copy(root = updatedRoot)

            _uiState.update {
                it.copy(
                    games = ImmutableSnapshotList.copyOf(updatedGames),
                    currentNodeId = newNode.id,
                    currentNode = newNode,
                    pvPreview = null
                )
            }
            triggerLiveAnalysisIfEnabled()
        }
    }

    fun previewPvMove(pvLine: PvLine, moveIndex: Int) {
        val current = _uiState.value.currentNode ?: return
        val currentNodeId = current.id
        val existing = _uiState.value.pvPreview
        if (existing != null &&
            existing.pvLineIndex == pvLine.multiPvIndex &&
            existing.moveIndex == moveIndex
        ) {
            _uiState.update { it.copy(pvPreview = null) }
            return
        }

        viewModelScope.launch(engineExceptionHandler) {
            val preview = withContext(Dispatchers.Default) {
                var state = current.stateAfter
                var lastMove: Move? = null
                var san = ""
                for (i in 0..moveIndex) {
                    val uci = pvLine.uciMoves.getOrNull(i) ?: break
                    val move = ChessRules.parseUciMove(uci, state) ?: break
                    san = ChessRules.toSan(move, state)
                    state = ChessRules.applyMove(state, move)
                    lastMove = move
                }
                lastMove?.let { Triple(state, it, san) }
            }
            if (_uiState.value.currentNodeId != currentNodeId) return@launch
            if (preview != null) {
                _uiState.update {
                    it.copy(
                        pvPreview = PvPreviewState(
                            pvLineIndex = pvLine.multiPvIndex,
                            moveIndex = moveIndex,
                            san = preview.third,
                            state = preview.first,
                            lastMove = preview.second
                        )
                    )
                }
            }
        }
    }

    fun clearPvPreview() {
        _uiState.update { it.copy(pvPreview = null) }
    }

    fun triggerLiveAnalysisIfEnabled() {
        if (!_uiState.value.liveEngineEnabled) return
        if (_uiState.value.batchProgress.isRunning) return

        val node = _uiState.value.currentNode ?: return
        val gameId = _uiState.value.activeGame?.id ?: return
        liveAnalysisJob?.cancel()
        liveAnalysisJob = viewModelScope.launch(engineExceptionHandler) {
            try {
                // Debounce rapid navigation so Stockfish does not restart on intermediate plies.
                delay(280)
                if (_uiState.value.currentNodeId != node.id) return@launch
                val terminalEval = GameReviewAnalysis.terminalEvaluation(node.stateAfter)
                if (terminalEval != null) {
                    updateNodeEval(gameId, node.id, terminalEval)
                    return@launch
                }

                val s = settings.value
                val limits = effectiveLimits.value
                if (!engineRunner.ensureStarted(s)) return@launch

                engineRunner.applyRuntimeOptions(s, limits.threads, limits.hashMb)
                val lines = engineRunner.analyzePosition(
                    fen = ChessRules.toFen(node.stateAfter),
                    gameState = node.stateAfter,
                    moveTimeMs = limits.liveMoveTimeMs,
                    multiPv = s.multiPv
                )
                val topEval = lines.firstOrNull()?.eval ?: return@launch
                val previousReview = _uiState.value.games
                    .firstOrNull { it.id == gameId }
                    ?.findNode(node.id)
                    ?.eval
                updateNodeEval(
                    gameId,
                    node.id,
                    topEval.copy(
                        classification = previousReview?.classification,
                        cpLoss = previousReview?.cpLoss,
                        isBestMove = previousReview?.isBestMove,
                        winProbabilityLoss = previousReview?.winProbabilityLoss
                    )
                )
                persistCurrentReview()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportEngineFailure("Live analysis failed", error)
            }
        }
    }

    fun startBatchAnalysis() {
        val state = _uiState.value
        val game = state.activeGame ?: return
        if (state.batchProgress.isRunning) return
        val selectedGameId = game.id
        liveAnalysisJob?.cancel()
        val pendingLiveJob = liveAnalysisJob
        _uiState.update {
            it.copy(
                reviewError = null,
                batchProgress = BatchAnalysisProgress(
                    isRunning = true,
                    message = "Preparing game review..."
                )
            )
        }
        batchAnalysisJob = viewModelScope.launch(engineExceptionHandler) {
            var pausedReason: String? = null
            try {
                val mainline = withContext(Dispatchers.Default) { game.mainline() }
                if (mainline.isEmpty()) {
                    _uiState.update { it.copy(batchProgress = BatchAnalysisProgress()) }
                    return@launch
                }
                _uiState.update {
                    it.copy(batchProgress = it.batchProgress.copy(totalPlies = mainline.size))
                }
                _uiState.update {
                    it.copy(batchProgress = it.batchProgress.copy(message = "Waiting for live analysis to stop..."))
                }
                pendingLiveJob?.join()
                val s = settings.value
                if (!engineRunner.ensureStarted(s)) {
                    throw IllegalStateException(engineRunner.state.value.statusDetail ?: "Stockfish is unavailable.")
                }
                if (!engineRunner.startNewGame()) {
                    throw IllegalStateException(engineRunner.state.value.statusDetail ?: "Stockfish could not start a new game.")
                }

                val initialLimits = effectiveLimits.value
                val speedMode = s.reviewSpeedMode
                val moveBudgetMs = when (speedMode) {
                    ReviewSpeedMode.FAST -> 180
                    ReviewSpeedMode.BALANCED -> 400
                    ReviewSpeedMode.FIXED_DEPTH -> initialLimits.batchMoveTimeMs
                }
                val fixedDepth = if (speedMode == ReviewSpeedMode.FIXED_DEPTH) s.reviewFixedDepth else null
                // Use at least MultiPV 2 during review so Great and Tricky gap detection works.
                val reviewMultiPv = s.multiPv.coerceAtLeast(2)
                engineRunner.applyRuntimeOptions(s, initialLimits.threads, initialLimits.hashMb)
                _uiState.update {
                    it.copy(batchProgress = it.batchProgress.copy(message = "Analyzing starting position..."))
                }
                var previousLines = evaluatePositionLines(game.root.stateAfter, moveBudgetMs, reviewMultiPv, fixedDepth)
                var previousEval = previousLines.firstOrNull()?.eval ?: MoveEval()
                var opponentBlunderedLast = false
                updateNodeEval(selectedGameId, game.root.id, previousEval)
                persistCurrentReview()

                for ((idx, node) in mainline.withIndex()) {
                    val limits = effectiveLimits.value
                    if (limits.pauseBatchAnalysis) {
                        pausedReason = limits.throttleReason ?: "Paused by thermal/battery guardrail"
                        break
                    }
                    _uiState.update {
                        it.copy(
                            batchProgress = it.batchProgress.copy(
                                message = "Analyzing move ${idx + 1} / ${mainline.size}..."
                            )
                        )
                    }

                    val currentLines = evaluatePositionLines(node.stateAfter, moveBudgetMs, reviewMultiPv, fixedDepth)
                    val currentEval = currentLines.firstOrNull()?.eval ?: continue
                    val secondBestCp = previousLines.getOrNull(1)?.eval?.centipawns
                    val move = node.move ?: continue
                    val mover = node.stateAfter.sideToMove.opposite
                    val isBook = com.rootlocalghost.rook.domain.chess.OpeningBook.isBookPosition(node.stateAfter.fen)
                    val classified = GameReviewAnalysis.classifyMove(
                        before = previousEval,
                        after = currentEval,
                        move = move,
                        mover = mover,
                        isBookMove = isBook,
                        secondBestCp = secondBestCp,
                        opponentBlunderedLast = opponentBlunderedLast
                    )
                    opponentBlunderedLast = classified.classification in setOf(
                        MoveClassification.MISTAKE,
                        MoveClassification.BLUNDER
                    )
                    updateNodeEval(selectedGameId, node.id, classified)
                    val updatedGame = _uiState.value.games.firstOrNull { it.id == selectedGameId }
                    val accuracy = updatedGame?.let {
                        withContext(Dispatchers.Default) {
                            GameReviewAnalysis.calculateAccuracy(it.mainline())
                        }
                    }
                    updateGameAccuracy(selectedGameId, accuracy)
                    previousLines = currentLines
                    previousEval = currentEval

                    _uiState.update {
                        it.copy(
                            batchProgress = it.batchProgress.copy(
                                completedPlies = idx + 1
                            )
                        )
                    }
                    persistCurrentReview()
                }

                _uiState.update { current ->
                    current.copy(
                        batchProgress = current.batchProgress.copy(
                            pausedReason = pausedReason,
                            message = if (pausedReason == null) "Game review complete." else null
                        )
                    )
                }
            } catch (error: CancellationException) {
                Log.i(TAG, "Game review cancelled")
                throw error
            } catch (error: Exception) {
                reportEngineFailure("Game review failed", error)
            } finally {
                val wasCancelled = !currentCoroutineContext().isActive
                val completedJob = currentCoroutineContext()[Job]
                withContext(NonCancellable) {
                    persistCurrentReview()
                    _uiState.update { current ->
                        current.copy(
                            batchProgress = current.batchProgress.copy(
                                isRunning = false,
                                pausedReason = if (wasCancelled) null else current.batchProgress.pausedReason,
                                message = if (wasCancelled) "Review cancelled." else current.batchProgress.message
                            )
                        )
                    }
                }
                if (batchAnalysisJob === completedJob) batchAnalysisJob = null
                if (_uiState.value.liveEngineEnabled && pausedReason == null) {
                    triggerLiveAnalysisIfEnabled()
                }
            }
        }
    }

    fun cancelBatchAnalysis() {
        val job = batchAnalysisJob ?: return
        _uiState.update {
            it.copy(batchProgress = it.batchProgress.copy(message = "Cancelling review..."))
        }
        job.cancel()
    }

    private suspend fun evaluatePositionLines(
        state: GameState,
        moveTimeMs: Int,
        multiPv: Int,
        fixedDepth: Int?
    ): List<PvLine> {
        withContext(Dispatchers.Default) {
            GameReviewAnalysis.terminalEvaluation(state)
        }?.let { eval ->
            return listOf(
                PvLine(
                    multiPvIndex = 1,
                    depth = 0,
                    selDepth = 0,
                    nodes = 0L,
                    nps = 0L,
                    eval = eval
                )
            )
        }
        val lines = engineRunner.analyzePosition(
            fen = withContext(Dispatchers.Default) { ChessRules.toFen(state) },
            gameState = state,
            moveTimeMs = moveTimeMs,
            multiPv = multiPv,
            fixedDepth = fixedDepth
        )
        return lines.ifEmpty {
            throw IllegalStateException(
                engineRunner.state.value.statusDetail
                    ?: "Stockfish returned no evaluation for ${state.fen}."
            )
        }
    }

    private suspend fun updateNodeEval(gameId: String, nodeId: String, eval: MoveEval) {
        val snapshot = _uiState.value
        val gameIndex = snapshot.games.indexOfFirst { it.id == gameId }
        if (gameIndex < 0) return
        val sourceRoot = snapshot.games[gameIndex].root
        val updatedRoot = withContext(Dispatchers.Default) {
            mapNode(sourceRoot) { node ->
                if (node.id == nodeId) node.copy(eval = eval) else node
            }
        }
        _uiState.update { state ->
            val currentIndex = state.games.indexOfFirst { it.id == gameId }
            if (currentIndex < 0 || state.games[currentIndex].root !== sourceRoot) {
                return@update state
            }
            val updatedGames = state.games.toMutableList()
            updatedGames[currentIndex] = updatedGames[currentIndex].copy(root = updatedRoot)
            state.copy(
                games = ImmutableSnapshotList.copyOf(updatedGames),
                currentNode = state.currentNode?.let { current ->
                    if (current.id == nodeId) current.copy(eval = eval) else current
                }
            )
        }
    }

    private fun updateGameAccuracy(gameId: String, accuracy: GameAccuracy?) {
        _uiState.update { state ->
            val gameIndex = state.games.indexOfFirst { it.id == gameId }
            if (gameIndex < 0) return@update state
            val accuracies = state.gameAccuracies.toMutableList().apply {
                while (size < state.games.size) add(null)
                this[gameIndex] = accuracy
            }
            state.copy(gameAccuracies = ImmutableSnapshotList.copyOf(accuracies))
        }
    }

    private suspend fun persistCurrentReview() {
        val pgn = importedPgnText ?: return
        val snapshot = _uiState.value
        if (snapshot.games.isEmpty()) return
        try {
            savedGamesRepository.save(
                pgnText = pgn,
                games = snapshot.games,
                selectedGameIndex = snapshot.selectedGameIndex,
                accuracies = snapshot.gameAccuracies
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e(TAG, "Failed to save game review", error)
            _uiState.update {
                it.copy(reviewError = "Could not save this game review: ${error.message}")
            }
        }
    }

    private fun restoreGameAnnotations(
        game: PgnGame,
        savedAnnotations: com.rootlocalghost.rook.data.SavedGameAnnotations?
    ): PgnGame {
        val savedEvals = savedAnnotations?.evaluations ?: return game
        val positions = listOf(game.root) + game.mainline()
        val evalsByNodeId = positions.mapIndexedNotNull { index, node ->
            savedEvals.getOrNull(index)?.let { node.id to it }
        }.toMap()
        val restoredRoot = mapNode(game.root) { node ->
            evalsByNodeId[node.id]?.let { node.copy(eval = it) } ?: node
        }
        return game.copy(root = restoredRoot)
    }

    private fun reportEngineFailure(message: String, error: Exception) {
        Log.e(TAG, message, error)
        _uiState.update {
            it.copy(
                reviewError = "$message: ${error.message ?: error.javaClass.simpleName}",
                batchProgress = it.batchProgress.copy(message = "Review stopped.")
            )
        }
    }

    private fun insertChildNode(root: MoveNode, parentId: String, child: MoveNode): MoveNode {
        return mapNode(root) { n ->
            if (n.id == parentId) n.copy(children = n.children + child) else n
        }
    }

    private fun collectMovesToNode(root: MoveNode, targetId: String): List<Move> {
        val path = mutableListOf<Move>()
        fun dfs(node: MoveNode): Boolean {
            if (node.id == targetId) return true
            for (child in node.children) {
                if (dfs(child)) {
                    child.move?.let { path.add(0, it) }
                    return true
                }
            }
            return false
        }
        dfs(root)
        return path
    }

    private fun mapNode(node: MoveNode, transform: (MoveNode) -> MoveNode): MoveNode {
        val mappedChildren = node.children.map { mapNode(it, transform) }
        return transform(node.copy(children = mappedChildren))
    }

    // Settings updates
    fun selectPerformanceProfile(profile: PerformanceProfile) {
        val (threads, hash, liveMs) = DeviceCapabilitiesProvider.defaultsForProfile(
            profile,
            deviceCapabilities
        )
        settingsRepo.update {
            if (profile == PerformanceProfile.CUSTOM) {
                it.copy(performanceProfile = profile)
            } else {
                it.copy(
                    performanceProfile = profile,
                    threads = threads,
                    hashMb = hash,
                    liveMoveTimeMs = liveMs
                )
            }
        }
        triggerLiveAnalysisIfEnabled()
    }

    fun updateCustomThreads(threads: Int) {
        settingsRepo.update {
            it.copy(performanceProfile = PerformanceProfile.CUSTOM, threads = threads)
        }
    }

    fun updateCustomHash(hashMb: Int) {
        settingsRepo.update {
            it.copy(performanceProfile = PerformanceProfile.CUSTOM, hashMb = hashMb)
        }
    }

    fun updateMultiPv(multiPv: Int) {
        settingsRepo.update { it.copy(multiPv = multiPv) }
    }

    fun updateLiveMoveTime(ms: Int) {
        settingsRepo.update {
            it.copy(performanceProfile = PerformanceProfile.CUSTOM, liveMoveTimeMs = ms)
        }
    }

    fun updateBatchMoveTime(ms: Int) {
        settingsRepo.update { it.copy(batchMoveTimeMs = ms) }
    }

    fun importStockfishBinary(uri: Uri) {
        viewModelScope.launch(engineExceptionHandler) {
            try {
                val file = locator.importStockfishBinaryFromUri(uri)
                if (file != null) {
                    settingsRepo.update { it.copy(customBinaryPath = file.absolutePath) }
                    refreshEngineAvailabilities()
                    engineRunner.shutdown()
                    triggerLiveAnalysisIfEnabled()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportEngineFailure("Stockfish import failed", error)
            }
        }
    }

    fun setAutoThermalThrottle(enabled: Boolean) {
        settingsRepo.update { it.copy(autoThermalThrottle = enabled) }
    }

    fun setAutoBatteryThrottle(enabled: Boolean) {
        settingsRepo.update { it.copy(autoBatteryThrottle = enabled) }
    }

    fun setBoardTheme(theme: BoardTheme) {
        settingsRepo.update { it.copy(boardTheme = theme) }
    }

    fun setPieceTheme(theme: PieceTheme) {
        settingsRepo.update { it.copy(pieceTheme = theme) }
    }

    fun setMatchBoardToMaterialTheme(enabled: Boolean) {
        settingsRepo.update { it.copy(matchBoardToMaterialTheme = enabled) }
    }

    fun setShowBoardCoordinates(enabled: Boolean) {
        settingsRepo.update { it.copy(showBoardCoordinates = enabled) }
    }

    fun setShowBestMoveArrows(enabled: Boolean) {
        settingsRepo.update { it.copy(showBestMoveArrows = enabled) }
    }

    fun setPieceGlideAnimation(enabled: Boolean) {
        settingsRepo.update { it.copy(pieceGlideAnimation = enabled) }
    }

    fun setPieceGlideSpeed(speed: Float) {
        settingsRepo.update { it.copy(pieceGlideSpeed = speed.coerceIn(0.5f, 1.5f)) }
    }

    fun setSpringMotionIntensity(intensity: Float) {
        settingsRepo.update {
            it.copy(springMotionIntensity = intensity.coerceIn(0f, 2f))
        }
    }

    fun setAppThemeMode(mode: AppThemeMode) {
        settingsRepo.update { it.copy(appThemeMode = mode) }
    }

    fun cycleThemeMode() {
        val modes = AppThemeMode.entries
        val next = modes[(modes.indexOf(settings.value.appThemeMode) + 1) % modes.size]
        setAppThemeMode(next)
    }

    fun setFontFamily(fontFamily: AppFontFamily) {
        settingsRepo.update { it.copy(fontFamily = fontFamily) }
    }

    fun setReviewSpeedMode(mode: ReviewSpeedMode) {
        settingsRepo.update {
            it.copy(
                reviewSpeedMode = mode,
                batchMoveTimeMs = if (mode.moveTimeMs > 0) mode.moveTimeMs else it.batchMoveTimeMs
            )
        }
    }

    fun setReviewFixedDepth(depth: Int) {
        settingsRepo.update { it.copy(reviewFixedDepth = depth.coerceIn(10, 28)) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        settingsRepo.update { it.copy(soundEnabled = enabled) }
        if (enabled) ChessSoundEffects.play(ChessSound.CLICK, enabled = true)
    }

    fun setInfiniteAnalysis(enabled: Boolean) {
        settingsRepo.update { it.copy(infiniteAnalysis = enabled) }
        triggerLiveAnalysisIfEnabled()
    }

    fun setBadgeFilter(classification: MoveClassification?) {
        _uiState.update {
            it.copy(badgeFilter = if (it.badgeFilter == classification) null else classification)
        }
    }

    fun toggleThreatArrow() {
        val next = !settings.value.showThreatArrow
        settingsRepo.update { it.copy(showThreatArrow = next) }
        if (next) {
            refreshThreatArrow()
        } else {
            threatJob?.cancel()
            _uiState.update { it.copy(threatMoveUci = null) }
        }
    }

    fun retryEngineInit() {
        viewModelScope.launch(engineExceptionHandler) {
            refreshEngineAvailabilities()
            engineRunner.shutdown()
            triggerLiveAnalysisIfEnabled()
        }
    }

    fun loadFen(fen: String) {
        val clean = fen.trim()
        if (clean.isEmpty()) return
        val state = runCatching { ChessRules.fromFen(clean) }.getOrElse {
            _uiState.update { it.copy(importError = "Invalid FEN string.") }
            return
        }
        val syntheticPgn = """[Event "FEN Position"]
[Site "Rook!"]
[White "White"]
[Black "Black"]
[FEN "${state.fen}"]
[SetUp "1"]
[Result "*"]

*"""
        importPgnText(syntheticPgn)
    }

    fun toggleAutoPlay() {
        if (_uiState.value.isAutoPlaying) {
            autoPlayJob?.cancel()
            _uiState.update { it.copy(isAutoPlaying = false) }
            return
        }
        cancelTransientPlayback()
        _uiState.update { it.copy(isAutoPlaying = true) }
        autoPlayJob = viewModelScope.launch(engineExceptionHandler) {
            try {
                while (true) {
                    delay(1200L)
                    val next = _uiState.value.currentNode?.children?.firstOrNull() ?: break
                    selectNode(next, fromAutoPlay = true)
                }
            } finally {
                _uiState.update { it.copy(isAutoPlaying = false) }
            }
        }
    }

    fun showFollowUp() {
        val node = _uiState.value.currentNode ?: return
        val pvMoves = node.eval?.pvUciMoves?.takeIf { it.isNotEmpty() }
            ?: engineRunner.state.value.pvLines.firstOrNull()?.uciMoves
            ?: return
        if (pvMoves.isEmpty()) return
        cancelTransientPlayback()
        _uiState.update { it.copy(isPlayingFollowUp = true) }
        followUpJob = viewModelScope.launch(engineExceptionHandler) {
            try {
                var state = node.stateAfter
                for (i in pvMoves.indices) {
                    val move = ChessRules.parseUciMove(pvMoves[i], state) ?: break
                    val san = ChessRules.toSan(move, state)
                    state = ChessRules.applyMove(state, move)
                    _uiState.update {
                        it.copy(
                            pvPreview = PvPreviewState(
                                pvLineIndex = 1,
                                moveIndex = i,
                                san = san,
                                state = state,
                                lastMove = move
                            )
                        )
                    }
                    ChessSoundEffects.play(ChessSound.MOVE, settings.value.soundEnabled)
                    delay(950L)
                }
            } finally {
                _uiState.update { it.copy(isPlayingFollowUp = false) }
            }
        }
    }

    fun startRetryDrill(sideFilter: PieceColor? = null) {
        val game = _uiState.value.activeGame ?: return
        val targets = game.mainline().filter { node ->
            val cls = node.eval?.classification
            val isBad = cls in setOf(MoveClassification.MISTAKE, MoveClassification.MISS, MoveClassification.BLUNDER)
            val mover = node.stateAfter.sideToMove.opposite
            isBad && (sideFilter == null || mover == sideFilter)
        }.map { it.id }
        if (targets.isEmpty()) {
            _uiState.update { it.copy(reviewError = "No mistakes, misses, or blunders found for this drill.") }
            return
        }
        cancelTransientPlayback()
        val drill = RetryDrillState(mistakeNodeIds = targets, currentIndex = 0, sideFilter = sideFilter)
        _uiState.update { it.copy(retryDrill = drill) }
        jumpToRetryNode(game, targets.first())
    }

    fun revealRetryBest() {
        _uiState.update { state ->
            state.copy(
                retryDrill = state.retryDrill?.copy(
                    showBestArrow = true,
                    feedback = "Showing the best move arrow on the board."
                )
            )
        }
    }

    fun nextRetryMistake() {
        val game = _uiState.value.activeGame ?: return
        val drill = _uiState.value.retryDrill ?: return
        val nextIdx = drill.currentIndex + 1
        if (nextIdx >= drill.mistakeNodeIds.size) {
            _uiState.update {
                it.copy(
                    retryDrill = drill.copy(
                        currentIndex = nextIdx,
                        feedback = "Drill complete! Great work.",
                        solvedCurrent = true
                    )
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                retryDrill = drill.copy(
                    currentIndex = nextIdx,
                    feedback = null,
                    solvedCurrent = false,
                    showBestArrow = false
                )
            )
        }
        jumpToRetryNode(game, drill.mistakeNodeIds[nextIdx])
    }

    fun exitRetryDrill() {
        _uiState.update { it.copy(retryDrill = null) }
    }

    fun saveCurrentToLibrary() {
        val game = _uiState.value.activeGame ?: return
        val pgn = importedPgnText ?: return
        viewModelScope.launch(engineExceptionHandler) {
            val entries = libraryRepository.saveEntry(
                title = "${game.headers.white} vs ${game.headers.black}",
                result = game.headers.result,
                date = game.headers.date,
                pgnText = pgn
            )
            _uiState.update { it.copy(libraryEntries = ImmutableSnapshotList.copyOf(entries)) }
        }
    }

    fun loadFromLibrary(entry: SavedLibraryEntry) {
        importPgnText(entry.pgnText)
    }

    fun deleteFromLibrary(id: String) {
        viewModelScope.launch(engineExceptionHandler) {
            val entries = libraryRepository.deleteEntry(id)
            _uiState.update { it.copy(libraryEntries = ImmutableSnapshotList.copyOf(entries)) }
        }
    }

    private fun loadLibrary() {
        viewModelScope.launch(engineExceptionHandler) {
            val entries = libraryRepository.loadAll()
            _uiState.update { it.copy(libraryEntries = ImmutableSnapshotList.copyOf(entries)) }
        }
    }

    private fun jumpToRetryNode(game: PgnGame, mistakeNodeId: String) {
        val mistakeNode = game.findNode(mistakeNodeId) ?: return
        val parent = mistakeNode.parentId?.let(game::findNode) ?: game.root
        val mover = parent.stateAfter.sideToMove
        _uiState.update {
            it.copy(
                currentNodeId = parent.id,
                currentNode = parent,
                isFlipped = mover == PieceColor.BLACK,
                pvPreview = null,
                threatMoveUci = null
            )
        }
    }

    private fun refreshThreatArrow() {
        val node = _uiState.value.currentNode ?: return
        val state = node.stateAfter
        if (state.isCheck || state.isCheckmate || state.isStalemate || state.isDraw) {
            _uiState.update { it.copy(threatMoveUci = null) }
            return
        }
        val parts = state.fen.split(' ').toMutableList()
        if (parts.size < 4) return
        parts[1] = if (parts[1] == "w") "b" else "w"
        parts[3] = "-"
        val flippedFen = parts.joinToString(" ")
        val flippedState = runCatching { ChessRules.fromFen(flippedFen) }.getOrNull() ?: return
        if (flippedState.isCheck) return

        threatJob?.cancel()
        threatJob = viewModelScope.launch(engineExceptionHandler) {
            if (_uiState.value.batchProgress.isRunning) return@launch
            if (!engineRunner.ensureStarted(settings.value)) return@launch
            val lines = engineRunner.analyzePosition(
                fen = flippedFen,
                gameState = flippedState,
                moveTimeMs = 200,
                multiPv = 1
            )
            val threat = lines.firstOrNull()?.uciMoves?.firstOrNull()
            if (_uiState.value.currentNodeId == node.id && settings.value.showThreatArrow) {
                _uiState.update { it.copy(threatMoveUci = threat) }
            }
        }
    }

    private fun cancelTransientPlayback() {
        autoPlayJob?.cancel()
        followUpJob?.cancel()
        threatJob?.cancel()
        _uiState.update { it.copy(isAutoPlaying = false, isPlayingFollowUp = false) }
    }

    private fun playNodeSound(node: MoveNode) {
        if (!settings.value.soundEnabled || node.move == null) return
        val sound = when {
            node.stateAfter.isCheckmate -> ChessSound.CHECKMATE
            node.stateAfter.isCheck -> ChessSound.CHECK
            node.san.startsWith("O-O") -> ChessSound.CASTLE
            'x' in node.san -> ChessSound.CAPTURE
            else -> ChessSound.MOVE
        }
        ChessSoundEffects.play(sound, enabled = true)
    }

    fun setUseDynamicColor(enabled: Boolean) {
        settingsRepo.update { it.copy(useDynamicColor = enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        settingsRepo.update { it.copy(reducedMotion = enabled) }
    }

    fun setShowLiveResourceMonitor(enabled: Boolean) {
        settingsRepo.update { it.copy(showLiveResourceMonitor = enabled) }
    }

    fun setMaterialYouSplash(enabled: Boolean) {
        settingsRepo.update { it.copy(materialYouSplash = enabled) }
    }

    override fun onCleared() {
        super.onCleared()
        liveAnalysisJob?.cancel()
        batchAnalysisJob?.cancel()
        autoPlayJob?.cancel()
        followUpJob?.cancel()
        threatJob?.cancel()
    }
}
