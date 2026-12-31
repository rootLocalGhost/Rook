package com.rootlocalghost.rook.domain.model

import androidx.compose.runtime.Immutable

enum class PieceType(val fenChar: Char, val sanLetter: String) {
    PAWN('p', ""),
    KNIGHT('n', "N"),
    BISHOP('b', "B"),
    ROOK('r', "R"),
    QUEEN('q', "Q"),
    KING('k', "K");

    companion object {
        fun fromSanChar(c: Char): PieceType? = when (c) {
            'N' -> KNIGHT
            'B' -> BISHOP
            'R' -> ROOK
            'Q' -> QUEEN
            'K' -> KING
            else -> null
        }

        fun fromPromotionChar(c: Char): PieceType? = when (c.lowercaseChar()) {
            'q' -> QUEEN
            'r' -> ROOK
            'b' -> BISHOP
            'n' -> KNIGHT
            else -> null
        }
    }
}

enum class PieceColor {
    WHITE,
    BLACK;

    val opposite: PieceColor get() = if (this == WHITE) BLACK else WHITE
}

@Immutable
data class Piece(
    val type: PieceType,
    val color: PieceColor
) {
    val fenChar: Char
        get() = if (color == PieceColor.WHITE) type.fenChar.uppercaseChar() else type.fenChar
}

/**
 * Board square in 0-indexed coordinates:
 * file 0..7 -> 'a'..'h'
 * rank 0..7 -> '1'..'8'
 */
@Immutable
@JvmInline
value class Square(val index: Int) {
    val file: Int get() = index and 7
    val rank: Int get() = index shr 3

    val algebraic: String
        get() = "${('a' + file)}${('1' + rank)}"

    companion object {
        fun of(file: Int, rank: Int): Square {
            require(file in 0..7 && rank in 0..7) { "Invalid square ($file, $rank)" }
            return Square((rank shl 3) or file)
        }

        fun fromAlgebraic(coord: String): Square? {
            if (coord.length != 2) return null
            val f = coord[0].lowercaseChar() - 'a'
            val r = coord[1] - '1'
            if (f !in 0..7 || r !in 0..7) return null
            return of(f, r)
        }
    }
}

@Immutable
data class Move(
    val from: Square,
    val to: Square,
    val promotion: PieceType? = null
) {
    val uci: String
        get() = buildString {
            append(from.algebraic)
            append(to.algebraic)
            if (promotion != null) {
                append(promotion.fenChar)
            }
        }
}

@Immutable
data class CastlingRights(
    val whiteKingSide: Boolean = true,
    val whiteQueenSide: Boolean = true,
    val blackKingSide: Boolean = true,
    val blackQueenSide: Boolean = true
) {
    fun toFenString(): String = buildString {
        if (whiteKingSide) append('K')
        if (whiteQueenSide) append('Q')
        if (blackKingSide) append('k')
        if (blackQueenSide) append('q')
        if (isEmpty()) append('-')
    }

    companion object {
        val NONE = CastlingRights(false, false, false, false)

        fun fromFen(token: String): CastlingRights {
            if (token == "-") return NONE
            return CastlingRights(
                whiteKingSide = 'K' in token,
                whiteQueenSide = 'Q' in token,
                blackKingSide = 'k' in token,
                blackQueenSide = 'q' in token
            )
        }
    }
}

@Immutable
data class GameState(
    val fen: String,
    val board: List<Piece?>, // 64 squares derived from chesslib.Board, index = rank * 8 + file
    val sideToMove: PieceColor = PieceColor.WHITE,
    val castlingRights: CastlingRights = CastlingRights(),
    val enPassantTarget: Square? = null,
    val halfMoveClock: Int = 0,
    val fullMoveNumber: Int = 1,
    val isCheck: Boolean = false,
    val isCheckmate: Boolean = false,
    val isStalemate: Boolean = false,
    val isInsufficientMaterial: Boolean = false,
    val isThreefoldRepetition: Boolean = false,
    val isDraw: Boolean = false
) {
    fun pieceAt(square: Square): Piece? = board[square.index]
    fun pieceAt(file: Int, rank: Int): Piece? = board[(rank shl 3) or file]
}

enum class MoveClassification(val symbol: String, val label: String) {
    BRILLIANT("!!", "Brilliant"),
    GREAT("!", "Great"),
    BEST("★", "Best"),
    EXCELLENT("✓", "Excellent"),
    GOOD("●", "Good"),
    BOOK("B", "Book"),
    TRICKY("!?", "Tricky"),
    INACCURACY("?!", "Inaccuracy"),
    MISTAKE("?", "Mistake"),
    MISS("×", "Miss"),
    BLUNDER("??", "Blunder")
}

enum class TerminalOutcome {
    WHITE_WIN,
    BLACK_WIN,
    DRAW
}

@Immutable
data class MoveEval(
    val centipawns: Int? = null,
    val mateIn: Int? = null,
    val bestMoveUci: String? = null,
    val classification: MoveClassification? = null,
    val cpLoss: Int? = null,
    val depth: Int = 0,
    val pvUciMoves: List<String> = emptyList(),
    val pvSanMoves: List<String> = emptyList(),
    val isBestMove: Boolean? = null,
    val winProbabilityLoss: Float? = null,
    val terminalOutcome: TerminalOutcome? = null
) {
    /**
     * Normalized white-perspective score in [-1f, +1f] for eval bar & graph.
     */
    fun whiteAdvantageNormalized(): Float {
        terminalOutcome?.let {
            return when (it) {
                TerminalOutcome.WHITE_WIN -> 1f
                TerminalOutcome.BLACK_WIN -> -1f
                TerminalOutcome.DRAW -> 0f
            }
        }
        mateIn?.let { mate ->
            return when {
                mate > 0 -> 1f
                mate < 0 -> -1f
                else -> 0f
            }
        }
        val cp = (centipawns ?: 0).coerceIn(-1000, 1000)
        // Smooth sigmoid-like clamping around +-1000 cp
        return (2.0 / (1.0 + kotlin.math.exp(-0.004 * cp)) - 1.0).toFloat().coerceIn(-1f, 1f)
    }

    fun formatShort(): String = when {
        terminalOutcome == TerminalOutcome.WHITE_WIN -> "#0"
        terminalOutcome == TerminalOutcome.BLACK_WIN -> "-#0"
        terminalOutcome == TerminalOutcome.DRAW -> "0.00"
        mateIn == 0 -> "0.00"
        mateIn != null -> if (mateIn > 0) "#$mateIn" else "-#${kotlin.math.abs(mateIn)}"
        centipawns != null -> {
            val pawns = centipawns / 100.0
            if (centipawns >= 0) "+%.2f".format(pawns) else "%.2f".format(pawns)
        }
        else -> "0.00"
    }
}

@Immutable
data class MoveNode(
    val id: String,
    val ply: Int,
    val move: Move?,
    val san: String,
    val stateAfter: GameState,
    val comment: String? = null,
    val nags: List<String> = emptyList(),
    val eval: MoveEval? = null,
    val clockSeconds: Int? = null,
    val parentId: String? = null,
    val children: List<MoveNode> = emptyList()
)

@Immutable
data class PgnHeaders(
    val event: String = "Casual Game",
    val site: String = "?",
    val date: String = "????.??.??",
    val round: String = "?",
    val white: String = "White",
    val black: String = "Black",
    val result: String = "*",
    val eco: String? = null,
    val whiteElo: String? = null,
    val blackElo: String? = null,
    val initialFen: String? = null,
    val extra: Map<String, String> = emptyMap()
)

@Immutable
data class PgnGame(
    val id: String,
    val headers: PgnHeaders,
    val root: MoveNode
) {
    /**
     * Returns the mainline nodes (excluding the root starting position).
     */
    fun mainline(): List<MoveNode> {
        val list = mutableListOf<MoveNode>()
        var current: MoveNode? = root.children.firstOrNull()
        while (current != null) {
            list.add(current)
            current = current.children.firstOrNull()
        }
        return list
    }

    fun findNode(id: String): MoveNode? {
        fun dfs(node: MoveNode): MoveNode? {
            if (node.id == id) return node
            for (child in node.children) {
                dfs(child)?.let { return it }
            }
            return null
        }
        return dfs(root)
    }
}
