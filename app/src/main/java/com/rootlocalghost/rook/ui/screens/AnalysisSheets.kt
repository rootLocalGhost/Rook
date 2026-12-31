package com.rootlocalghost.rook.ui.screens

import android.content.ClipboardManager
import android.content.ClipData
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rootlocalghost.rook.data.SavedLibraryEntry
import com.rootlocalghost.rook.domain.chess.GameReport
import com.rootlocalghost.rook.domain.chess.GameReviewAnalysis
import com.rootlocalghost.rook.domain.model.MoveClassification
import com.rootlocalghost.rook.domain.model.MoveNode
import com.rootlocalghost.rook.domain.model.PgnGame
import com.rootlocalghost.rook.domain.model.PieceColor
import com.rootlocalghost.rook.ui.RetryDrillState
import com.rootlocalghost.rook.ui.components.MoveClassificationBadge
import com.rootlocalghost.rook.ui.theme.LocalRookColors
import com.rootlocalghost.rook.ui.theme.rookMonoStyle

@Composable
fun CoachBanner(
    message: String,
    canShowFollowUp: Boolean,
    isPlayingFollowUp: Boolean,
    onShowFollowUp: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val rookColors = LocalRookColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(rookColors.limeSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = null,
                    tint = rookColors.limeText,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (canShowFollowUp) {
                FilledTonalButton(
                    onClick = onShowFollowUp,
                    enabled = !isPlayingFollowUp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(2.dp))
                    Text(
                        if (isPlayingFollowUp) "Playing" else "Follow-Up",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
fun KeyMomentsStrip(
    mainline: List<MoveNode>,
    currentNodeId: String,
    onSelectNode: (MoveNode) -> Unit
) {
    val keyClasses = remember {
        setOf(
            MoveClassification.BRILLIANT,
            MoveClassification.GREAT,
            MoveClassification.TRICKY,
            MoveClassification.MISS,
            MoveClassification.BLUNDER
        )
    }
    val keyNodes = remember(mainline) {
        mainline.filter { it.eval?.classification in keyClasses }
    }
    if (keyNodes.isEmpty()) return

    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Key:",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp)
        )
        keyNodes.forEach { node ->
            val cls = node.eval?.classification ?: return@forEach
            val selected = node.id == currentNodeId
            val moveNo = (node.ply + 1) / 2
            val prefix = if (node.ply % 2 == 1) "$moveNo." else "$moveNo..."
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) cs.primaryContainer else cs.surfaceContainerLow)
                    .clickable { onSelectNode(node) }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MoveClassificationBadge(classification = cls, compact = true)
                Text(
                    text = "$prefix${node.san}",
                    style = rookMonoStyle(MaterialTheme.typography.labelSmall.fontSize),
                    color = if (selected) cs.onPrimaryContainer else cs.onSurface
                )
            }
        }
    }
}

@Composable
fun RetryDrillBanner(
    drill: RetryDrillState,
    onRevealBest: () -> Unit,
    onNext: () -> Unit,
    onExit: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val rookColors = LocalRookColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = rookColors.limeSoft,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (drill.isComplete) {
                        "Retry Mistakes Complete"
                    } else {
                        "Retry Mistakes · ${drill.currentIndex + 1} / ${drill.total}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = rookColors.limeText
                )
                TextButton(onClick = onExit, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Exit", color = cs.onPrimaryContainer)
                }
            }
            Text(
                text = drill.feedback ?: "Find a better move on the board.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onPrimaryContainer
            )
            if (!drill.isComplete) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRevealBest) {
                        Text("Show Best")
                    }
                    Button(onClick = onNext) {
                        Text("Next")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GameReportSheet(
    game: PgnGame,
    report: GameReport,
    onStartRetryDrill: (PieceColor?) -> Unit,
    onFilterBadge: (MoveClassification) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val rookColors = LocalRookColors.current
    var copiedNotice by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Game Report", style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReportSideCard(
                    title = game.headers.white,
                    accuracy = report.whiteAccuracy,
                    estimatedElo = report.whiteEstimatedElo,
                    opening = report.whitePhases.opening,
                    middlegame = report.whitePhases.middlegame,
                    endgame = report.whitePhases.endgame,
                    modifier = Modifier.weight(1f)
                )
                ReportSideCard(
                    title = game.headers.black,
                    accuracy = report.blackAccuracy,
                    estimatedElo = report.blackEstimatedElo,
                    opening = report.blackPhases.opening,
                    middlegame = report.blackPhases.middlegame,
                    endgame = report.blackPhases.endgame,
                    modifier = Modifier.weight(1f)
                )
            }

            if (report.timeTroubleBlunders > 0) {
                Text(
                    text = "Time-trouble blunders/misses: ${report.timeTroubleBlunders}",
                    style = MaterialTheme.typography.labelMedium,
                    color = rookColors.danger
                )
            }

            Text("Badges (tap to filter moves)", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MoveClassification.entries.forEach { cls ->
                    val wCount = report.whiteCounts[cls] ?: 0
                    val bCount = report.blackCounts[cls] ?: 0
                    if (wCount > 0 || bCount > 0) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(cs.surfaceContainer)
                                .clickable {
                                    onFilterBadge(cls)
                                    onDismiss()
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            MoveClassificationBadge(classification = cls, compact = true)
                            Text(
                                text = "${cls.label}  W:$wCount B:$bCount",
                                style = rookMonoStyle(MaterialTheme.typography.labelSmall.fontSize),
                                color = cs.onSurface
                            )
                        }
                    }
                }
            }

            Text("Retry Mistakes Drill", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { onStartRetryDrill(PieceColor.WHITE); onDismiss() },
                    modifier = Modifier.weight(1f)
                ) { Text("White") }
                FilledTonalButton(
                    onClick = { onStartRetryDrill(PieceColor.BLACK); onDismiss() },
                    modifier = Modifier.weight(1f)
                ) { Text("Black") }
                Button(
                    onClick = { onStartRetryDrill(null); onDismiss() },
                    modifier = Modifier.weight(1f)
                ) { Text("Both") }
            }

            OutlinedButton(
                onClick = {
                    val pgn = GameReviewAnalysis.exportAnnotatedPgn(game)
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Annotated PGN", pgn))
                    copiedNotice = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (copiedNotice) "Annotated PGN copied!" else "Export Annotated PGN")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ReportSideCard(
    title: String,
    accuracy: Float,
    estimatedElo: Int,
    opening: Float?,
    middlegame: Float?,
    endgame: Float?,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val rookColors = LocalRookColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainer,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${accuracy.toInt()}%",
                style = rookMonoStyle(MaterialTheme.typography.headlineSmall.fontSize, FontWeight.Bold),
                color = rookColors.limeText
            )
            Text(
                text = "Est. Elo ~$estimatedElo",
                style = rookMonoStyle(MaterialTheme.typography.labelSmall.fontSize),
                color = cs.onSurfaceVariant
            )
            opening?.let { Text("Opn: ${it.toInt()}%", style = rookMonoStyle(MaterialTheme.typography.labelSmall.fontSize)) }
            middlegame?.let { Text("Mid: ${it.toInt()}%", style = rookMonoStyle(MaterialTheme.typography.labelSmall.fontSize)) }
            endgame?.let { Text("End: ${it.toInt()}%", style = rookMonoStyle(MaterialTheme.typography.labelSmall.fontSize)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryAndFenSheet(
    entries: List<SavedLibraryEntry>,
    hasActiveGame: Boolean,
    currentFen: String?,
    onSaveCurrent: () -> Unit,
    onLoadEntry: (SavedLibraryEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onLoadFen: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    var fenInput by remember { mutableStateOf("") }
    var copiedFen by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Library & FEN", style = MaterialTheme.typography.titleLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasActiveGame) {
                    FilledTonalButton(onClick = onSaveCurrent) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Game")
                    }
                }
                if (currentFen != null) {
                    OutlinedButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("FEN", currentFen))
                        copiedFen = true
                    }) {
                        Text(if (copiedFen) "FEN Copied" else "Copy FEN")
                    }
                }
            }

            OutlinedTextField(
                value = fenInput,
                onValueChange = { fenInput = it },
                label = { Text("Load FEN position") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = {
                        onLoadFen(fenInput)
                        onDismiss()
                    },
                    enabled = fenInput.isNotBlank()
                ) { Text("Load FEN") }
            }

            Text("Saved Games (${entries.size})", style = MaterialTheme.typography.titleSmall)
            if (entries.isEmpty()) {
                Text(
                    "No saved games yet. Save your current analysis to keep it here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((entries.size * 64).coerceAtMost(240).dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(cs.surfaceContainer)
                                .clickable {
                                    onLoadEntry(entry)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${entry.date} · ${entry.result}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDeleteEntry(entry.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete game")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
