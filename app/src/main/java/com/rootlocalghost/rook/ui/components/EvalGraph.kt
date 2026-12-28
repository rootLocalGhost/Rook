package com.rootlocalghost.rook.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.rootlocalghost.rook.domain.model.MoveNode
import com.rootlocalghost.rook.ui.theme.LocalReducedMotion
import kotlin.math.roundToInt

@Composable
fun EvalGraph(
    mainline: List<MoveNode>,
    currentNodeId: String,
    onSelectNode: (MoveNode) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val motionScheme = MaterialTheme.motionScheme
    if (mainline.isEmpty()) return

    val animatedScores = mainline.mapIndexed { index, node ->
        val targetScore = node.eval?.let { eval ->
            when {
                eval.terminalOutcome != null || eval.mateIn != null ->
                    eval.whiteAdvantageNormalized()
                else -> (eval.centipawns ?: 0).coerceIn(-1000, 1000) / 1000f
            }
        } ?: 0f
        key(node.id) {
            animateFloatAsState(
                targetValue = targetScore,
                animationSpec = if (reducedMotion) snap() else motionScheme.defaultSpatialSpec(),
                label = "evaluation-$index"
            ).value
        }
    }

    fun selectAt(x: Float, width: Float) {
        val index = if (mainline.size <= 1 || width <= 1f) {
            0
        } else {
            ((x / width).coerceIn(0f, 1f) * mainline.lastIndex)
                .roundToInt()
                .coerceIn(0, mainline.lastIndex)
        }
        onSelectNode(mainline[index])
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(cs.surfaceContainerLow)
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(12.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(mainline) {
                    detectTapGestures { offset -> selectAt(offset.x, size.width.toFloat()) }
                }
                .pointerInput(mainline) {
                    detectDragGestures(
                        onDragStart = { offset -> selectAt(offset.x, size.width.toFloat()) },
                        onDrag = { change, _ ->
                            change.consume()
                            selectAt(change.position.x, size.width.toFloat())
                        }
                    )
                }
        ) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas

            val midY = size.height / 2f
            val verticalRange = (midY - 6.dp.toPx()).coerceAtLeast(0f)
            val stepX = if (mainline.size <= 1) 0f else size.width / mainline.lastIndex
            fun xAt(index: Int): Float =
                if (mainline.size <= 1) size.width / 2f else index * stepX
            fun yAt(index: Int): Float = midY - animatedScores[index] * verticalRange

            drawLine(
                color = cs.outlineVariant,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx()
            )

            val points = mainline.mapIndexedNotNull { index, node ->
                if (node.eval == null) null else Offset(xAt(index), yAt(index))
            }
            if (points.isNotEmpty()) {
                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (index in 1 until points.size) {
                        val previous = points[index - 1]
                        val current = points[index]
                        val midpoint = Offset(
                            (previous.x + current.x) / 2f,
                            (previous.y + current.y) / 2f
                        )
                        quadraticTo(previous.x, previous.y, midpoint.x, midpoint.y)
                    }
                    lineTo(points.last().x, points.last().y)
                }
                val fillPath = Path().apply {
                    moveTo(points.first().x, midY)
                    lineTo(points.first().x, points.first().y)
                    for (index in 1 until points.size) {
                        val previous = points[index - 1]
                        val current = points[index]
                        val midpoint = Offset(
                            (previous.x + current.x) / 2f,
                            (previous.y + current.y) / 2f
                        )
                        quadraticTo(previous.x, previous.y, midpoint.x, midpoint.y)
                    }
                    lineTo(points.last().x, points.last().y)
                    lineTo(points.last().x, midY)
                    close()
                }
                drawPath(fillPath, color = cs.primary.copy(alpha = 0.16f))
                drawPath(
                    path = linePath,
                    color = cs.primary,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            mainline.forEachIndexed { index, node ->
                val eval = node.eval ?: return@forEachIndexed
                val point = Offset(xAt(index), yAt(index))
                val isSelected = node.id == currentNodeId
                if (isSelected) {
                    drawLine(
                        color = cs.primary,
                        start = Offset(point.x, 0f),
                        end = Offset(point.x, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                }

                val markerColor = eval.classification?.let(MoveClassificationVisuals::color)
                    ?: if (isSelected) cs.primary else null
                if (markerColor != null) {
                    if (isSelected) {
                        drawCircle(
                            color = cs.surface,
                            radius = 5.dp.toPx(),
                            center = point
                        )
                    }
                    drawCircle(
                        color = markerColor,
                        radius = if (isSelected) 4.dp.toPx() else 3.dp.toPx(),
                        center = point
                    )
                    if (isSelected) {
                        drawCircle(
                            color = cs.onSurface,
                            radius = 5.dp.toPx(),
                            center = point,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}
