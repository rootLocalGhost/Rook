package com.rootlocalghost.rook.domain.chess

import androidx.compose.runtime.Immutable
import com.rootlocalghost.rook.domain.model.GameState
import com.rootlocalghost.rook.domain.model.Move
import com.rootlocalghost.rook.domain.model.MoveClassification
import com.rootlocalghost.rook.domain.model.MoveEval
import com.rootlocalghost.rook.domain.model.MoveNode
import com.rootlocalghost.rook.domain.model.PieceColor
import com.rootlocalghost.rook.domain.model.TerminalOutcome
import kotlin.math.abs
import kotlin.math.exp

@Immutable
data class GameAccuracy(
    val white: Float,
    val black: Float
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
        isBookMove: Boolean
    ): MoveEval {
        val beforeCp = comparableCentipawns(before)
        val afterCp = comparableCentipawns(after)
        val cpLoss = if (mover == PieceColor.WHITE) {
            (beforeCp - afterCp).coerceAtLeast(0)
        } else {
            (afterCp - beforeCp).coerceAtLeast(0)
        }
        val beforeWinChance = moverWinProbability(before, mover)
        val afterWinChance = moverWinProbability(after, mover)
        val winProbabilityLoss = (beforeWinChance - afterWinChance).coerceAtLeast(0.0)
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
        val classification = when {
            isBookMove -> MoveClassification.BOOK
            isBestMove && forcesMateForMover && !wasAlreadyWinningByMate && beforeWinChance < 0.75 ->
                MoveClassification.BRILLIANT
            isBestMove && beforeWinChance < 0.5 && afterWinChance >= 0.75 ->
                MoveClassification.GREAT
            isBestMove || cpLoss <= 10 -> MoveClassification.BEST
            cpLoss <= 30 && winProbabilityLoss <= 0.03 -> MoveClassification.EXCELLENT
            cpLoss <= 60 -> MoveClassification.GOOD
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
