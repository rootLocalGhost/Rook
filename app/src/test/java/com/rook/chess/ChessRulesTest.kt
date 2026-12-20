package com.rootlocalghost.rook

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece as LibPiece
import com.github.bhlangonijr.chesslib.Square as LibSquare
import com.github.bhlangonijr.chesslib.move.Move as LibMove
import com.rootlocalghost.rook.domain.chess.ChessRules
import com.rootlocalghost.rook.domain.model.Piece
import com.rootlocalghost.rook.domain.model.Move
import com.rootlocalghost.rook.domain.model.PieceColor
import com.rootlocalghost.rook.domain.model.PieceType
import com.rootlocalghost.rook.domain.model.Square
import com.rootlocalghost.rook.R
import com.rootlocalghost.rook.ui.components.pieceDrawableRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessRulesTest {

    @Test
    fun initialFenAndPawnRanksAreStandard() {
        val state = ChessRules.initialState()
        assertEquals(
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            ChessRules.toFen(state)
        )
        assertEquals(20, ChessRules.legalMoves(state).size)
        for (file in 0..7) {
            val wp = state.pieceAt(file, 1)
            val bp = state.pieceAt(file, 6)
            assertEquals(PieceType.PAWN, wp?.type)
            assertEquals(PieceColor.WHITE, wp?.color)
            assertEquals(PieceType.PAWN, bp?.type)
            assertEquals(PieceColor.BLACK, bp?.color)
        }
        assertEquals(PieceType.KNIGHT, state.pieceAt(1, 7)?.type)
        assertEquals(PieceType.KNIGHT, state.pieceAt(6, 7)?.type)
    }

    @Test
    fun blackPawnAndKnightUseTheirMatchingPieceIcons() {
        assertEquals(
            R.drawable.ic_piece_bp,
            pieceDrawableRes(Piece(PieceType.PAWN, PieceColor.BLACK))
        )
        assertEquals(
            R.drawable.ic_piece_bn,
            pieceDrawableRes(Piece(PieceType.KNIGHT, PieceColor.BLACK))
        )
    }

    @Test
    fun scholarsMateIsDetectedAsCheckmate() {
        var state = ChessRules.initialState()
        val moves = listOf("e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7#")
        for (san in moves) {
            val move = ChessRules.parseSan(san, state)
            assertNotNull("Failed to parse $san", move)
            state = ChessRules.applyMove(state, move!!)
        }
        assertTrue(ChessRules.isCheckmate(state))
        assertTrue(ChessRules.isInCheck(state))
    }

    @Test
    fun illegalPinnedAndIntoCheckMovesAreRejected() {
        // White rook on e2 is pinned by black rook on e8 against white king on e1
        val pinnedFen = "4r2k/8/8/8/8/8/4R3/4K3 w - - 0 1"
        val state = ChessRules.fromFen(pinnedFen)
        val illegalRookMove = Move(
            Square.fromAlgebraic("e2")!!,
            Square.fromAlgebraic("a2")!!
        )
        assertFalse(ChessRules.isLegalMove(state, illegalRookMove))

        // White king cannot castle through check on f1
        val castleCheckFen = "4k3/8/8/8/8/8/5r2/4K2R w K - 0 1"
        val castleState = ChessRules.fromFen(castleCheckFen)
        val illegalCastle = Move(
            Square.fromAlgebraic("e1")!!,
            Square.fromAlgebraic("g1")!!
        )
        assertFalse(ChessRules.isLegalMove(castleState, illegalCastle))
    }

    @Test
    fun uciParsingRejectsSentinelsMalformedMovesAndEmptySources() {
        val board = Board()
        listOf(" ", "0000", "none", "(none)", "e2", "z9e4", "a3a4", "e2e4x", "e2e4qq")
            .forEach { uci ->
                assertNull("Expected $uci to be rejected", ChessRules.parseUciMove(uci, board))
            }

        assertNotNull(ChessRules.parseUciMove(" E2E4 ", board))
    }

    @Test
    fun chesslibMoveValidationRejectsNullNoneAndEmptySourceMoves() {
        val board = Board()
        val e4 = LibSquare.fromValue("E4")
        val a3 = LibSquare.fromValue("A3")

        assertFalse(ChessRules.isLegalMove(board, null))
        assertFalse(ChessRules.isLegalMove(board, LibMove(LibSquare.NONE, e4, LibPiece.NONE)))
        assertFalse(ChessRules.isLegalMove(board, LibMove(a3, e4, LibPiece.NONE)))
    }

    @Test
    fun uciPromotionUsesTheSideToMovePiece() {
        val whiteBoard = Board().apply {
            loadFromFen("4k3/P7/8/8/8/8/8/4K3 w - - 0 1")
        }
        val whitePromotion = ChessRules.parseUciMove("a7a8Q", whiteBoard)
        assertEquals(LibPiece.WHITE_QUEEN, whitePromotion?.promotion)

        val blackBoard = Board().apply {
            loadFromFen("4k3/8/8/8/8/8/p7/4K3 b - - 0 1")
        }
        val blackPromotion = ChessRules.parseUciMove("a2a1n", blackBoard)
        assertEquals(LibPiece.BLACK_KNIGHT, blackPromotion?.promotion)
        assertNull(ChessRules.parseUciMove("a2a1x", blackBoard))
    }

    @Test
    fun enPassantAndPromotionWork() {
        val epFen = "rnbqkbnr/ppp1pppp/8/3pP3/8/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 3"
        val state = ChessRules.fromFen(epFen)
        val epMove = ChessRules.parseSan("exd6", state)
        assertNotNull(epMove)
        val afterEp = ChessRules.applyMove(state, epMove!!)
        assertEquals(null, afterEp.pieceAt(Square.fromAlgebraic("d5")!!))

        val promoFen = "4k3/P7/8/8/8/8/8/4K3 w - - 0 1"
        val promoState = ChessRules.fromFen(promoFen)
        val promoMove = ChessRules.parseSan("a8=Q", promoState)
        assertNotNull(promoMove)
        assertEquals(PieceType.QUEEN, promoMove!!.promotion)
        val afterPromo = ChessRules.applyMove(promoState, promoMove)
        assertEquals(PieceType.QUEEN, afterPromo.pieceAt(Square.fromAlgebraic("a8")!!)?.type)
    }

    @Test
    fun stalemateInsufficientMaterialAndThreefoldRepetitionDetected() {
        // Stalemate: Black king on h8, White queen on g6, White king on f6
        val stalemate = ChessRules.fromFen("7k/8/5KQ1/8/8/8/8/8 b - - 0 1")
        assertTrue(ChessRules.isStalemate(stalemate))

        // Insufficient material: K+N vs K
        val insufficient = ChessRules.fromFen("4k3/8/8/8/8/8/8/4K1N1 w - - 0 1")
        assertTrue(ChessRules.isInsufficientMaterial(insufficient))

        // Threefold repetition: Nf3 Nf6 Ng1 Ng8 repeated
        val nf3 = Move(Square.fromAlgebraic("g1")!!, Square.fromAlgebraic("f3")!!)
        val nf6 = Move(Square.fromAlgebraic("g8")!!, Square.fromAlgebraic("f6")!!)
        val ng1 = Move(Square.fromAlgebraic("f3")!!, Square.fromAlgebraic("g1")!!)
        val ng8 = Move(Square.fromAlgebraic("f6")!!, Square.fromAlgebraic("g8")!!)
        val repeatedState = ChessRules.stateAfterHistory(
            ChessRules.STANDARD_FEN,
            listOf(nf3, nf6, ng1, ng8, nf3, nf6, ng1, ng8)
        )
        assertTrue(ChessRules.isThreefoldRepetition(repeatedState))
    }
}
