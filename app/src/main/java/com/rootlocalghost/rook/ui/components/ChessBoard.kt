package com.rootlocalghost.rook.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rootlocalghost.rook.R
import com.rootlocalghost.rook.domain.chess.ChessRules
import com.rootlocalghost.rook.domain.model.GameState
import com.rootlocalghost.rook.domain.model.Move
import com.rootlocalghost.rook.domain.model.MoveClassification
import com.rootlocalghost.rook.domain.model.Piece
import com.rootlocalghost.rook.domain.model.PieceColor
import com.rootlocalghost.rook.domain.model.PieceType
import com.rootlocalghost.rook.domain.model.Square
import com.rootlocalghost.rook.engine.BoardTheme
import com.rootlocalghost.rook.engine.PieceTheme
import com.rootlocalghost.rook.ui.theme.LocalReducedMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class BoardPalette(
    val lightSquare: Color,
    val darkSquare: Color,
    val highlightLastMove: Color,
    val highlightSelected: Color,
    val bestMoveArrow: Color
)

@Composable
fun rememberBoardPalette(
    theme: BoardTheme,
    matchBoardToMaterialTheme: Boolean = false
): BoardPalette {
    val cs = MaterialTheme.colorScheme
    return remember(theme, matchBoardToMaterialTheme, cs) {
        if (matchBoardToMaterialTheme) {
            return@remember BoardPalette(
                lightSquare = cs.surfaceContainerHighest,
                darkSquare = cs.primaryContainer,
                highlightLastMove = cs.tertiary.copy(alpha = 0.28f),
                highlightSelected = cs.primary.copy(alpha = 0.45f),
                bestMoveArrow = cs.secondary.copy(alpha = 0.82f)
            )
        }
        when (theme) {
            BoardTheme.ROOK_LIME -> BoardPalette(
                lightSquare = Color(0xFFEDF7DE),
                darkSquare = Color(0xFF6A9D36),
                highlightLastMove = Color(0x99D8EF68),
                highlightSelected = Color(0xAA88F20E),
                bestMoveArrow = Color(0xCC7CE300)
            )
            BoardTheme.MIDNIGHT_LIME -> BoardPalette(
                lightSquare = Color(0xFF2C3627),
                darkSquare = Color(0xFF182115),
                highlightLastMove = Color(0x6688F20E),
                highlightSelected = Color(0x888FF716),
                bestMoveArrow = Color(0xCC8FF716)
            )
            BoardTheme.ROOK_SAGE -> BoardPalette(
                lightSquare = Color(0xFFF3F4E5),
                darkSquare = Color(0xFF879B7A),
                highlightLastMove = Color(0x88EBD760),
                highlightSelected = cs.primary.copy(alpha = 0.45f),
                bestMoveArrow = cs.primary.copy(alpha = 0.85f)
            )
            BoardTheme.CLASSIC_WOOD -> BoardPalette(
                lightSquare = Color(0xFFF0D9B5),
                darkSquare = Color(0xFFB58863),
                highlightLastMove = Color(0x88F6D860),
                highlightSelected = cs.primary.copy(alpha = 0.45f),
                bestMoveArrow = Color(0xCC7CE300)
            )
            BoardTheme.SLATE_BLUE -> BoardPalette(
                lightSquare = Color(0xFFEAE9D2),
                darkSquare = Color(0xFF4B7399),
                highlightLastMove = Color(0x88F6D860),
                highlightSelected = cs.primary.copy(alpha = 0.45f),
                bestMoveArrow = Color(0xCC7CE300)
            )
            BoardTheme.WALNUT_FOREST -> BoardPalette(
                lightSquare = Color(0xFFE8DCC8),
                darkSquare = Color(0xFF5B6D49),
                highlightLastMove = Color(0x88D8EF68),
                highlightSelected = cs.primary.copy(alpha = 0.45f),
                bestMoveArrow = Color(0xCC88F20E)
            )
        }
    }
}

fun pieceDrawableRes(piece: Piece): Int = when (piece.color) {
    PieceColor.WHITE -> when (piece.type) {
        PieceType.KING -> R.drawable.ic_piece_wk
        PieceType.QUEEN -> R.drawable.ic_piece_wq
        PieceType.ROOK -> R.drawable.ic_piece_wr
        PieceType.BISHOP -> R.drawable.ic_piece_wb
        PieceType.KNIGHT -> R.drawable.ic_piece_wn
        PieceType.PAWN -> R.drawable.ic_piece_wp
    }

    PieceColor.BLACK -> when (piece.type) {
        PieceType.KING -> R.drawable.ic_piece_bk
        PieceType.QUEEN -> R.drawable.ic_piece_bq
        PieceType.ROOK -> R.drawable.ic_piece_br
        PieceType.BISHOP -> R.drawable.ic_piece_bb
        PieceType.KNIGHT -> R.drawable.ic_piece_bn
        PieceType.PAWN -> R.drawable.ic_piece_bp
    }
}

private data class GlidingPiece(
    val piece: Piece,
    val from: Square,
    val to: Square
)

private fun findGlidingPieces(
    previousBoard: List<Piece?>,
    currentBoard: List<Piece?>
): List<GlidingPiece> {
    if (previousBoard.size != 64 || currentBoard.size != 64) return emptyList()
    val removed = previousBoard.indices.mapNotNull { index ->
        val oldPiece = previousBoard[index]
        if (oldPiece != null && currentBoard[index] != oldPiece) Square(index) to oldPiece else null
    }.toMutableList()
    val added = currentBoard.indices.mapNotNull { index ->
        val newPiece = currentBoard[index]
        if (newPiece != null && previousBoard[index] != newPiece) Square(index) to newPiece else null
    }
    if (removed.size > 4 || added.isEmpty() || added.size > 4) return emptyList()

    val glides = added.mapNotNull { (to, piece) ->
        val source = removed
            .filter { it.second.color == piece.color }
            .minByOrNull { if (it.second.type == piece.type) 0 else 1 }
            ?: return@mapNotNull null
        removed.remove(source)
        GlidingPiece(piece = piece, from = source.first, to = to)
    }
    return glides.takeIf { it.isNotEmpty() && it.size <= 2 }.orEmpty()
}

@Composable
private fun GlidingPieceImage(
    piece: Piece,
    pieceTheme: PieceTheme,
    start: Offset,
    end: Offset,
    size: androidx.compose.ui.unit.Dp,
    transitionKey: String,
    pieceGlideSpeed: Float,
    springMotionIntensity: Float,
    onAnimationFinished: () -> Unit
) {
    val position = remember(transitionKey, start, end) {
        Animatable(start, Offset.VectorConverter)
    }
    LaunchedEffect(transitionKey, start, end) {
        position.animateTo(
            targetValue = end,
            animationSpec = spring(
                dampingRatio = (1f / springMotionIntensity.coerceAtLeast(0.5f)).coerceIn(0.55f, 1.15f),
                stiffness = 520f * pieceGlideSpeed.coerceIn(0.5f, 1.5f)
            )
        )
        onAnimationFinished()
    }
    Image(
        painter = painterResource(id = pieceDrawableRes(piece)),
        contentDescription = "${piece.color.name.lowercase()} ${piece.type.name.lowercase()} moving",
        modifier = Modifier
            .offset {
                IntOffset(position.value.x.roundToInt(), position.value.y.roundToInt())
            }
            .size(size)
                .padding(2.dp),
        colorFilter = pieceTint(piece, pieceTheme)
    )
}

private fun pieceTint(piece: Piece, theme: PieceTheme): ColorFilter? {
    val tint = when (theme) {
        PieceTheme.NEO -> return null
        PieceTheme.CLASSIC -> if (piece.color == PieceColor.WHITE) {
            Color(0xFFF7F2E8)
        } else {
            Color(0xFF3E3A36)
        }
        PieceTheme.SOLID -> if (piece.color == PieceColor.WHITE) {
            Color(0xFFFFFFFF)
        } else {
            Color(0xFF4A4E57)
        }
        PieceTheme.MINIMAL -> if (piece.color == PieceColor.WHITE) {
            Color(0xFFEFF5E9)
        } else {
            Color(0xFF2D3827)
        }
    }
    return ColorFilter.tint(tint)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChessBoard(
    state: GameState,
    boardTheme: BoardTheme,
    pieceTheme: PieceTheme = PieceTheme.NEO,
    matchBoardToMaterialTheme: Boolean = false,
    isFlipped: Boolean,
    lastMove: Move?,
    lastMoveClassification: MoveClassification?,
    bestMoveUci: String?,
    secondaryBestMoveUci: String? = null,
    threatMoveUci: String? = null,
    suppressAnnotations: Boolean = false,
    showCoordinates: Boolean = true,
    showBestMoveArrow: Boolean = true,
    animatePieceGlide: Boolean = true,
    pieceGlideSpeed: Float = 1f,
    springMotionIntensity: Float = 1f,
    showGameOverOverlay: Boolean = true,
    onDismissGameOverOverlay: () -> Unit = {},
    onMovePlayed: (Move) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberBoardPalette(boardTheme, matchBoardToMaterialTheme)
    val reducedMotion = LocalReducedMotion.current

    var selectedSquare by remember(state) { mutableStateOf<Square?>(null) }
    val allLegalMoves by produceState<List<Move>?>(initialValue = null, state) {
        value = withContext(Dispatchers.Default) { ChessRules.legalMoves(state) }
    }
    val legalTargets = remember(allLegalMoves, selectedSquare) {
        allLegalMoves.orEmpty().filter { it.from == selectedSquare }
    }
    var pendingPromotionMoves by remember { mutableStateOf<List<Move>?>(null) }

    var draggingFrom by remember { mutableStateOf<Square?>(null) }
    var dragPointerPos by remember { mutableStateOf(Offset.Zero) }

    val parsedBestMove by produceState<Move?>(initialValue = null, bestMoveUci, state) {
        value = withContext(Dispatchers.Default) {
            bestMoveUci?.let { ChessRules.parseUciMove(it, state) }
        }
    }
    val parsedSecondaryMove by produceState<Move?>(initialValue = null, secondaryBestMoveUci, state) {
        value = withContext(Dispatchers.Default) {
            secondaryBestMoveUci?.let { ChessRules.parseUciMove(it, state) }
        }
    }
    val parsedThreatMove by produceState<Move?>(initialValue = null, threatMoveUci) {
        value = threatMoveUci?.let { uci ->
            val from = uci.take(2).let(Square::fromAlgebraic)
            val to = uci.drop(2).take(2).let(Square::fromAlgebraic)
            if (from != null && to != null) Move(from, to) else null
        }
    }
    val bestMove = parsedBestMove
    var previousBoard by remember { mutableStateOf(state.board) }
    var previousFlipped by remember { mutableStateOf(isFlipped) }
    val justFlipped = isFlipped != previousFlipped
    val glidingPieces = remember(state.board, justFlipped) {
        if (justFlipped) emptyList() else findGlidingPieces(previousBoard, state.board)
    }
    SideEffect {
        previousBoard = state.board
        previousFlipped = isFlipped
    }
    var completedGlideKeys by remember(state.fen) { mutableStateOf(emptySet<String>()) }
    val activeGlidingPieces = glidingPieces.filter { glide ->
        "${state.fen}:${glide.from.index}:${glide.to.index}" !in completedGlideKeys
    }
    val glidingDestinations = remember(activeGlidingPieces) {
        activeGlidingPieces.map { it.to }.toSet()
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .semantics { contentDescription = "Interactive chessboard" }
    ) {
        val boardPx = with(LocalDensity.current) { maxWidth.toPx() }
        val squarePx = boardPx / 8f
        val squareDp = maxWidth / 8

        fun screenCoordsToSquare(offset: Offset): Square? {
            val col = (offset.x / squarePx).toInt().coerceIn(0, 7)
            val row = (offset.y / squarePx).toInt().coerceIn(0, 7)
            val file = if (isFlipped) 7 - col else col
            val rank = if (isFlipped) row else 7 - row
            return Square.of(file, rank)
        }

        fun squareToTopLeftPx(sq: Square): Offset {
            val col = if (isFlipped) 7 - sq.file else sq.file
            val row = if (isFlipped) sq.rank else 7 - sq.rank
            return Offset(col * squarePx, row * squarePx)
        }

        fun tryPlayTo(target: Square, from: Square) {
            val matching = allLegalMoves.orEmpty().filter { it.from == from && it.to == target }
            if (matching.isEmpty()) {
                val tappedPiece = state.pieceAt(target)
                if (tappedPiece != null && tappedPiece.color == state.sideToMove) {
                    selectedSquare = target
                } else {
                    selectedSquare = null
                }
            } else if (matching.size == 1) {
                selectedSquare = null
                onMovePlayed(matching.first())
            } else {
                // Promotion choice
                pendingPromotionMoves = matching
            }
        }

        // 1. Board squares & coordinates
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(state, isFlipped) {
                    detectTapGestures { offset ->
                        val sq = screenCoordsToSquare(offset) ?: return@detectTapGestures
                        val sel = selectedSquare
                        if (sel != null && sel != sq && legalTargets.any { it.to == sq }) {
                            tryPlayTo(sq, sel)
                        } else {
                            val p = state.pieceAt(sq)
                            if (p != null && p.color == state.sideToMove) {
                                if (sel == sq) {
                                    selectedSquare = null
                                } else {
                                    selectedSquare = sq
                                }
                            } else {
                                selectedSquare = null
                            }
                        }
                    }
                }
                .pointerInput(state, isFlipped) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val sq = screenCoordsToSquare(offset) ?: return@detectDragGestures
                            val p = state.pieceAt(sq)
                            if (p != null && p.color == state.sideToMove) {
                                draggingFrom = sq
                                selectedSquare = sq
                                dragPointerPos = offset
                            }
                        },
                        onDrag = { change, _ ->
                            if (draggingFrom != null) {
                                change.consume()
                                dragPointerPos = change.position
                            }
                        },
                        onDragEnd = {
                            val from = draggingFrom
                            if (from != null) {
                                val targetSq = screenCoordsToSquare(dragPointerPos)
                                if (targetSq != null && targetSq != from) {
                                    tryPlayTo(targetSq, from)
                                }
                            }
                            draggingFrom = null
                            dragPointerPos = Offset.Zero
                        },
                        onDragCancel = {
                            draggingFrom = null
                            dragPointerPos = Offset.Zero
                        }
                    )
                }
        ) {
            for (row in 0 until 8) {
                for (col in 0 until 8) {
                    val file = if (isFlipped) 7 - col else col
                    val rank = if (isFlipped) row else 7 - row
                    val sq = Square.of(file, rank)
                    val isLight = (file + rank) % 2 != 0
                    val topLeft = Offset(col * squarePx, row * squarePx)

                    drawRect(
                        color = if (isLight) palette.lightSquare else palette.darkSquare,
                        topLeft = topLeft,
                        size = androidx.compose.ui.geometry.Size(squarePx, squarePx)
                    )

                    if (lastMove != null && (sq == lastMove.from || sq == lastMove.to)) {
                        drawRect(
                            color = palette.highlightLastMove,
                            topLeft = topLeft,
                            size = androidx.compose.ui.geometry.Size(squarePx, squarePx)
                        )
                    }

                    if (sq == selectedSquare) {
                        drawRect(
                            color = palette.highlightSelected,
                            topLeft = topLeft,
                            size = androidx.compose.ui.geometry.Size(squarePx, squarePx)
                        )
                    }

                }
            }

            // Legal move target indicators
            for (move in legalTargets) {
                val topLeft = squareToTopLeftPx(move.to)
                val center = topLeft + Offset(squarePx / 2f, squarePx / 2f)
                val isCapture = state.pieceAt(move.to) != null
                if (isCapture) {
                    drawCircle(
                        color = Color(0x66000000),
                        radius = squarePx * 0.42f,
                        center = center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = squarePx * 0.08f)
                    )
                } else {
                    drawCircle(
                        color = Color(0x55000000),
                        radius = squarePx * 0.16f,
                        center = center
                    )
                }
            }
        }

        // 2. Rank & File coordinate labels (subtle, high contrast)
        if (showCoordinates) for (i in 0 until 8) {
            val rankLabel = if (isFlipped) (i + 1).toString() else (8 - i).toString()
            val fileLabel = if (isFlipped) ('h' - i).toString() else ('a' + i).toString()
            val isLightRank = if (isFlipped) i % 2 != 0 else i % 2 == 0
            val isLightFile = if (isFlipped) i % 2 == 0 else i % 2 != 0

            Text(
                text = rankLabel,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (isLightRank) palette.darkSquare else palette.lightSquare,
                modifier = Modifier
                    .offset(x = 3.dp, y = squareDp * i + 2.dp)
            )
            Text(
                text = fileLabel,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (isLightFile) palette.darkSquare else palette.lightSquare,
                modifier = Modifier
                    .offset(x = squareDp * (i + 1) - 10.dp, y = squareDp * 8 - 14.dp)
            )
        }

        // 3. Pieces with spring-animated transitions (leave translucent ghost on drag origin)
        for (idx in 0 until 64) {
            val piece = state.board[idx] ?: continue
            val sq = Square(idx)
            if (animatePieceGlide && !reducedMotion && sq in glidingDestinations) continue
            val targetPos = squareToTopLeftPx(sq)
            val isDragged = draggingFrom == sq

            Image(
                painter = painterResource(id = pieceDrawableRes(piece)),
                contentDescription = "${piece.color.name.lowercase()} ${piece.type.name.lowercase()} on ${sq.algebraic}",
                modifier = Modifier
                    .offset {
                        IntOffset(
                            targetPos.x.roundToInt(),
                            targetPos.y.roundToInt()
                        )
                    }
                    .size(squareDp)
                    .padding(2.dp)
                    .alpha(if (isDragged) 0.32f else 1f),
                colorFilter = pieceTint(piece, pieceTheme)
            )
        }

        // Lifted floating piece pixel-centered under the finger/pointer
        val activeDragSquare = draggingFrom
        val activeDragPiece = activeDragSquare?.let { state.pieceAt(it) }
        if (activeDragSquare != null && activeDragPiece != null) {
            Image(
                painter = painterResource(id = pieceDrawableRes(activeDragPiece)),
                contentDescription = null,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (dragPointerPos.x - squarePx / 2f).roundToInt(),
                            (dragPointerPos.y - squarePx / 2f).roundToInt()
                        )
                    }
                    .size(squareDp)
                    .graphicsLayer {
                        scaleX = 1.14f
                        scaleY = 1.14f
                    }
                    .padding(1.dp),
                colorFilter = pieceTint(activeDragPiece, pieceTheme)
            )
        }

        if (animatePieceGlide && !reducedMotion) {
            activeGlidingPieces.forEach { glide ->
                val transitionKey = "${state.fen}:${glide.from.index}:${glide.to.index}"
                GlidingPieceImage(
                    piece = glide.piece,
                    pieceTheme = pieceTheme,
                    start = squareToTopLeftPx(glide.from),
                    end = squareToTopLeftPx(glide.to),
                    size = squareDp,
                    transitionKey = transitionKey,
                    pieceGlideSpeed = pieceGlideSpeed,
                    springMotionIntensity = springMotionIntensity,
                    onAnimationFinished = {
                        completedGlideKeys = completedGlideKeys + transitionKey
                    }
                )
            }
        }

        // 4. Multi-arrow overlays (PV #1, PV #2, dual played-vs-best, and dashed red threat arrow)
        if (!suppressAnnotations) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                fun drawBoardArrow(
                    move: Move,
                    color: Color,
                    dashed: Boolean = false,
                    widthFactor: Float = 0.14f
                ) {
                    val start = squareToTopLeftPx(move.from) + Offset(squarePx / 2f, squarePx / 2f)
                    val end = squareToTopLeftPx(move.to) + Offset(squarePx / 2f, squarePx / 2f)
                    val headLen = squarePx * 0.34f
                    val dx = move.to.file - move.from.file
                    val dy = move.to.rank - move.from.rank
                    val isKnightMove = (abs(dx) == 1 && abs(dy) == 2) || (abs(dx) == 2 && abs(dy) == 1)
                    val bend = if (!isKnightMove) {
                        start
                    } else if (abs(dx) == 2) {
                        Offset(end.x, start.y)
                    } else {
                        Offset(start.x, end.y)
                    }
                    val finalSegmentStart = if (isKnightMove) bend else start
                    val angle = atan2(
                        (end.y - finalSegmentStart.y).toDouble(),
                        (end.x - finalSegmentStart.x).toDouble()
                    )
                    val shortenEnd = Offset(
                        end.x - (cos(angle) * headLen * 0.55f).toFloat(),
                        end.y - (sin(angle) * headLen * 0.55f).toFloat()
                    )
                    val pathEffect = if (dashed) {
                        PathEffect.dashPathEffect(floatArrayOf(squarePx * 0.18f, squarePx * 0.14f), 0f)
                    } else null

                    val shaftPath = Path().apply {
                        moveTo(start.x, start.y)
                        if (isKnightMove) lineTo(bend.x, bend.y)
                        lineTo(shortenEnd.x, shortenEnd.y)
                    }
                    drawPath(
                        path = shaftPath,
                        color = color,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = squarePx * widthFactor,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = pathEffect
                        )
                    )

                    val p1 = Offset(
                        (end.x - headLen * cos(angle - Math.PI / 6)).toFloat(),
                        (end.y - headLen * sin(angle - Math.PI / 6)).toFloat()
                    )
                    val p2 = Offset(
                        (end.x - headLen * cos(angle + Math.PI / 6)).toFloat(),
                        (end.y - headLen * sin(angle + Math.PI / 6)).toFloat()
                    )
                    val arrowHead = Path().apply {
                        moveTo(end.x, end.y)
                        lineTo(p1.x, p1.y)
                        lineTo(p2.x, p2.y)
                        close()
                    }
                    drawPath(arrowHead, color = color)
                }

                // Dual played-move arrow on inaccuracies / mistakes / misses / blunders
                val isErrorMove = lastMoveClassification in setOf(
                    MoveClassification.INACCURACY,
                    MoveClassification.MISTAKE,
                    MoveClassification.MISS,
                    MoveClassification.BLUNDER
                )
                if (isErrorMove && lastMove != null) {
                    drawBoardArrow(
                        move = lastMove,
                        color = MoveClassificationVisuals.color(lastMoveClassification!!).copy(alpha = 0.65f),
                        widthFactor = 0.11f
                    )
                }

                // Secondary PV #2 arrow
                if (showBestMoveArrow && parsedSecondaryMove != null && parsedSecondaryMove != bestMove) {
                    drawBoardArrow(
                        move = parsedSecondaryMove!!,
                        color = Color(0x994B83E5),
                        widthFactor = 0.10f
                    )
                }

                // Primary PV #1 best-move arrow
                if (showBestMoveArrow && bestMove != null) {
                    drawBoardArrow(
                        move = bestMove,
                        color = palette.bestMoveArrow,
                        widthFactor = 0.14f
                    )
                }

                // Opponent threat arrow (dashed red)
                if (parsedThreatMove != null) {
                    drawBoardArrow(
                        move = parsedThreatMove!!,
                        color = Color(0xDDFF4D4F),
                        dashed = true,
                        widthFactor = 0.12f
                    )
                }
            }
        }

        if (!suppressAnnotations && lastMove != null && lastMoveClassification != null) {
            val destinationCol = if (isFlipped) 7 - lastMove.to.file else lastMove.to.file
            val destinationRow = if (isFlipped) lastMove.to.rank else 7 - lastMove.to.rank
            val badgeSize = 22.dp
            MoveClassificationBadge(
                classification = lastMoveClassification,
                compact = true,
                modifier = Modifier
                    .offset(
                        x = squareDp * (destinationCol + 1) - badgeSize - 2.dp,
                        y = squareDp * destinationRow + 2.dp
                    )
                    .size(badgeSize)
            )
        }

        if (showGameOverOverlay && isGameOver(state)) {
            val isDraw = !state.isCheckmate
            val whiteKing = state.board.indexOfFirst {
                it?.type == PieceType.KING && it.color == PieceColor.WHITE
            }.takeIf { it >= 0 }?.let(::Square)
            val blackKing = state.board.indexOfFirst {
                it?.type == PieceType.KING && it.color == PieceColor.BLACK
            }.takeIf { it >= 0 }?.let(::Square)
            val losingKing = when {
                isDraw -> null
                state.sideToMove == PieceColor.WHITE -> whiteKing
                else -> blackKing
            }
            val winningKing = when {
                isDraw -> null
                state.sideToMove == PieceColor.WHITE -> blackKing
                else -> whiteKing
            }
            listOfNotNull(whiteKing, blackKing).forEach { king ->
                val destinationCol = if (isFlipped) 7 - king.file else king.file
                val destinationRow = if (isFlipped) king.rank else 7 - king.rank
                Box(
                    modifier = Modifier
                        .offset(
                            x = squareDp * (destinationCol + 1) - 24.dp,
                            y = squareDp * destinationRow + 2.dp
                        )
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isDraw) Color(0xFF737780) else MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isDraw) "½" else if (king == losingKing) "#" else "♛",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            var showResultCard by remember(state.fen) { mutableStateOf(true) }
            if (showResultCard) {
                val result = when {
                    isDraw && state.isStalemate -> "Draw by stalemate"
                    isDraw -> "Draw"
                    state.sideToMove == PieceColor.WHITE -> "Black won by checkmate"
                    else -> "White won by checkmate"
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = result,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = {
                        showResultCard = false
                        onDismissGameOverOverlay()
                    }) { Text("×") }
                }
            }
        }
    }

    // Promotion picker dialog
    val promoChoices = pendingPromotionMoves
    if (promoChoices != null) {
        val color = state.sideToMove
        AlertDialog(
            onDismissRequest = { pendingPromotionMoves = null },
            title = { Text("Choose Promotion") },
            text = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    promoChoices.forEach { move ->
                        val type = move.promotion ?: PieceType.QUEEN
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable {
                                    pendingPromotionMoves = null
                                    selectedSquare = null
                                    onMovePlayed(move)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = pieceDrawableRes(Piece(type, color))),
                                contentDescription = type.name,
                                modifier = Modifier.size(40.dp)
                            )
                        }

                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingPromotionMoves = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun isGameOver(state: GameState): Boolean =
    state.isCheckmate || state.isStalemate || state.isDraw ||
        state.isInsufficientMaterial || state.isThreefoldRepetition
