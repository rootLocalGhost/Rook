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
        MoveClassification.BRILLIANT -> Color(0xFF00A6A6)
        MoveClassification.GREAT -> Color(0xFF2878D0)
        MoveClassification.BEST -> Color(0xFF2EAF53)
        MoveClassification.EXCELLENT -> Color(0xFF8BC34A)
        MoveClassification.GOOD -> Color(0xFF4F7D52)
        MoveClassification.BOOK -> Color(0xFF9C6B3F)
        MoveClassification.INACCURACY -> Color(0xFFE0AE24)
        MoveClassification.MISTAKE -> Color(0xFFEF861F)
        MoveClassification.BLUNDER -> Color(0xFFD64045)
    }

    fun contentColor(classification: MoveClassification): Color = when (classification) {
        MoveClassification.GREAT,
        MoveClassification.GOOD,
        MoveClassification.BOOK,
        MoveClassification.BLUNDER -> Color.White
        MoveClassification.BRILLIANT -> Color(0xFF062C30)
        MoveClassification.BEST -> Color(0xFF0B2C14)
        MoveClassification.EXCELLENT -> Color(0xFF20320A)
        MoveClassification.INACCURACY,
        MoveClassification.MISTAKE -> Color(0xFF352000)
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
