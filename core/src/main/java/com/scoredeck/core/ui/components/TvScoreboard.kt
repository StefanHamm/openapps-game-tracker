package com.scoredeck.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.scoredeck.core.R
import com.scoredeck.core.model.CastScoreboardState

val TvBackground = Color(0xFF0C1017)
val TvSurface = Color(0xFF141A24)
val TvSurfaceLeader = Color(0xFF1A2334)
val TvBorder = Color(0xFF243044)
val TvGold = Color(0xFFFBBF24)
val TvText = Color(0xFFF1F5F9)
val TvMuted = Color(0xFF94A3B8)
val TvPositive = Color(0xFF34D399)
val TvNegative = Color(0xFFFB7185)

fun formatSignedScore(value: Int): String = if (value > 0) "+$value" else value.toString()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TvScaffold(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TvBackground)
            .padding(horizontal = 36.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = TvText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.titleMedium,
                color = TvMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CastTvWaiting(title: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            if (title.isNotBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = TvText
                )
            }
            Text(
                text = stringResource(R.string.cast_tv_waiting),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = TvMuted
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RankedScoreboardTv(
    title: String,
    scoreboard: CastScoreboardState?
) {
    if (scoreboard == null) {
        CastTvWaiting(title = title)
        return
    }
    val subtitle = buildString {
        append(stringResource(R.string.game_round_label, scoreboard.roundNumber))
        scoreboard.targetScore?.let {
            append("  ·  ")
            append(stringResource(R.string.game_target_badge, it))
        }
    }
    TvScaffold(
        title = "${scoreboard.gameTitle}  ·  ${scoreboard.groupName}",
        subtitle = subtitle
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                scoreboard.rankedScores,
                key = { _, entry -> entry.player.id }
            ) { index, entry ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = if (entry.isLeader) TvSurfaceLeader else TvSurface,
                    border = BorderStroke(
                        width = if (entry.isLeader) 2.dp else 1.dp,
                        color = if (entry.isLeader) TvGold else TvBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${index + 1}",
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = if (entry.isLeader) TvGold else TvMuted
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        PlayerAvatarBadge(
                            name = entry.player.name,
                            colorHex = entry.player.colorHex,
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.player.name,
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                                color = TvText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            entry.roundDelta?.let { delta ->
                                Text(
                                    text = formatSignedScore(delta),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (delta >= 0) TvPositive else TvNegative
                                )
                            }
                        }
                        if (entry.isLeader) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = TvGold,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Text(
                            text = entry.score.toString(),
                            style = MaterialTheme.typography.displaySmallEmphasized,
                            color = if (entry.isLeader) TvPositive else TvText
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TvPreviewDialog(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TvBackground)
        ) {
            content()
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp),
                shapes = ButtonDefaults.shapes(
                    shape = CircleShape,
                    pressedShape = RoundedCornerShape(12.dp)
                ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1E293B),
                    contentColor = TvText
                ),
                border = BorderStroke(1.dp, TvBorder),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.cast_close_preview),
                    style = MaterialTheme.typography.labelLargeEmphasized
                )
            }
        }
    }
}
