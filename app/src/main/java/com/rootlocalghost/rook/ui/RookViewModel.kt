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
import com.rootlocalghost.rook.data.SavedGamesRepository
import com.rootlocalghost.rook.data.SavedPgnReview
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
    val reviewError: String? = null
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
    private var importedPgnText: String? = null

    init {
        refreshEngineAvailabilities()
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

            cancelBatchAnalysis()
            batchAnalysisJob?.cancelAndJoin()
            val firstGame = parsed.first()
            val startNode = firstGame.root.children.firstOrNull() ?: firstGame.root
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
        cancelBatchAnalysis()
        val startNode = game.root.children.firstOrNull() ?: game.root
        _uiState.update {
            it.copy(
                selectedGameIndex = index,
                currentNodeId = startNode.id,
                currentNode = startNode,
                pvPreview = null
            )
        }
        viewModelScope.launch(engineExceptionHandler) { persistCurrentReview() }
        triggerLiveAnalysisIfEnabled()
    }

    fun selectNode(node: MoveNode) {
        _uiState.update {
            it.copy(currentNodeId = node.id, currentNode = node, pvPreview = null)
        }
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
                delay(120)
                if (_uiState.value.currentNodeId != node.id) return@launch
                val terminalEval = GameReviewAnalysis.terminalEvaluation(node.stateAfter)
                if (terminalEval != null) {
                    updateNodeEval(gameId, node.id, terminalEval)
                    persistCurrentReview()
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
                val moveBudgetMs = initialLimits.batchMoveTimeMs
                engineRunner.applyRuntimeOptions(s, initialLimits.threads, initialLimits.hashMb)
                _uiState.update {
                    it.copy(batchProgress = it.batchProgress.copy(message = "Analyzing starting position..."))
                }
                var previousEval = evaluatePosition(game.root.stateAfter, moveBudgetMs)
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

                    val currentEval = evaluatePosition(node.stateAfter, moveBudgetMs)
                    val move = node.move ?: continue
                    val mover = node.stateAfter.sideToMove.opposite
                    val classified = GameReviewAnalysis.classifyMove(
                        before = previousEval,
                        after = currentEval,
                        move = move,
                        mover = mover,
                        isBookMove = game.headers.eco != null && node.ply <= 10
                    )
                    updateNodeEval(selectedGameId, node.id, classified)
                    val updatedGame = _uiState.value.games.firstOrNull { it.id == selectedGameId }
                    val accuracy = updatedGame?.let {
                        withContext(Dispatchers.Default) {
                            GameReviewAnalysis.calculateAccuracy(it.mainline())
                        }
                    }
                    updateGameAccuracy(selectedGameId, accuracy)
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

    private suspend fun evaluatePosition(state: GameState, moveTimeMs: Int): MoveEval {
        withContext(Dispatchers.Default) {
            GameReviewAnalysis.terminalEvaluation(state)
        }?.let { return it }
        val lines = engineRunner.analyzePosition(
            fen = withContext(Dispatchers.Default) { ChessRules.toFen(state) },
            gameState = state,
            moveTimeMs = moveTimeMs,
            multiPv = 1
        )
        return lines.firstOrNull()?.eval
            ?: throw IllegalStateException(
                engineRunner.state.value.statusDetail
                    ?: "Stockfish returned no evaluation for ${state.fen}."
            )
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

    fun setFontFamily(fontFamily: AppFontFamily) {
        settingsRepo.update { it.copy(fontFamily = fontFamily) }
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
    }
}
