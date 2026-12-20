package com.rootlocalghost.rook.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rootlocalghost.rook.domain.model.MoveEval
import com.rootlocalghost.rook.engine.EngineRunnerState
import kotlinx.coroutines.flow.StateFlow
import com.rootlocalghost.rook.ui.theme.LocalReducedMotion

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EvaluationBar(
    eval: MoveEval?,
    isFlipped: Boolean,
    engineStateFlow: StateFlow<EngineRunnerState>? = null,
    useLiveEval: Boolean = false,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val motionScheme = MaterialTheme.motionScheme

    val liveState by engineStateFlow?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(EngineRunnerState()) }
    val displayEval = if (useLiveEval) liveState.pvLines.firstOrNull()?.eval ?: eval else eval
    val whiteAdv = displayEval?.whiteAdvantageNormalized() ?: 0f
    // Target fraction of the bar filled with White (0.04f..0.96f so label remains legible)
    val rawWhiteFraction = ((whiteAdv + 1f) / 2f).coerceIn(0.04f, 0.96f)
    val animatedWhiteFraction by animateFloatAsState(
        targetValue = rawWhiteFraction,
        animationSpec = if (reducedMotion) snap() else motionScheme.defaultSpatialSpec(),
        label = "evalBarFill"
    )

    val label = displayEval?.formatShort() ?: "0.0"
    val whiteIsWinning = (displayEval?.mateIn ?: 0) > 0 || (displayEval?.mateIn == null && (displayEval?.centipawns ?: 0) >= 0)

    val whiteBarColor = Color(0xFFF5F5F7)
    val blackBarColor = Color(0xFF1F222B)

    Box(
        modifier = modifier
            .width(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(blackBarColor)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .semantics { contentDescription = "Evaluation $label" }
    ) {
        Column(modifier = Modifier.fillMaxHeight().fillMaxWidth()) {
            if (isFlipped) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(animatedWhiteFraction)
                        .background(whiteBarColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight((1f - animatedWhiteFraction).coerceAtLeast(0.01f))
                        .background(blackBarColor)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight((1f - animatedWhiteFraction).coerceAtLeast(0.01f))
                        .background(blackBarColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(animatedWhiteFraction)
                        .background(whiteBarColor)
                )
            }
        }

        Text(
            text = label,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = if (whiteIsWinning) blackBarColor else whiteBarColor,
            maxLines = 1,
            modifier = Modifier
                .align(if (whiteIsWinning xor isFlipped) Alignment.BottomCenter else Alignment.TopCenter)
                .padding(vertical = 4.dp)
        )
    }
}
