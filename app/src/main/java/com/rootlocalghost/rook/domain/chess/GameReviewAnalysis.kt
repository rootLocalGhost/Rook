package com.rootlocalghost.rook.domain.chess

import androidx.compose.runtime.Immutable
import com.rootlocalghost.rook.domain.model.GameState
import com.rootlocalghost.rook.domain.model.Move
import com.rootlocalghost.rook.domain.model.MoveClassification
import com.rootlocalghost.rook.domain.model.MoveEval
import com.rootlocalghost.rook.domain.model.MoveNode
import com.rootlocalghost.rook.domain.model.PgnGame
import com.rootlocalghost.rook.domain.model.PieceColor
import com.rootlocalghost.rook.domain.model.PieceType
import com.rootlocalghost.rook.domain.model.TerminalOutcome
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

@Immutable
data class GameAccuracy(
    val white: Float,
    val black: Float
)

@Immutable
data class PhaseAccuracy(
    val opening: Float?,
    val middlegame: Float?,
    val endgame: Float?
)

@Immutable
data class GameReport(
    val whiteAccuracy: Float,
    val blackAccuracy: Float,
    val whiteEstimatedElo: Int,
    val blackEstimatedElo: Int,
    val whitePhases: PhaseAccuracy,
    val blackPhases: PhaseAccuracy,
    val whiteCounts: Map<MoveClassification, Int>,
    val blackCounts: Map<MoveClassification, Int>,
    val timeTroubleBlunders: Int
)

@Immutable
data class MaterialSummary(
    val capturedByWhite: List<PieceType>,
    val capturedByBlack: List<PieceType>,
    val whiteAdvantage: Int
)

object GameReviewAnalysis {

    fun terminalEvaluation(state: GameState): MoveEval? = when {
        state.isCheckmate -> MoveEval(
            terminalOutcome = if (state.sideToMove == PieceColor.WHITE) {
                TerminalOutcome.BLACK_WIN
            } else {
                TerminalOutcome.WHITE_WIN
            }
        )
        state.isStalemate || state.isDraw || state.isInsufficientMaterial ||
            state.isThreefoldRepetition -> MoveEval(terminalOutcome = TerminalOutcome.DRAW)
        else -> null
    }

    fun classifyMove(
        before: MoveEval,
        after: MoveEval,
        move: Move,
        mover: PieceColor,
        isBookMove: Boolean,
        secondBestCp: Int? = null,
        opponentBlunderedLast: Boolean = false
    ): MoveEval {
        val beforeCp = comparableCentipawns(before)
        val afterCp = comparableCentipawns(after)
        val isBestMove = before.bestMoveUci?.equals(move.uci, ignoreCase = true) == true
        val forcesMateForMover = after.mateIn?.let {
            if (mover == PieceColor.WHITE) it > 0 else it < 0
        } ?: (after.terminalOutcome == if (mover == PieceColor.WHITE) {
            TerminalOutcome.WHITE_WIN
        } else {
            TerminalOutcome.BLACK_WIN
        })
        val wasAlreadyWinningByMate = before.mateIn?.let {
            if (mover == PieceColor.WHITE) it > 0 else it < 0
        } == true

        // Clamp loss to zero when playing the engine top move or preserving a forced winning mate.
        // This prevents horizon-effect false blunders on sharp sacrifices like 24. Rxd4.
        val rawCpLoss = if (mover == PieceColor.WHITE) {
            (beforeCp - afterCp).coerceAtLeast(0)
        } else {
            (afterCp - beforeCp).coerceAtLeast(0)
        }
        val cpLoss = if (isBestMove || (forcesMateForMover && wasAlreadyWinningByMate)) 0 else rawCpLoss

        val beforeWinChance = moverWinProbability(before, mover)
        val afterWinChance = moverWinProbability(after, mover)
        val rawWinLoss = (beforeWinChance - afterWinChance).coerceAtLeast(0.0)
        val winProbabilityLoss = if (isBestMove || (forcesMateForMover && wasAlreadyWinningByMate)) 0.0 else rawWinLoss

        val pvGapCp = secondBestCp?.let { second ->
            if (mover == PieceColor.WHITE) (beforeCp - second).coerceAtLeast(0)
            else (second - beforeCp).coerceAtLeast(0)
        } ?: 0

        val isMissedWin = opponentBlunderedLast && !isBestMove && beforeWinChance >= 0.65 && winProbabilityLoss >= 0.14
        val isTricky = !isBestMove && cpLoss <= 45 && pvGapCp >= 120

        val classification = when {
            isBookMove -> MoveClassification.BOOK
            isBestMove && forcesMateForMover && !wasAlreadyWinningByMate && beforeWinChance < 0.75 ->
                MoveClassification.BRILLIANT
            isBestMove && ((beforeWinChance < 0.5 && afterWinChance >= 0.75) || pvGapCp >= 180) ->
                MoveClassification.GREAT
            isBestMove || cpLoss <= 10 -> MoveClassification.BEST
            isTricky -> MoveClassification.TRICKY
            cpLoss <= 30 && winProbabilityLoss <= 0.03 -> MoveClassification.EXCELLENT
            cpLoss <= 60 -> MoveClassification.GOOD
            isMissedWin -> MoveClassification.MISS
            cpLoss <= 100 -> MoveClassification.INACCURACY
            cpLoss <= 200 -> MoveClassification.MISTAKE
            else -> MoveClassification.BLUNDER
        }

        return after.copy(
            classification = classification,
            cpLoss = cpLoss,
            isBestMove = isBestMove,
            winProbabilityLoss = winProbabilityLoss.toFloat()
        )
    }

    fun calculateAccuracy(mainline: List<MoveNode>): GameAccuracy? {
        val whiteLosses = mutableListOf<Float>()
        val blackLosses = mutableListOf<Float>()
        mainline.forEach { node ->
            val loss = node.eval?.winProbabilityLoss ?: return@forEach
            if (node.stateAfter.sideToMove.opposite == PieceColor.WHITE) whiteLosses.add(loss)
            else blackLosses.add(loss)
        }
        if (whiteLosses.isEmpty() && blackLosses.isEmpty()) return null
        return GameAccuracy(
            white = accuracyFromLosses(whiteLosses),
            black = accuracyFromLosses(blackLosses)
        )
    }

    fun buildReport(mainline: List<MoveNode>): GameReport? {
        val analyzed = mainline.filter { it.eval?.classification != null }
        if (analyzed.isEmpty()) return null

        val whiteNodes = mainline.filter { it.stateAfter.sideToMove.opposite == PieceColor.WHITE }
        val blackNodes = mainline.filter { it.stateAfter.sideToMove.opposite == PieceColor.BLACK }

        val whiteAcc = accuracyFromLosses(whiteNodes.mapNotNull { it.eval?.winProbabilityLoss })
        val blackAcc = accuracyFromLosses(blackNodes.mapNotNull { it.eval?.winProbabilityLoss })

        fun countBadges(nodes: List<MoveNode>): Map<MoveClassification, Int> =
            nodes.mapNotNull { it.eval?.classification }.groupingBy { it }.eachCount()

        fun phaseAccuracy(nodes: List<MoveNode>): PhaseAccuracy {
            val opening = nodes.filter { it.ply <= 20 }.mapNotNull { it.eval?.winProbabilityLoss }
            val middle = nodes.filter { it.ply in 21..56 }.mapNotNull { it.eval?.winProbabilityLoss }
            val endgame = nodes.filter { it.ply > 56 }.mapNotNull { it.eval?.winProbabilityLoss }
            return PhaseAccuracy(
                opening = opening.takeIf { it.isNotEmpty() }?.let(::accuracyFromLosses),
                middlegame = middle.takeIf { it.isNotEmpty() }?.let(::accuracyFromLosses),
                endgame = endgame.takeIf { it.isNotEmpty() }?.let(::accuracyFromLosses)
            )
        }

        val timeTroubleBlunders = mainline.count { node ->
            node.clockSeconds != null && node.clockSeconds <= 30 &&
                node.eval?.classification in setOf(MoveClassification.BLUNDER, MoveClassification.MISS)
        }

        return GameReport(
            whiteAccuracy = whiteAcc,
            blackAccuracy = blackAcc,
            whiteEstimatedElo = estimateElo(whiteAcc),
            blackEstimatedElo = estimateElo(blackAcc),
            whitePhases = phaseAccuracy(whiteNodes),
            blackPhases = phaseAccuracy(blackNodes),
            whiteCounts = countBadges(whiteNodes),
            blackCounts = countBadges(blackNodes),
            timeTroubleBlunders = timeTroubleBlunders
        )
    }

    fun coachMessageFor(node: MoveNode?): String {
        val eval = node?.eval ?: return "Run live analysis or review the game to see coach feedback."
        val classification = eval.classification ?: return "Best line: ${eval.pvSanMoves.take(4).joinToString(" ")}"
        val bestHint = eval.pvSanMoves.firstOrNull()?.let { " Best continuation: $it." }.orEmpty()
        return when (classification) {
            MoveClassification.BRILLIANT -> "Brilliant move! ${node.san} finds a decisive tactical shot."
            MoveClassification.GREAT -> "Great move! ${node.san} keeps a sharp edge.$bestHint"
            MoveClassification.BEST -> "${node.san} is the top engine choice."
            MoveClassification.EXCELLENT -> "${node.san} is very strong and keeps the position solid."
            MoveClassification.GOOD -> "${node.san} is a solid move.$bestHint"
            MoveClassification.BOOK -> "${node.san} follows known opening theory."
            MoveClassification.TRICKY -> "${node.san} creates tough problems for the opponent."
            MoveClassification.INACCURACY -> "${node.san} is slightly imprecise.$bestHint"
            MoveClassification.MISTAKE -> "${node.san} weakens your position.$bestHint"
            MoveClassification.MISS -> "${node.san} misses a tactical chance.$bestHint"
            MoveClassification.BLUNDER -> "${node.san} drops major advantage.$bestHint"
        }
    }

    fun materialSummary(state: GameState): MaterialSummary {
        val starting = mapOf(
            PieceType.PAWN to 8,
            PieceType.KNIGHT to 2,
            PieceType.BISHOP to 2,
            PieceType.ROOK to 2,
            PieceType.QUEEN to 1
        )
        val values = mapOf(
            PieceType.PAWN to 1,
            PieceType.KNIGHT to 3,
            PieceType.BISHOP to 3,
            PieceType.ROOK to 5,
            PieceType.QUEEN to 9
        )
        val whitePresent = mutableMapOf<PieceType, Int>()
        val blackPresent = mutableMapOf<PieceType, Int>()
        var whiteScore = 0
        var blackScore = 0
        for (piece in state.board) {
            if (piece == null || piece.type == PieceType.KING) continue
            if (piece.color == PieceColor.WHITE) {
                whitePresent[piece.type] = (whitePresent[piece.type] ?: 0) + 1
                whiteScore += values[piece.type] ?: 0
            } else {
                blackPresent[piece.type] = (blackPresent[piece.type] ?: 0) + 1
                blackScore += values[piece.type] ?: 0
            }
        }
        val order = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN)
        val capturedByWhite = mutableListOf<PieceType>()
        val capturedByBlack = mutableListOf<PieceType>()
        for (type in order) {
            val missingBlack = ((starting[type] ?: 0) - (blackPresent[type] ?: 0)).coerceAtLeast(0)
            repeat(missingBlack) { capturedByWhite.add(type) }
            val missingWhite = ((starting[type] ?: 0) - (whitePresent[type] ?: 0)).coerceAtLeast(0)
            repeat(missingWhite) { capturedByBlack.add(type) }
        }
        return MaterialSummary(
            capturedByWhite = capturedByWhite,
            capturedByBlack = capturedByBlack,
            whiteAdvantage = whiteScore - blackScore
        )
    }

    fun exportAnnotatedPgn(game: PgnGame): String = buildString {
        val h = game.headers
        appendLine("""[Event "${h.event}"]""")
        appendLine("""[Site "${h.site}"]""")
        appendLine("""[Date "${h.date}"]""")
        appendLine("""[Round "${h.round}"]""")
        appendLine("""[White "${h.white}"]""")
        appendLine("""[Black "${h.black}"]""")
        appendLine("""[Result "${h.result}"]""")
        h.whiteElo?.let { appendLine("""[WhiteElo "$it"]""") }
        h.blackElo?.let { appendLine("""[BlackElo "$it"]""") }
        h.eco?.let { appendLine("""[ECO "$it"]""") }
        h.initialFen?.let { appendLine("""[FEN "$it"]""") }
        appendLine()

        val mainline = game.mainline()
        mainline.forEachIndexed { idx, node ->
            val isWhite = node.ply % 2 == 1
            val moveNumber = (node.ply + 1) / 2
            if (idx > 0) append(' ')
            if (isWhite) append("$moveNumber. ")
            append(node.san)
            val nag = node.eval?.classification?.let(::classificationToNag)
            if (nag != null) append(" $nag")
            val tags = mutableListOf<String>()
            node.eval?.let { ev ->
                val evalTag = when {
                    ev.mateIn != null -> "#${ev.mateIn}"
                    ev.centipawns != null -> String.format(java.util.Locale.US, "%.2f", ev.centipawns / 100.0)
                    else -> null
                }
                if (evalTag != null) tags.add("[%eval $evalTag]")
            }
            node.clockSeconds?.let { sec ->
                val hh = sec / 3600
                val mm = (sec % 3600) / 60
                val ss = sec % 60
                tags.add("[%clk %d:%02d:%02d]".format(hh, mm, ss))
            }
            node.eval?.classification?.let { tags.add(it.label) }
            if (tags.isNotEmpty()) append(" {${tags.joinToString(" ")}}")
        }
        append(' ').append(h.result)
    }

    private fun classificationToNag(c: MoveClassification): String? = when (c) {
        MoveClassification.BRILLIANT -> "$3"
        MoveClassification.GREAT -> "$1"
        MoveClassification.TRICKY -> "$5"
        MoveClassification.INACCURACY -> "$6"
        MoveClassification.MISTAKE -> "$2"
        MoveClassification.MISS, MoveClassification.BLUNDER -> "$4"
        else -> null
    }

    private fun estimateElo(accuracy: Float): Int =
        (400 + (accuracy.coerceIn(0f, 100f) / 100f) * 2400).roundToInt()

    private fun accuracyFromLosses(losses: List<Float>): Float {
        if (losses.isEmpty()) return 100f
        return (100.0 - losses.average() * 100.0).toFloat().coerceIn(0f, 100f)
    }

    private fun moverWinProbability(eval: MoveEval, mover: PieceColor): Double {
        val whiteProbability = when (eval.terminalOutcome) {
            TerminalOutcome.WHITE_WIN -> 1.0
            TerminalOutcome.BLACK_WIN -> 0.0
            TerminalOutcome.DRAW -> 0.5
            null -> when {
                eval.mateIn != null -> when {
                    eval.mateIn > 0 -> 1.0
                    eval.mateIn < 0 -> 0.0
                    else -> 0.5
                }
                else -> 1.0 / (1.0 + exp(-0.004 * (eval.centipawns ?: 0).coerceIn(-1000, 1000)))
            }
        }
        return if (mover == PieceColor.WHITE) whiteProbability else 1.0 - whiteProbability
    }

    private fun comparableCentipawns(eval: MoveEval): Int = when (eval.terminalOutcome) {
        TerminalOutcome.WHITE_WIN -> 1000
        TerminalOutcome.BLACK_WIN -> -1000
        TerminalOutcome.DRAW -> 0
        null -> when {
            eval.mateIn != null -> when {
                eval.mateIn > 0 -> 1000 - abs(eval.mateIn).coerceAtMost(100) * 10
                eval.mateIn < 0 -> -1000 + abs(eval.mateIn).coerceAtMost(100) * 10
                else -> 0
            }
            else -> (eval.centipawns ?: 0).coerceIn(-1000, 1000)
        }
    }
}
