package com.rootlocalghost.rook.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rootlocalghost.rook.domain.model.MoveNode
import com.rootlocalghost.rook.ui.theme.LocalReducedMotion
import com.rootlocalghost.rook.ui.theme.LocalRookColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EvalGraph(
    mainline: List<MoveNode>,
    currentNodeId: String,
    onSelectNode: (MoveNode) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val rookColors = LocalRookColors.current
    val reducedMotion = LocalReducedMotion.current
    val motionScheme = MaterialTheme.motionScheme
    if (mainline.isEmpty()) return

    val scores = remember(mainline) {
        FloatArray(mainline.size) { index ->
            mainline[index].eval?.let { eval ->
                when {
                    eval.terminalOutcome != null || eval.mateIn != null ->
                        eval.whiteAdvantageNormalized()
                    else -> (eval.centipawns ?: 0).coerceIn(-1000, 1000) / 1000f
                }
            } ?: 0f
        }
    }

    val maxClock = remember(mainline) {
        mainline.mapNotNull { it.clockSeconds }.maxOrNull()?.coerceAtLeast(1)
    }

    val selectedIndex = remember(mainline, currentNodeId) {
        mainline.indexOfFirst { it.id == currentNodeId }.coerceAtLeast(0)
    }
    val selectedFractionTarget = if (mainline.size <= 1) {
        0.5f
    } else {
        selectedIndex.toFloat() / mainline.lastIndex.toFloat()
    }
    val animatedSelectedFraction by animateFloatAsState(
        targetValue = selectedFractionTarget,
        animationSpec = if (reducedMotion) snap() else motionScheme.fastSpatialSpec(),
        label = "eval-graph-playhead"
    )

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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(82.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surfaceContainerLow)
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(14.dp))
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
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val midY = heightPx / 2f
        val verticalRange = (midY - with(density) { 8.dp.toPx() }).coerceAtLeast(0f)

        fun fractionAt(index: Int): Float =
            if (mainline.size <= 1) 0.5f else index.toFloat() / mainline.lastIndex.toFloat()
        fun yPxAt(index: Int): Float = midY - scores[index] * verticalRange

        // 1. Edge-to-edge stretched curve, fill, midline, and optional clock bars
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLine(
                color = cs.outlineVariant,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx()
            )

            // Optional clock bars from PGN [%clk] comments
            if (maxClock != null && mainline.size > 1) {
                val barW = (size.width / mainline.size).coerceAtLeast(1.5f)
                val maxBarH = size.height * 0.16f
                mainline.forEachIndexed { index, node ->
                    val clk = node.clockSeconds ?: return@forEachIndexed
                    val h = ((clk.toFloat() / maxClock.toFloat()) * maxBarH).coerceAtLeast(2f)
                    val barColor = if (clk <= 30) Color(0xAAFF4D4F) else cs.onSurfaceVariant.copy(alpha = 0.22f)
                    drawRect(
                        color = barColor,
                        topLeft = Offset(fractionAt(index) * size.width - barW / 2f, size.height - h),
                        size = Size(barW * 0.8f, h)
                    )
                }
            }

            val points = ArrayList<Offset>(mainline.size)
            for (index in mainline.indices) {
                if (mainline[index].eval != null) {
                    points.add(Offset(fractionAt(index) * size.width, yPxAt(index)))
                }
            }
            if (points.isNotEmpty()) {
                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (index in 1 until points.size) {
                        val prev = points[index - 1]
                        val curr = points[index]
                        val mid = Offset((prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
                        quadraticTo(prev.x, prev.y, mid.x, mid.y)
                    }
                    lineTo(points.last().x, points.last().y)
                }
                val fillPath = Path().apply {
                    moveTo(points.first().x, midY)
                    lineTo(points.first().x, points.first().y)
                    for (index in 1 until points.size) {
                        val prev = points[index - 1]
                        val curr = points[index]
                        val mid = Offset((prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
                        quadraticTo(prev.x, prev.y, mid.x, mid.y)
                    }
                    lineTo(points.last().x, points.last().y)
                    lineTo(points.last().x, midY)
                    close()
                }
                drawPath(fillPath, color = rookColors.limeAccent.copy(alpha = 0.22f))
                drawPath(
                    path = linePath,
                    color = rookColors.limeText,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Active scrubber vertical line
            val playheadX = animatedSelectedFraction * size.width
            drawLine(
                color = rookColors.limeText,
                start = Offset(playheadX, 0f),
                end = Offset(playheadX, size.height),
                strokeWidth = 2.dp.toPx()
            )
        }

        // 2. Round Compose overlay dots (never stretched into ovals)
        val dotPx = with(density) { 6.dp.toPx() }
        mainline.forEachIndexed { index, node ->
            val classification = node.eval?.classification ?: return@forEachIndexed
            val dotX = fractionAt(index) * widthPx - dotPx / 2f
            val dotY = yPxAt(index) - dotPx / 2f
            Box(
                modifier = Modifier
                    .offset { IntOffset(dotX.roundToInt(), dotY.roundToInt()) }
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MoveClassificationVisuals.color(classification))
            )
        }

        // 3. Round active scrubber handle ring
        val handlePx = with(density) { 12.dp.toPx() }
        val handleX = animatedSelectedFraction * widthPx - handlePx / 2f
        val handleY = yPxAt(selectedIndex) - handlePx / 2f
        Box(
            modifier = Modifier
                .offset { IntOffset(handleX.roundToInt(), handleY.roundToInt()) }
                .size(12.dp)
                .clip(CircleShape)
                .background(cs.surface)
                .border(2.5.dp, rookColors.limeText, CircleShape)
        )
    }
}
