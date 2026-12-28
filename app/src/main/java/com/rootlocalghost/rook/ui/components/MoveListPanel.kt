package com.rootlocalghost.rook.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rootlocalghost.rook.domain.model.MoveNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class IndexedMoveTree(
    val mainline: List<MoveNode>,
    val nodesById: Map<String, MoveNode>,
    val parentsById: Map<String, MoveNode>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoveListPanel(
    root: MoveNode,
    currentNodeId: String,
    onSelectNode: (MoveNode) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val indexedTree by produceState(
        initialValue = IndexedMoveTree(emptyList(), emptyMap(), emptyMap()),
        root
    ) {
        value = withContext(Dispatchers.Default) { indexMoveTree(root) }
    }
    val mainline = indexedTree.mainline

    if (mainline.isEmpty()) {
        Text(
            text = "No moves yet. Play on the board or import a PGN.",
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            modifier = modifier.padding(12.dp)
        )
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            mainline.forEach { node ->
                val isWhiteMove = node.ply % 2 == 1
                val moveNumber = (node.ply + 1) / 2
                val isSelected = node.id == currentNodeId
                val classification = node.eval?.classification

                if (isWhiteMove) {
                    Text(
                        text = "$moveNumber.",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .padding(start = 4.dp, end = 1.dp)
                    )
                }

                val nagStr = node.nags.joinToString("")

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) cs.primaryContainer
                            else cs.surfaceContainerHigh
                        )
                        .clickable { onSelectNode(node) }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = node.san,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) cs.onPrimaryContainer else cs.onSurface
                    )
                    if (classification != null) {
                        MoveClassificationBadge(classification)
                    }
                    if (nagStr.isNotEmpty()) {
                        Text(
                            text = nagStr,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) cs.onPrimaryContainer else cs.tertiary
                        )
                    }
                }

                // Inline variation pills if this node has alternative branches
                val parent = indexedTree.parentsById[node.id]
                if (parent != null && parent.children.size > 1 && parent.children.first().id == node.id) {
                    parent.children.drop(1).forEach { branchRoot ->
                        VariationInlineRow(
                            branchRoot = branchRoot,
                            currentNodeId = currentNodeId,
                            onSelectNode = onSelectNode
                        )
                    }
                }
            }
        }

        // Show comment for the currently selected node if present
        val selectedNode = indexedTree.nodesById[currentNodeId]
        val comment = selectedNode?.comment?.takeIf { it.isNotBlank() }
        if (comment != null) {
            Text(
                text = comment,
                style = MaterialTheme.typography.bodySmall,
                fontStyle = FontStyle.Italic,
                color = cs.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(cs.surfaceContainerLow)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun VariationInlineRow(
    branchRoot: MoveNode,
    currentNodeId: String,
    onSelectNode: (MoveNode) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val line = mutableListOf<MoveNode>()
    var cur: MoveNode? = branchRoot
    while (cur != null && line.size < 8) {
        line.add(cur)
        cur = cur.children.firstOrNull()
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(cs.surfaceContainerLow)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "(",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant
        )
        line.forEachIndexed { idx, node ->
            val moveNum = (node.ply + 1) / 2
            val prefix = when {
                node.ply % 2 == 1 -> "$moveNum."
                idx == 0 -> "$moveNum..."
                else -> ""
            }
            val selected = node.id == currentNodeId
            Text(
                text = "$prefix${node.san}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) cs.primary else cs.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onSelectNode(node) }
                    .padding(horizontal = 2.dp)
            )
        }
        Text(
            text = ")",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant
        )
    }
}

private fun indexMoveTree(root: MoveNode): IndexedMoveTree {
    val nodesById = HashMap<String, MoveNode>()
    val parentsById = HashMap<String, MoveNode>()
    val pending = ArrayDeque<MoveNode>()
    pending.addLast(root)
    while (pending.isNotEmpty()) {
        val node = pending.removeLast()
        nodesById[node.id] = node
        node.children.forEach { child ->
            parentsById[child.id] = node
            pending.addLast(child)
        }
    }

    val mainline = mutableListOf<MoveNode>()
    var cur = root.children.firstOrNull()
    while (cur != null) {
        mainline.add(cur)
        cur = cur.children.firstOrNull()
    }
    return IndexedMoveTree(mainline, nodesById, parentsById)
}
