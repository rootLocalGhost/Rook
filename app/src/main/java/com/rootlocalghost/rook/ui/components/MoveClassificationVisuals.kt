package com.rootlocalghost.rook.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rootlocalghost.rook.domain.model.MoveClassification
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object MoveClassificationVisuals {
    fun color(classification: MoveClassification): Color = when (classification) {
        MoveClassification.BRILLIANT -> Color(0xFF1BA8B0)
        MoveClassification.GREAT -> Color(0xFF4B83E5)
        MoveClassification.BEST -> Color(0xFF72B029)
        MoveClassification.EXCELLENT -> Color(0xFF81B64C)
        MoveClassification.GOOD -> Color(0xFF6B8E55)
        MoveClassification.BOOK -> Color(0xFFA88865)
        MoveClassification.TRICKY -> Color(0xFF8E44AD)
        MoveClassification.INACCURACY -> Color(0xFFF0C15C)
        MoveClassification.MISTAKE -> Color(0xFFE6912C)
        MoveClassification.MISS -> Color(0xFFFF6B6B)
        MoveClassification.BLUNDER -> Color(0xFFCA3431)
    }

    fun contentColor(classification: MoveClassification): Color = when (classification) {
        MoveClassification.BRILLIANT,
        MoveClassification.GREAT,
        MoveClassification.GOOD,
        MoveClassification.BOOK,
        MoveClassification.TRICKY,
        MoveClassification.BLUNDER -> Color.White
        MoveClassification.BEST,
        MoveClassification.EXCELLENT -> Color(0xFF0E2106)
        MoveClassification.INACCURACY,
        MoveClassification.MISTAKE -> Color(0xFF2B1800)
        MoveClassification.MISS -> Color(0xFF2B0000)
    }
}

/**
 * Circular badge displaying a crisp vector icon for each move classification.
 */
@Composable
fun MoveClassificationBadge(
    classification: MoveClassification,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val backgroundColor = MoveClassificationVisuals.color(classification)
    val iconColor = MoveClassificationVisuals.contentColor(classification)
    val badgeSize = if (compact) 18.dp else 22.dp

    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(CircleShape)
            .background(backgroundColor)
            .semantics { contentDescription = classification.label },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (compact) 3.dp else 4.dp)
        ) {
            when (classification) {
                MoveClassification.BRILLIANT -> drawDoubleExclamation(iconColor)
                MoveClassification.GREAT -> drawExclamation(iconColor, centerX = size.width * 0.5f)
                MoveClassification.BEST -> drawStar(iconColor)
                MoveClassification.EXCELLENT -> drawCheckmark(iconColor)
                MoveClassification.GOOD -> drawGoodCircle(iconColor)
                MoveClassification.BOOK -> drawOpenBook(iconColor)
                MoveClassification.TRICKY -> drawTrickySpark(iconColor)
                MoveClassification.INACCURACY -> drawQuestionExclamation(iconColor, flip = true)
                MoveClassification.MISTAKE -> drawQuestionMark(iconColor, centerX = size.width * 0.5f)
                MoveClassification.MISS -> drawCross(iconColor)
                MoveClassification.BLUNDER -> drawDoubleQuestion(iconColor)
            }
        }
    }
}

private fun DrawScope.drawExclamation(color: Color, centerX: Float, barWidthFactor: Float = 0.22f) {
    val strokeW = (size.width * barWidthFactor).coerceAtLeast(2f)
    drawLine(
        color = color,
        start = Offset(centerX, size.height * 0.14f),
        end = Offset(centerX, size.height * 0.62f),
        strokeWidth = strokeW,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = color,
        radius = strokeW * 0.58f,
        center = Offset(centerX, size.height * 0.84f)
    )
}

private fun DrawScope.drawDoubleExclamation(color: Color) {
    drawExclamation(color, centerX = size.width * 0.30f, barWidthFactor = 0.18f)
    drawExclamation(color, centerX = size.width * 0.70f, barWidthFactor = 0.18f)
}

private fun DrawScope.drawStar(color: Color) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.52f
    val outerR = size.minDimension * 0.48f
    val innerR = outerR * 0.44f
    val path = Path()
    for (i in 0 until 10) {
        val angle = (-PI / 2.0) + (i * PI / 5.0)
        val r = if (i % 2 == 0) outerR else innerR
        val x = cx + (cos(angle) * r).toFloat()
        val y = cy + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color)
}

private fun DrawScope.drawCheckmark(color: Color) {
    val strokeW = (size.minDimension * 0.20f).coerceAtLeast(2f)
    val path = Path().apply {
        moveTo(size.width * 0.16f, size.height * 0.54f)
        lineTo(size.width * 0.41f, size.height * 0.78f)
        lineTo(size.width * 0.86f, size.height * 0.24f)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawGoodCircle(color: Color) {
    drawCircle(
        color = color,
        radius = size.minDimension * 0.26f,
        center = Offset(size.width * 0.5f, size.height * 0.5f)
    )
}

private fun DrawScope.drawOpenBook(color: Color) {
    val strokeW = (size.minDimension * 0.13f).coerceAtLeast(1.4f)
    val path = Path().apply {
        // Left page
        moveTo(size.width * 0.5f, size.height * 0.30f)
        quadraticTo(size.width * 0.28f, size.height * 0.18f, size.width * 0.10f, size.height * 0.26f)
        lineTo(size.width * 0.10f, size.height * 0.76f)
        quadraticTo(size.width * 0.28f, size.height * 0.68f, size.width * 0.5f, size.height * 0.82f)
        // Right page
        quadraticTo(size.width * 0.72f, size.height * 0.68f, size.width * 0.90f, size.height * 0.76f)
        lineTo(size.width * 0.90f, size.height * 0.26f)
        quadraticTo(size.width * 0.72f, size.height * 0.18f, size.width * 0.5f, size.height * 0.30f)
        close()
    }
    drawPath(path, color = color, style = Stroke(width = strokeW, join = StrokeJoin.Round))
    drawLine(
        color = color,
        start = Offset(size.width * 0.5f, size.height * 0.30f),
        end = Offset(size.width * 0.5f, size.height * 0.82f),
        strokeWidth = strokeW,
        cap = StrokeCap.Round
    )
}

/**
 * Four-point diamond spark icon representing Chess.com's Tricky Move (!?).
 */
private fun DrawScope.drawTrickySpark(color: Color) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val outer = size.minDimension * 0.48f
    val inner = outer * 0.30f
    val path = Path().apply {
        moveTo(cx, cy - outer)
        quadraticTo(cx + inner * 0.4f, cy - inner * 0.4f, cx + outer, cy)
        quadraticTo(cx + inner * 0.4f, cy + inner * 0.4f, cx, cy + outer)
        quadraticTo(cx - inner * 0.4f, cy + inner * 0.4f, cx - outer, cy)
        quadraticTo(cx - inner * 0.4f, cy - inner * 0.4f, cx, cy - outer)
        close()
    }
    drawPath(path, color = color)
}

/**
 * Draws a smooth, single-path question mark so small badges stay crisp at every DPI.
 */
private fun DrawScope.drawQuestionMark(color: Color, centerX: Float, scale: Float = 1f) {
    val w = size.width * scale
    val h = size.height
    val strokeW = (size.minDimension * (0.16f * scale.coerceAtLeast(0.82f))).coerceAtLeast(1.8f)

    val left = centerX - w * 0.24f
    val right = centerX + w * 0.24f
    val top = h * 0.13f
    val stemBottom = h * 0.62f

    val path = Path().apply {
        // Start slightly up on the left shoulder of the hook
        moveTo(left, h * 0.30f)
        // Smooth rounded top arch curving down into the stem
        cubicTo(
            left, top - h * 0.02f,
            right, top - h * 0.02f,
            right, h * 0.31f
        )
        // Smooth elbow curve flowing straight down into the center stem
        cubicTo(
            right, h * 0.46f,
            centerX, h * 0.44f,
            centerX, stemBottom
        )
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawCircle(
        color = color,
        radius = strokeW * 0.56f,
        center = Offset(centerX, h * 0.84f)
    )
}

private fun DrawScope.drawDoubleQuestion(color: Color) {
    drawQuestionMark(color, centerX = size.width * 0.29f, scale = 0.78f)
    drawQuestionMark(color, centerX = size.width * 0.71f, scale = 0.78f)
}

private fun DrawScope.drawQuestionExclamation(color: Color, flip: Boolean) {
    if (flip) {
        drawQuestionMark(color, centerX = size.width * 0.32f, scale = 0.80f)
        drawExclamation(color, centerX = size.width * 0.76f, barWidthFactor = 0.16f)
    } else {
        drawExclamation(color, centerX = size.width * 0.24f, barWidthFactor = 0.16f)
        drawQuestionMark(color, centerX = size.width * 0.68f, scale = 0.80f)
    }
}

private fun DrawScope.drawCross(color: Color) {
    val strokeW = (size.minDimension * 0.20f).coerceAtLeast(2f)
    val pad = size.minDimension * 0.22f
    drawLine(
        color = color,
        start = Offset(pad, pad),
        end = Offset(size.width - pad, size.height - pad),
        strokeWidth = strokeW,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width - pad, pad),
        end = Offset(pad, size.height - pad),
        strokeWidth = strokeW,
        cap = StrokeCap.Round
    )
}
