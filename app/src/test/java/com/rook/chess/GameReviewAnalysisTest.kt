package com.rootlocalghost.rook

import com.rootlocalghost.rook.domain.chess.ChessRules
import com.rootlocalghost.rook.domain.chess.GameReviewAnalysis
import com.rootlocalghost.rook.domain.model.Move
import com.rootlocalghost.rook.domain.model.MoveClassification
import com.rootlocalghost.rook.domain.model.MoveEval
import com.rootlocalghost.rook.domain.model.MoveNode
import com.rootlocalghost.rook.domain.model.PieceColor
import com.rootlocalghost.rook.domain.model.Square
import com.rootlocalghost.rook.domain.model.TerminalOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameReviewAnalysisTest {

    @Test
    fun classifiesBestMovesAndTracksWinProbabilityLoss() {
        val move = ChessRules.parseUciMove("e2e4", ChessRules.initialState())!!
        val eval = GameReviewAnalysis.classifyMove(
            before = MoveEval(centipawns = 20, bestMoveUci = "e2e4"),
            after = MoveEval(centipawns = 20, bestMoveUci = "e7e5"),
            move = move,
            mover = PieceColor.WHITE,
            isBookMove = false
        )

        assertEquals(MoveClassification.BEST, eval.classification)
        assertEquals(0, eval.cpLoss)
        assertEquals(true, eval.isBestMove)
        assertEquals(0f, eval.winProbabilityLoss)
    }

    @Test
    fun missedEngineMoveCreatesCplAndProbabilityLoss() {
        val move = ChessRules.parseUciMove("e2e4", ChessRules.initialState())!!
        val eval = GameReviewAnalysis.classifyMove(
            before = MoveEval(centipawns = 300, bestMoveUci = "d2d4"),
            after = MoveEval(centipawns = -100),
            move = move,
            mover = PieceColor.WHITE,
            isBookMove = false
        )

        assertFalse(eval.isBestMove == true)
        assertEquals(400, eval.cpLoss)
        assertEquals(MoveClassification.BLUNDER, eval.classification)
        assertNotNull(eval.winProbabilityLoss)
        assertTrue(eval.winProbabilityLoss!! > 0f)
    }

    @Test
    fun matingMoveCanBeClassifiedAsBrilliantAndMateZeroIsSafe() {
        val move = ChessRules.parseUciMove("e2e4", ChessRules.initialState())!!
        val evaluation = GameReviewAnalysis.classifyMove(
            before = MoveEval(centipawns = 0, bestMoveUci = "e2e4"),
            after = MoveEval(terminalOutcome = TerminalOutcome.WHITE_WIN),
            move = move,
            mover = PieceColor.WHITE,
            isBookMove = false
        )

        assertEquals(MoveClassification.BRILLIANT, evaluation.classification)
        assertEquals(0.00f, MoveEval(mateIn = 0).whiteAdvantageNormalized())
        assertEquals("0.00", MoveEval(mateIn = 0).formatShort())
        assertEquals(-1f, MoveEval(mateIn = -3).whiteAdvantageNormalized())
    }

    @Test
    fun terminalPositionsHaveExactWhitePerspectiveOutcomes() {
        var state = ChessRules.initialState()
        listOf("e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7#").forEach { san ->
            val move = ChessRules.parseSan(san, state)!!
            state = ChessRules.applyMove(state, move)
        }

        val evaluation = GameReviewAnalysis.terminalEvaluation(state)!!
        assertEquals(TerminalOutcome.WHITE_WIN, evaluation.terminalOutcome)
        assertEquals("#0", evaluation.formatShort())
        assertEquals(1f, evaluation.whiteAdvantageNormalized())
    }

    @Test
    fun accuracyUsesMoveByMoveExpectedScoreLoss() {
        val state = ChessRules.initialState()
        val moves = listOf(
            MoveNode(
                id = "white",
                ply = 1,
                move = Move(Square.of(4, 1), Square.of(4, 3)),
                san = "e4",
                stateAfter = state.copy(sideToMove = PieceColor.BLACK),
                eval = MoveEval(winProbabilityLoss = 0.1f)
            ),
            MoveNode(
                id = "black",
                ply = 2,
                move = Move(Square.of(4, 6), Square.of(4, 4)),
                san = "e5",
                stateAfter = state.copy(sideToMove = PieceColor.WHITE),
                eval = MoveEval(winProbabilityLoss = 0.2f)
            )
        )

        val accuracy = GameReviewAnalysis.calculateAccuracy(moves)!!
        assertEquals(90f, accuracy.white)
        assertEquals(80f, accuracy.black)
    }
}
