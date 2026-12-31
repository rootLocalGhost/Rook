package com.rootlocalghost.rook.engine

import android.content.Context
import android.os.Process as AndroidProcess
import android.system.Os
import android.system.OsConstants
import android.util.Log
import androidx.compose.runtime.Immutable
import com.rootlocalghost.rook.domain.chess.ChessRules
import com.rootlocalghost.rook.domain.model.GameState
import com.rootlocalghost.rook.domain.model.ImmutableSnapshotList
import com.rootlocalghost.rook.domain.model.MoveEval
import com.rootlocalghost.rook.domain.model.PieceColor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview

@Immutable
data class EngineRunnerState(
    val status: EngineStatus = EngineStatus.IDLE,
    val statusDetail: String? = null,
    val engineName: String? = null,
    val pvLines: ImmutableSnapshotList<PvLine> = ImmutableSnapshotList.empty()
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class UciEngineRunner(
    private val context: Context,
    private val locator: EngineBinaryLocator
) {
    companion object {
        private const val TAG = "UciEngineRunner"
    }

    private val exceptionHandler = CoroutineExceptionHandler { _, error ->
        Log.e(TAG, "Uncaught Stockfish coroutine failure", error)
        _state.value = EngineRunnerState(
            status = EngineStatus.ERROR,
            statusDetail = "Stockfish background failure: ${error.message ?: error.javaClass.simpleName}"
        )
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val uciMutex = Mutex()

    private val _state = MutableStateFlow(EngineRunnerState())
    val state: StateFlow<EngineRunnerState> = _state.asStateFlow()
    private val pvUpdateSignal = MutableStateFlow(0L)

    private var process: Process? = null
    private var writer: BufferedWriter? = null
    private var readerJob: Job? = null

    private var uciOkDeferred: CompletableDeferred<Boolean>? = null
    private var readyOkDeferred: CompletableDeferred<Boolean>? = null
    private var bestMoveDeferred: CompletableDeferred<String?>? = null
    @Volatile
    private var engineName: String? = null
    @Volatile
    private var acceptingSearchInfo = false
    private val searchGeneration = java.util.concurrent.atomic.AtomicLong(0L)
    @Volatile
    private var activeSearchGen = 0L

    private val currentPvMap = ConcurrentHashMap<Int, PvLine>()
    @Volatile
    private var currentFenState: GameState = ChessRules.initialState()
    @Volatile
    private var currentSideToMove: PieceColor = PieceColor.WHITE
    private val recentProcessOutput = ArrayDeque<String>(32)

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            pvUpdateSignal
                .drop(1)
                .sample(260L)
                .map {
                    if (!acceptingSearchInfo) null else snapshotPvLines()
                }
                .flowOn(Dispatchers.Default)
                .collect { lines ->
                    if (lines != null) publishPvLines(lines)
                }
        }
    }

    suspend fun ensureStarted(settings: EngineSettings): Boolean = withContext(Dispatchers.IO) {
        uciMutex.withLock {
            val availability = locator.checkAvailability(settings.customBinaryPath)

            if (!availability.isReadyToRun) {
                stopProcessInternal()
                _state.value = EngineRunnerState(
                    status = EngineStatus.MISSING_BINARY,
                    statusDetail = availability.diagnostics.formatSummary()
                )
                return@withLock false
            }

            val proc = process
            if (proc != null && proc.isAlive &&
                _state.value.status in listOf(EngineStatus.READY, EngineStatus.ANALYZING)
            ) {
                return@withLock true
            }

            stopProcessInternal()
            _state.value = EngineRunnerState(
                status = EngineStatus.INITIALIZING,
                statusDetail = "Starting Stockfish from ${availability.binaryFile!!.absolutePath}"
            )

            return@withLock startProcessInternal(
                binary = availability.binaryFile,
                diagnostics = availability.diagnostics,
                settings = settings
            )
        }
    }

    private suspend fun startProcessInternal(
        binary: File,
        diagnostics: BinaryDiagnostics,
        settings: EngineSettings
    ): Boolean {
        return try {
            synchronized(recentProcessOutput) { recentProcessOutput.clear() }

            val pb = ProcessBuilder(binary.absolutePath)
            pb.directory(context.filesDir)
            pb.redirectErrorStream(true)
            val proc = pb.start()
            process = proc
            writer = BufferedWriter(OutputStreamWriter(proc.outputStream))

            uciOkDeferred = CompletableDeferred()
            readerJob = scope.launch {
                readLoop(BufferedReader(InputStreamReader(proc.inputStream)))
            }

            sendLineRaw("uci")
            val uciOk = withTimeoutOrNull(20_000L) { uciOkDeferred?.await() } == true
            if (!uciOk) {
                val err = buildString {
                    appendLine("Stockfish failed UCI handshake (${binary.absolutePath}).")
                    appendProcessDiagnostics(this, proc)
                    appendAlignmentAdvice(this, proc = proc)
                    append(diagnostics.formatSummary())
                }
                stopProcessInternal()
                _state.value = EngineRunnerState(
                    status = EngineStatus.ERROR,
                    statusDetail = err
                )
                return false
            }

            applyOptionsInternal(settings, settings.threads, settings.hashMb)

            readyOkDeferred = CompletableDeferred()
            sendLineRaw("isready")
            val ready = withTimeoutOrNull(20_000L) { readyOkDeferred?.await() } == true
            if (!ready) {
                val err = buildString {
                    appendLine("Stockfish did not respond with readyok.")
                    appendProcessDiagnostics(this, proc)
                    appendAlignmentAdvice(this, proc = proc)
                }
                stopProcessInternal()
                _state.value = EngineRunnerState(
                    status = EngineStatus.ERROR,
                    statusDetail = err
                )
                return false
            }

            _state.value = EngineRunnerState(
                status = EngineStatus.READY,
                statusDetail = engineName ?: "Stockfish ready",
                engineName = engineName
            )
            true
        } catch (e: CancellationException) {
            withContext(NonCancellable) { stopProcessInternal() }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch Stockfish", e)
            val err = buildString {
                appendLine("Failed to launch Stockfish: ${e.message}")
                appendProcessDiagnostics(this, process)
                appendAlignmentAdvice(this, error = e, proc = process)
                append(diagnostics.formatSummary())
            }
            stopProcessInternal()
            _state.value = EngineRunnerState(
                status = EngineStatus.ERROR,
                statusDetail = err
            )
            false
        }
    }

    suspend fun applyRuntimeOptions(
        settings: EngineSettings,
        effectiveThreads: Int,
        effectiveHashMb: Int
    ) = withContext(Dispatchers.IO) {
        uciMutex.withLock {
            if (process?.isAlive != true) return@withLock
            applyOptionsInternal(settings, effectiveThreads, effectiveHashMb)
        }
    }

    suspend fun startNewGame(): Boolean = withContext(Dispatchers.IO) {
        uciMutex.withLock {
            if (process?.isAlive != true) return@withLock false
            if (!stopActiveSearchInternal()) {
                stopProcessInternal()
                return@withLock false
            }

            readyOkDeferred = CompletableDeferred()
            sendLineRaw("ucinewgame")
            sendLineRaw("isready")
            val ready = withTimeoutOrNull(20_000L) { readyOkDeferred?.await() } == true
            if (!ready) {
                _state.value = _state.value.copy(
                    status = EngineStatus.ERROR,
                    statusDetail = "Stockfish did not respond with readyok after ucinewgame."
                )
            }
            ready
        }
    }

    private fun applyOptionsInternal(
        settings: EngineSettings,
        threads: Int,
        hashMb: Int
    ) {
        sendLineRaw("setoption name Threads value ${threads.coerceAtLeast(1)}")
        sendLineRaw("setoption name Hash value ${hashMb.coerceAtLeast(16)}")
        sendLineRaw("setoption name MultiPV value ${settings.multiPv.coerceIn(1, 3)}")
        sendLineRaw("setoption name UCI_ShowWDL value true")
    }

    suspend fun analyzePosition(
        fen: String,
        gameState: GameState,
        moveTimeMs: Int,
        multiPv: Int,
        fixedDepth: Int? = null
    ): List<PvLine> = withContext(Dispatchers.IO) {
        uciMutex.withLock {
        val proc = process
        if (proc?.isAlive != true) {
            _state.value = EngineRunnerState(
                status = EngineStatus.ERROR,
                statusDetail = "Stockfish process is not running.",
                engineName = engineName
            )
            return@withLock emptyList()
        }

        if (!stopActiveSearchInternal()) {
            stopProcessInternal()
            _state.value = EngineRunnerState(
                status = EngineStatus.ERROR,
                statusDetail = "Stockfish did not stop the previous search.",
                engineName = engineName
            )
            return@withLock emptyList()
        }

        val myGen = searchGeneration.incrementAndGet()
        activeSearchGen = myGen
        currentPvMap.clear()
        currentFenState = gameState
        currentSideToMove = gameState.sideToMove
        val searchCompletion = CompletableDeferred<String?>()
        bestMoveDeferred = searchCompletion
        acceptingSearchInfo = true
        _state.value = EngineRunnerState(
            status = EngineStatus.ANALYZING,
            engineName = engineName,
            pvLines = ImmutableSnapshotList.empty()
        )

        try {
            val safeFen = sanitizeFen(fen)
            sendLineRaw("setoption name MultiPV value ${multiPv.coerceIn(1, 3)}")
            sendLineRaw("position fen $safeFen")
            if (fixedDepth != null && fixedDepth > 0) {
                sendLineRaw("go depth ${fixedDepth.coerceIn(4, 28)}")
            } else {
                sendLineRaw("go movetime ${moveTimeMs.coerceAtLeast(150)}")
            }

            val waitBudget = if (fixedDepth != null && fixedDepth > 0) 30_000L else moveTimeMs.toLong() + 3000L
            val completed = withTimeoutOrNull(waitBudget) {
                searchCompletion.await()
                true
            } == true
            if (activeSearchGen == myGen) acceptingSearchInfo = false
            if (!completed) {
                sendLineRaw("stop")
                val stopped = withTimeoutOrNull(800L) {
                    searchCompletion.await()
                    true
                } == true
                if (!stopped) {
                    stopProcessInternal()
                    _state.value = EngineRunnerState(
                        status = EngineStatus.ERROR,
                        statusDetail = "Stockfish did not finish its search after stop."
                    )
                }
            }

            val finalLines = withContext(Dispatchers.Default) {
                currentPvMap.values
                    .sortedBy { it.multiPvIndex }
                    .map(::withSanMoves)
            }
            if (!proc.isAlive) {
                val detail = buildString {
                    appendLine("Stockfish exited during position analysis (code ${proc.exitValue()}).")
                    appendProcessDiagnostics(this, proc)
                    appendAlignmentAdvice(this, proc = proc)
                }
                _state.value = EngineRunnerState(
                    status = EngineStatus.ERROR,
                    statusDetail = detail
                )
                return@withLock finalLines
            }
            if (_state.value.status == EngineStatus.ANALYZING) {
                _state.value = EngineRunnerState(
                    status = EngineStatus.READY,
                    statusDetail = engineName ?: "Stockfish ready",
                    engineName = engineName,
                    pvLines = ImmutableSnapshotList.copyOf(finalLines)
                )
            }
            finalLines
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                acceptingSearchInfo = false
                if (process?.isAlive == true) {
                    try {
                        sendLineRaw("stop")
                        val stopped = withTimeoutOrNull(800L) {
                            searchCompletion.await()
                            true
                        } == true
                        if (!stopped) stopProcessInternal()
                    } catch (stopError: Exception) {
                        Log.e(TAG, "Failed to stop Stockfish after search cancellation", stopError)
                        stopProcessInternal()
                    }
                }
                if (process?.isAlive == true) {
                    _state.value = _state.value.copy(status = EngineStatus.READY)
                }
            }
            throw e
        } catch (e: IOException) {
            acceptingSearchInfo = false
            Log.e(TAG, "Stockfish I/O failed during position analysis", e)
            stopProcessInternal()
            _state.value = EngineRunnerState(
                status = EngineStatus.ERROR,
                statusDetail = "Stockfish I/O failed: ${e.message}"
            )
            emptyList()
        } catch (e: Exception) {
            acceptingSearchInfo = false
            Log.e(TAG, "Unexpected failure during position analysis", e)
            stopProcessInternal()
            _state.value = EngineRunnerState(
                status = EngineStatus.ERROR,
                statusDetail = "Stockfish analysis failed: ${e.message ?: e.javaClass.simpleName}"
            )
            emptyList()
        }
        }
    }

    suspend fun stopSearch() = withContext(Dispatchers.IO) {
        uciMutex.withLock {
            if (process?.isAlive != true) return@withLock
            if (stopActiveSearchInternal()) {
                _state.value = _state.value.copy(status = EngineStatus.READY)
            } else if (process?.isAlive == true) {
                stopProcessInternal()
                _state.value = EngineRunnerState(
                    status = EngineStatus.ERROR,
                    statusDetail = "Stockfish did not stop its active search."
                )
            }
        }
    }

    suspend fun shutdown() = withContext(Dispatchers.IO) {
        uciMutex.withLock {
            stopProcessInternal()
            _state.value = _state.value.copy(
                status = EngineStatus.IDLE,
                pvLines = ImmutableSnapshotList.empty()
            )
        }
    }

    fun destroyAll() {
        scope.launch {
            shutdown()
            scope.cancel()
        }
    }

    private suspend fun stopProcessInternal() {
        val proc = process
        process = null
        acceptingSearchInfo = false
        try {
            if (proc != null && proc.isAlive) {
                try {
                    sendLineRaw("quit")
                } catch (e: IOException) {
                    Log.e(TAG, "Failed to send quit to Stockfish", e)
                }
                delay(120)
                if (proc.isAlive) {
                    proc.destroy()
                    delay(120)
                }
                if (proc.isAlive) {
                    proc.destroyForcibly()
                }
            }
        } catch (e: CancellationException) {
            proc?.destroyForcibly()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed while stopping Stockfish", e)
            proc?.destroyForcibly()
        } finally {
            try {
                writer?.close()
            } catch (e: IOException) {
                Log.e(TAG, "Failed to close Stockfish input stream", e)
            }
            writer = null
            readerJob?.cancel()
            readerJob = null
        }
    }

    private fun sanitizeFen(fen: String): String {
        val trimmed = fen.trim()
        if (trimmed.isEmpty() || trimmed.any { it == '\n' || it == '\r' || it == '\u0000' }) {
            throw IllegalArgumentException("Invalid FEN string.")
        }
        return trimmed
    }

    private fun sendLineRaw(cmd: String) {
        val activeWriter = writer ?: throw IOException("Stockfish input stream is not available.")
        try {
            activeWriter.write("$cmd\n")
            activeWriter.flush()
        } catch (e: IOException) {
            Log.e(TAG, "Failed to write UCI command '$cmd'", e)
            _state.value = EngineRunnerState(
                status = EngineStatus.ERROR,
                statusDetail = "Stockfish input failed while sending '$cmd': ${e.message}"
            )
            throw e
        }
    }

    private suspend fun readLoop(reader: BufferedReader) {
        try {
            AndroidProcess.setThreadPriority(AndroidProcess.THREAD_PRIORITY_BACKGROUND)
        } catch (_: Throwable) {}
        try {
            while (scope.isActive) {
                val line = withContext(Dispatchers.IO) { reader.readLine() } ?: break
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) {
                    synchronized(recentProcessOutput) {
                        if (recentProcessOutput.size >= 32) recentProcessOutput.removeFirst()
                        recentProcessOutput.addLast(trimmed)
                    }
                }
                handleEngineLine(trimmed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.e(TAG, "Failed reading Stockfish output", e)
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected Stockfish output reader failure", e)
        } finally {
            uciOkDeferred?.complete(false)
            readyOkDeferred?.complete(false)
            bestMoveDeferred?.complete(null)
        }
    }

    private suspend fun stopActiveSearchInternal(): Boolean {
        acceptingSearchInfo = false
        val proc = process
        if (proc?.isAlive != true) return false

        val completion = bestMoveDeferred
        if (_state.value.status != EngineStatus.ANALYZING &&
            (completion == null || completion.isCompleted)
        ) {
            return true
        }

        return try {
            sendLineRaw("stop")
            val stopped = withTimeoutOrNull(800L) {
                completion?.await()
                true
            } == true
            if (stopped) {
                _state.value = _state.value.copy(status = EngineStatus.READY)
            }
            stopped
        } catch (e: IOException) {
            Log.e(TAG, "Failed to stop active Stockfish search", e)
            false
        }
    }

    private fun snapshotOutputTail(): String = synchronized(recentProcessOutput) {
        recentProcessOutput.joinToString("\n")
    }

    private fun appendProcessDiagnostics(message: StringBuilder, proc: Process?) {
        val output = snapshotOutputTail()
        if (output.isNotBlank()) message.appendLine("Process output:\n$output")
        if (proc != null && !proc.isAlive) {
            message.appendLine("Process exited with code ${proc.exitValue()}.")
        }
    }

    private fun appendAlignmentAdvice(
        message: StringBuilder,
        error: Throwable? = null,
        proc: Process? = null
    ) {
        val pageSize = runCatching { Os.sysconf(OsConstants._SC_PAGESIZE) }.getOrNull()
        if (pageSize == null || pageSize < 16_384L) return

        val failureText = buildString {
            append(error?.message.orEmpty())
            append('\n')
            append(snapshotOutputTail())
        }.lowercase()
        val alignmentFailure = listOf(
            "exec format",
            "elf",
            "alignment",
            "page-aligned",
            "failed to map segment",
            "sigbus",
            "bus error"
        ).any(failureText::contains)
        val exitedWithBusError = proc?.let {
            !it.isAlive && runCatching { it.exitValue() == 135 }.getOrDefault(false)
        } == true
        if (alignmentFailure || exitedWithBusError) {
            message.appendLine(
                "This device uses 16 KB memory pages. The bundled ARM64 Stockfish may not be compatible; " +
                    "replace it with a 16 KB-aligned build linked with -Wl,-z,max-page-size=16384."
            )
        }
    }

    private fun handleEngineLine(line: String) {
        if (line.isEmpty()) return

        try {
            when {
                line.startsWith("id name ") -> {
                    engineName = line.removePrefix("id name ").trim().takeIf { it.isNotEmpty() }
                }
                line == "uciok" -> uciOkDeferred?.complete(true)
                line == "readyok" -> readyOkDeferred?.complete(true)
                line.startsWith("bestmove") -> {
                    val move = line.split(Regex("\\s+")).getOrNull(1)
                        ?.takeUnless { it == "(none)" || it == "0000" }
                    if (acceptingSearchInfo) {
                        acceptingSearchInfo = false
                        publishPvLines(snapshotPvLines())
                    }
                    bestMoveDeferred?.complete(move)
                }
                acceptingSearchInfo && line.startsWith("info ") -> parseInfoLine(line)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse Stockfish output line: $line", e)
        }
    }

    private fun parseInfoLine(line: String) {
        val tokens = line.split(Regex("\\s+"))
        if (tokens.size < 2) return
        var depth = 0
        var selDepth = 0
        var multiPv = 1
        var nodes = 0L
        var nps = 0L
        var cp: Int? = null
        var mate: Int? = null
        var wdl: WdlProbabilities? = null
        var pvStart = -1

        var i = 1
        while (i < tokens.size) {
            when (tokens[i]) {
                "depth" -> {
                    depth = tokens.getOrNull(i + 1)?.toIntOrNull() ?: depth
                    i += 2
                }
                "seldepth" -> {
                    selDepth = tokens.getOrNull(i + 1)?.toIntOrNull() ?: selDepth
                    i += 2
                }
                "multipv" -> {
                    multiPv = tokens.getOrNull(i + 1)?.toIntOrNull()?.coerceAtLeast(1) ?: multiPv
                    i += 2
                }
                "nodes" -> {
                    nodes = tokens.getOrNull(i + 1)?.toLongOrNull() ?: nodes
                    i += 2
                }
                "nps" -> {
                    nps = tokens.getOrNull(i + 1)?.toLongOrNull() ?: nps
                    i += 2
                }
                "score" -> {
                    val kind = tokens.getOrNull(i + 1)
                    val value = tokens.getOrNull(i + 2)?.toIntOrNull()
                    if (value != null) {
                        val sign = if (currentSideToMove == PieceColor.WHITE) 1 else -1
                        if (kind == "cp") cp = value * sign
                        else if (kind == "mate") mate = value * sign
                    }
                    i += 3
                }
                "wdl" -> {
                    val w = tokens.getOrNull(i + 1)?.toIntOrNull()
                    val d = tokens.getOrNull(i + 2)?.toIntOrNull()
                    val l = tokens.getOrNull(i + 3)?.toIntOrNull()
                    if (w != null && d != null && l != null) {
                        wdl = if (currentSideToMove == PieceColor.WHITE) {
                            WdlProbabilities(w, d, l)
                        } else {
                            WdlProbabilities(l, d, w)
                        }
                    }
                    i += 4
                }
                "pv" -> {
                    pvStart = i + 1
                    break
                }
                else -> i++
            }
        }

        if (cp == null && mate == null) return
        val uciMoves = if (pvStart == -1 || pvStart >= tokens.size) {
            emptyList()
        } else {
            tokens.subList(pvStart, tokens.size).take(10)
        }
        val pvLine = PvLine(
            multiPvIndex = multiPv,
            depth = depth,
            selDepth = selDepth,
            nodes = nodes,
            nps = nps,
            eval = MoveEval(
                centipawns = cp,
                mateIn = mate,
                bestMoveUci = uciMoves.firstOrNull(),
                depth = depth,
                pvUciMoves = uciMoves,
                pvSanMoves = emptyList()
            ),
            wdl = wdl,
            uciMoves = uciMoves,
            sanMoves = emptyList()
        )

        currentPvMap[multiPv] = pvLine
        pvUpdateSignal.update { it + 1 }
    }

    private fun snapshotPvLines(): List<PvLine> =
        currentPvMap.values
            .sortedBy { it.multiPvIndex }
            .map(::withSanMoves)

    private fun publishPvLines(lines: List<PvLine>) {
        _state.update { current ->
            if (current.pvLines.sameUiEvaluation(lines)) {
                current
            } else {
                current.copy(pvLines = ImmutableSnapshotList.copyOf(lines))
            }
        }
    }

    private fun List<PvLine>.sameUiEvaluation(other: List<PvLine>): Boolean =
        size == other.size && indices.all { index ->
            val left = this[index]
            val right = other[index]
            left.multiPvIndex == right.multiPvIndex &&
                left.depth == right.depth &&
                left.eval.centipawns == right.eval.centipawns &&
                left.eval.mateIn == right.eval.mateIn &&
                left.uciMoves == right.uciMoves
        }

    private fun withSanMoves(line: PvLine): PvLine {
        val sanMoves = convertUciListToSan(line.uciMoves, currentFenState)
        return line.copy(
            eval = line.eval.copy(pvSanMoves = sanMoves),
            sanMoves = sanMoves
        )
    }

    private fun convertUciListToSan(uciMoves: List<String>, startState: GameState): List<String> {
        val result = ArrayList<String>(uciMoves.size)
        var state = startState
        for (uci in uciMoves) {
            val move = ChessRules.parseUciMove(uci, state) ?: break
            result.add(ChessRules.toSan(move, state))
            state = ChessRules.applyMove(state, move)
        }
        return result
    }
}
