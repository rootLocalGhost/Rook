package com.rootlocalghost.rook.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rootlocalghost.rook.domain.model.MoveClassification
import com.rootlocalghost.rook.domain.model.MoveNode
import com.rootlocalghost.rook.ui.theme.LocalReducedMotion
import com.rootlocalghost.rook.ui.theme.rookMonoStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
private data class MovePairRow(
    val moveNumber: Int,
    val white: MoveNode?,
    val black: MoveNode?
)

/**
 * Displays game moves in two aligned side-by-side columns (White and Black).
 */
@Composable
fun MoveListPanel(
    root: MoveNode,
    currentNodeId: String,
    onSelectNode: (MoveNode) -> Unit,
    badgeFilter: MoveClassification? = null,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val rows by produceState(initialValue = emptyList<MovePairRow>(), root, badgeFilter) {
        value = withContext(Dispatchers.Default) {
            buildMovePairs(root, badgeFilter)
        }
    }

    if (rows.isEmpty()) {
        Text(
            text = if (badgeFilter != null) {
                "No moves match the ${badgeFilter.label} filter."
            } else {
                "No moves yet. Play on the board or import a PGN."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            modifier = modifier.padding(12.dp)
        )
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Column headers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#",
                style = rookMonoStyle(MaterialTheme.typography.labelSmall.fontSize, FontWeight.SemiBold),
                color = cs.onSurfaceVariant,
                modifier = Modifier.width(30.dp)
            )
            Text(
                text = "White",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
            )
            Text(
                text = "Black",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
            )
        }
        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))

        rows.forEachIndexed { index, row ->
            key(row.moveNumber) {
                val stripeBg = if (index % 2 == 1) cs.surfaceContainer.copy(alpha = 0.45f) else cs.surfaceContainerLow
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(stripeBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${row.moveNumber}.",
                        style = rookMonoStyle(MaterialTheme.typography.labelSmall.fontSize, FontWeight.Medium),
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.width(30.dp)
                    )
                    MoveSideCell(
                        node = row.white,
                        isSelected = row.white?.id == currentNodeId,
                        onSelectNode = onSelectNode,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    MoveSideCell(
                        node = row.black,
                        isSelected = row.black?.id == currentNodeId,
                        onSelectNode = onSelectNode,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MoveSideCell(
    node: MoveNode?,
    isSelected: Boolean,
    onSelectNode: (MoveNode) -> Unit,
    modifier: Modifier = Modifier
) {
    if (node == null) {
        Box(modifier = modifier.padding(vertical = 6.dp))
        return
    }
    val cs = MaterialTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val motion = MaterialTheme.motionScheme
    val cornerRadius by animateDpAsState(
        targetValue = if (isSelected) 14.dp else 8.dp,
        animationSpec = if (reducedMotion) snap() else motion.fastSpatialSpec(),
        label = "move-cell-radius"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) cs.primaryContainer else cs.surfaceContainerLow.copy(alpha = 0f),
        animationSpec = if (reducedMotion) snap() else motion.fastEffectsSpec(),
        label = "move-cell-bg"
    )
    val classification = node.eval?.classification
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
            .clickable { onSelectNode(node) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (classification != null) {
            MoveClassificationBadge(
                classification = classification,
                compact = true
            )
        }
        Text(
            text = node.san,
            style = rookMonoStyle(
                fontSize = MaterialTheme.typography.bodySmall.fontSize,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isSelected) cs.onPrimaryContainer else cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun buildMovePairs(root: MoveNode, badgeFilter: MoveClassification?): List<MovePairRow> {
    val mainline = mutableListOf<MoveNode>()
    var current: MoveNode? = root.children.firstOrNull()
    while (current != null) {
        mainline.add(current)
        current = current.children.firstOrNull()
    }
    if (mainline.isEmpty()) return emptyList()

    val grouped = linkedMapOf<Int, Pair<MoveNode?, MoveNode?>>()
    for (node in mainline) {
        if (badgeFilter != null && node.eval?.classification != badgeFilter) continue
        val moveNumber = (node.ply + 1) / 2
        val existing = grouped[moveNumber] ?: (null to null)
        grouped[moveNumber] = if (node.ply % 2 == 1) {
            node to existing.second
        } else {
            existing.first to node
        }
    }
    return grouped.entries.map { (num, pair) ->
        MovePairRow(moveNumber = num, white = pair.first, black = pair.second)
    }
}
