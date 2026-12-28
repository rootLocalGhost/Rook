package com.rootlocalghost.rook.domain.chess

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.CastleRight
import com.github.bhlangonijr.chesslib.Constants
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.move.MoveList
import com.rootlocalghost.rook.domain.model.CastlingRights
import com.rootlocalghost.rook.domain.model.GameState
import com.rootlocalghost.rook.domain.model.Move
import com.rootlocalghost.rook.domain.model.Piece
import com.rootlocalghost.rook.domain.model.PieceColor
import com.rootlocalghost.rook.domain.model.PieceType
import com.rootlocalghost.rook.domain.model.Square
import com.github.bhlangonijr.chesslib.Piece as LibPiece
import com.github.bhlangonijr.chesslib.PieceType as LibPieceType
import com.github.bhlangonijr.chesslib.Square as LibSquare
import com.github.bhlangonijr.chesslib.move.Move as LibMove

/**
 * Single source of truth for FIDE chess rules, FEN, SAN, and move legality backed by `chesslib`.
 */
object ChessRules {

    const val STANDARD_FEN: String = Constants.startStandardFENPosition

    fun initialState(): GameState = fromBoard(Board())

    fun fromFen(fen: String): GameState {
        val board = Board()
        board.loadFromFen(fen.trim())
        return fromBoard(board)
    }

    fun toFen(state: GameState): String = state.fen

    fun legalMoves(state: GameState): List<Move> {
        val board = toBoard(state)
        return board.legalMoves().map { it.toDomainMove() }
    }

    fun legalMovesFrom(state: GameState, from: Square): List<Move> {
        val board = toBoard(state)
        val libFrom = from.toLibSquare()
        return board.legalMoves()
            .filter { it.from == libFrom }
            .map { it.toDomainMove() }
    }

    fun isLegalMove(state: GameState, move: Move): Boolean {
        val board = toBoard(state)
        if (move.from.index !in 0 until 64 || move.to.index !in 0 until 64) return false
        val libMove = try {
            move.toLibMove(state.sideToMove)
        } catch (_: Exception) {
            return false
        }
        return isLegalMove(board, libMove)
    }

    fun isLegalMove(board: Board, move: LibMove?): Boolean {
        if (move == null || move.from == LibSquare.NONE || move.to == LibSquare.NONE) return false
        val fromPiece = try {
            board.getPiece(move.from)
        } catch (_: Exception) {
            return false
        }
        if (fromPiece == null || fromPiece == LibPiece.NONE) return false
        return try {
            board.isMoveLegal(move, true)
        } catch (_: Exception) {
            false
        }
    }

    fun applyMove(state: GameState, move: Move): GameState {
        val board = toBoard(state)
        val libMove = move.toLibMove(state.sideToMove)
        require(board.doMove(libMove, true)) { "Illegal move: ${move.uci}" }
        return fromBoard(board)
    }

    fun isInCheck(state: GameState): Boolean = state.isCheck

    fun isCheckmate(state: GameState): Boolean = state.isCheckmate

    fun isStalemate(state: GameState): Boolean = state.isStalemate

    fun isInsufficientMaterial(state: GameState): Boolean = state.isInsufficientMaterial

    fun isThreefoldRepetition(state: GameState): Boolean = state.isThreefoldRepetition

    fun parseUciMove(uci: String, state: GameState): Move? {
        val board = try {
            toBoard(state)
        } catch (_: Exception) {
            return null
        }
        val parsed = parseUciMove(uci, board) ?: return null
        return try {
            parsed.toDomainMove()
        } catch (_: Exception) {
            null
        }
    }

    fun parseUciMove(uci: String, board: Board): LibMove? {
        val clean = uci.trim().lowercase()
        if (clean.isBlank() || clean in setOf("0000", "none", "(none)") || clean.length !in 4..5) {
            return null
        }

        val from = parseLibSquare(clean.substring(0, 2)) ?: return null
        val to = parseLibSquare(clean.substring(2, 4)) ?: return null
        val fromPiece = try {
            board.getPiece(from)
        } catch (_: Exception) {
            return null
        }
        if (fromPiece == null || fromPiece == LibPiece.NONE) return null

        val promotion = if (clean.length == 5) {
            when (clean[4]) {
                'q' -> if (board.sideToMove == Side.WHITE) LibPiece.WHITE_QUEEN else LibPiece.BLACK_QUEEN
                'r' -> if (board.sideToMove == Side.WHITE) LibPiece.WHITE_ROOK else LibPiece.BLACK_ROOK
                'b' -> if (board.sideToMove == Side.WHITE) LibPiece.WHITE_BISHOP else LibPiece.BLACK_BISHOP
                'n' -> if (board.sideToMove == Side.WHITE) LibPiece.WHITE_KNIGHT else LibPiece.BLACK_KNIGHT
                else -> return null
            }
        } else {
            LibPiece.NONE
        }
        val move = LibMove(from, to, promotion)
        return move.takeIf { isLegalMove(board, it) }
    }

    fun toSan(move: Move, state: GameState): String {
        val moveList = MoveList(state.fen)
        val libMove = move.toLibMove(state.sideToMove)
        return try {
            moveList.add(libMove)
            moveList.toSanArray().firstOrNull() ?: move.uci
        } catch (_: Exception) {
            move.uci
        }
    }

    fun parseSan(rawSan: String, state: GameState): Move? {
        val clean = rawSan.trim()
            .replace("!", "")
            .replace("?", "")
            .replace("0-0-0", "O-O-O")
            .replace("0-0", "O-O")
        if (clean.isEmpty()) return null

        return try {
            val moveList = MoveList(state.fen)
            moveList.loadFromSan(clean)
            val parsed = moveList.firstOrNull() ?: return null
            val domain = parsed.toDomainMove()
            if (isLegalMove(state, domain)) domain else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Evaluates a full sequence of moves from a starting FEN (used for threefold repetition
     * detection across game history, since a single FEN does not encode prior positions).
     */
    fun stateAfterHistory(startFen: String, moves: List<Move>): GameState {
        val board = Board()
        board.loadFromFen(startFen)
        for (m in moves) {
            val libMove = m.toLibMove(board.sideToMove.toDomainColor())
            if (!board.doMove(libMove, true)) break
        }
        return fromBoard(board)
    }

    private fun toBoard(state: GameState): Board {
        return Board().apply { loadFromFen(state.fen) }
    }

    private fun parseLibSquare(value: String): LibSquare? = try {
        LibSquare.fromValue(value.uppercase()).takeIf { it != LibSquare.NONE }
    } catch (_: Exception) {
        null
    }

    private fun fromBoard(board: Board): GameState {
        val squares = List(64) { idx ->
            val libSq = LibSquare.squareAt(idx)
            board.getPiece(libSq).toDomainPiece()
        }
        val whiteCr = board.getCastleRight(Side.WHITE)
        val blackCr = board.getCastleRight(Side.BLACK)
        val castling = CastlingRights(
            whiteKingSide = whiteCr == CastleRight.KING_SIDE || whiteCr == CastleRight.KING_AND_QUEEN_SIDE,
            whiteQueenSide = whiteCr == CastleRight.QUEEN_SIDE || whiteCr == CastleRight.KING_AND_QUEEN_SIDE,
            blackKingSide = blackCr == CastleRight.KING_SIDE || blackCr == CastleRight.KING_AND_QUEEN_SIDE,
            blackQueenSide = blackCr == CastleRight.QUEEN_SIDE || blackCr == CastleRight.KING_AND_QUEEN_SIDE
        )
        val ep = board.enPassant.takeIf { it != LibSquare.NONE }?.let {
            Square.fromAlgebraic(it.value().lowercase())
        }

        return GameState(
            fen = board.fen,
            board = squares,
            sideToMove = board.sideToMove.toDomainColor(),
            castlingRights = castling,
            enPassantTarget = ep,
            halfMoveClock = board.halfMoveCounter,
            fullMoveNumber = board.moveCounter,
            isCheck = board.isKingAttacked,
            isCheckmate = board.isMated,
            isStalemate = board.isStaleMate,
            isInsufficientMaterial = board.isInsufficientMaterial,
            isThreefoldRepetition = board.isRepetition,
            isDraw = board.isDraw
        )
    }

    private fun Side.toDomainColor(): PieceColor =
        if (this == Side.WHITE) PieceColor.WHITE else PieceColor.BLACK

    private fun Square.toLibSquare(): LibSquare =
        LibSquare.fromValue(this.algebraic.uppercase())

    private fun LibPiece.toDomainPiece(): Piece? {
        if (this == LibPiece.NONE) return null
        val color = if (pieceSide == Side.WHITE) PieceColor.WHITE else PieceColor.BLACK
        val type = when (pieceType) {
            LibPieceType.PAWN -> PieceType.PAWN
            LibPieceType.KNIGHT -> PieceType.KNIGHT
            LibPieceType.BISHOP -> PieceType.BISHOP
            LibPieceType.ROOK -> PieceType.ROOK
            LibPieceType.QUEEN -> PieceType.QUEEN
            LibPieceType.KING -> PieceType.KING
            else -> return null
        }
        return Piece(type, color)
    }

    private fun Move.toLibMove(side: PieceColor): LibMove {
        val libFrom = from.toLibSquare()
        val libTo = to.toLibSquare()
        val libPromo = when (promotion) {
            PieceType.QUEEN -> if (side == PieceColor.WHITE) LibPiece.WHITE_QUEEN else LibPiece.BLACK_QUEEN
            PieceType.ROOK -> if (side == PieceColor.WHITE) LibPiece.WHITE_ROOK else LibPiece.BLACK_ROOK
            PieceType.BISHOP -> if (side == PieceColor.WHITE) LibPiece.WHITE_BISHOP else LibPiece.BLACK_BISHOP
            PieceType.KNIGHT -> if (side == PieceColor.WHITE) LibPiece.WHITE_KNIGHT else LibPiece.BLACK_KNIGHT
            else -> LibPiece.NONE
        }
        return LibMove(libFrom, libTo, libPromo)
    }

    private fun LibMove.toDomainMove(): Move {
        val fromSq = Square.fromAlgebraic(from.value().lowercase())!!
        val toSq = Square.fromAlgebraic(to.value().lowercase())!!
        val promo = when (promotion.pieceType) {
            LibPieceType.QUEEN -> PieceType.QUEEN
            LibPieceType.ROOK -> PieceType.ROOK
            LibPieceType.BISHOP -> PieceType.BISHOP
            LibPieceType.KNIGHT -> PieceType.KNIGHT
            else -> null
        }
        return Move(fromSq, toSq, promo)
    }
}
