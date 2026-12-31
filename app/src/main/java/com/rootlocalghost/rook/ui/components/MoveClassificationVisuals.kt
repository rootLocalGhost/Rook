package com.rootlocalghost.rook.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rootlocalghost.rook.domain.model.MoveClassification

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

@Composable
fun MoveClassificationBadge(
    classification: MoveClassification,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val backgroundColor = MoveClassificationVisuals.color(classification)
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(backgroundColor)
            .semantics { contentDescription = classification.label },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = classification.symbol,
            style = MaterialTheme.typography.labelSmall,
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.Bold,
            color = MoveClassificationVisuals.contentColor(classification),
            modifier = Modifier.padding(
                horizontal = if (compact) 2.dp else 5.dp,
                vertical = if (compact) 1.dp else 2.dp
            )
        )
    }
}
