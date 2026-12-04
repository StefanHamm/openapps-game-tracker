package com.scoredeck.games.scrabble

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.ui.components.CastTvWaiting
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.TvBorder
import com.scoredeck.core.ui.components.TvGold
import com.scoredeck.core.ui.components.TvMuted
import com.scoredeck.core.ui.components.TvNegative
import com.scoredeck.core.ui.components.TvPositive
import com.scoredeck.core.ui.components.TvScaffold
import com.scoredeck.core.ui.components.TvSurface
import com.scoredeck.core.ui.components.TvSurfaceLeader
import com.scoredeck.core.ui.components.TvText
import com.scoredeck.core.ui.components.formatSignedScore

private val TvScrabbleTileBg = Color(0xFFFEF3C7)
private val TvScrabbleTileFg = Color(0xFF451A03)
private val TvActiveBorder = Color(0xFF38BDF8)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScrabbleTvScreen(match: ScrabbleMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.scrabble_game_title))
        return
    }

    val leaders = match.leaderIds()
    val ranked = match.rankedPlayers()
    val recentTurns = match.recentTurnsForTv(limit = 8)
    val playerById = match.players.associateBy { it.id }

    val subtitle = buildString {
        if (match.isFinished) {
            append(stringResource(R.string.scrabble_tv_final))
        } else {
            append(stringResource(R.string.scrabble_turn_badge, match.turnCount + 1))
            append("  ·  ")
            append(stringResource(CoreR.string.game_round_label, match.currentRoundNumber))
        }
        append("  ·  ")
        append(match.tileSet.code)
    }

    TvScaffold(
        title = "${stringResource(R.string.scrabble_game_title)}  ·  ${match.groupName}",
        subtitle = subtitle
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Scoreboard Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ranked.forEach { player ->
                    val isLeader = player.id in leaders
                    val isUpNext = !match.isFinished && player.id == match.activePlayerId
                    val total = match.totalScore(player.id)
                    val bingos = match.bingoCount(player.id)
                    val rackDelta = match.rackDelta(player.id)

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.largeIncreased,
                        color = if (isLeader) TvSurfaceLeader else TvSurface,
                        border = BorderStroke(
                            width = if (isLeader || isUpNext) 2.dp else 1.dp,
                            color = when {
                                isUpNext -> TvActiveBorder
                                isLeader -> TvGold
                                else -> TvBorder
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PlayerAvatarBadge(
                                    name = player.name,
                                    colorHex = player.colorHex,
                                    size = 36.dp
                                )
                                Text(
                                    text = player.name,
                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                    color = TvText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isLeader) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = TvGold,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = total.toString(),
                                    style = MaterialTheme.typography.displaySmallEmphasized,
                                    color = if (isLeader) TvPositive else TvText
                                )
                                Column(horizontalAlignment = Alignment.End) {
                                    if (isUpNext) {
                                        Surface(
                                            shape = CircleShape,
                                            color = TvActiveBorder.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.scrabble_up_next_badge),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = TvActiveBorder,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (match.isFinished && rackDelta != 0) {
                                        Text(
                                            text = stringResource(
                                                R.string.scrabble_rack_delta_summary,
                                                formatSignedScore(rackDelta)
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (rackDelta > 0) TvPositive else TvNegative
                                        )
                                    }
                                    if (bingos > 0) {
                                        Text(
                                            text = if (bingos == 1) {
                                                stringResource(R.string.scrabble_bingo_single)
                                            } else {
                                                stringResource(R.string.scrabble_bingos_summary, bingos)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TvGold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Plays Feed
            Text(
                text = stringResource(R.string.scrabble_tv_recent_plays),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = TvMuted
            )

            if (recentTurns.isEmpty()) {
                Text(
                    text = stringResource(CoreR.string.cast_tv_waiting),
                    style = MaterialTheme.typography.titleLarge,
                    color = TvMuted,
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(recentTurns, key = { it.turnNumber }) { turn ->
                        val player = playerById[turn.playerId]
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = TvSurface,
                            border = BorderStroke(1.dp, TvBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "#${turn.turnNumber}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TvMuted,
                                    modifier = Modifier.width(44.dp)
                                )
                                if (player != null) {
                                    PlayerAvatarBadge(
                                        name = player.name,
                                        colorHex = player.colorHex,
                                        size = 32.dp
                                    )
                                    Text(
                                        text = player.name,
                                        style = MaterialTheme.typography.titleMediumEmphasized,
                                        color = TvText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(140.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    when (turn.kind) {
                                        ScrabbleTurnKind.PASS -> {
                                            Text(
                                                text = stringResource(R.string.scrabble_turn_pass),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TvMuted
                                            )
                                        }

                                        ScrabbleTurnKind.SWAP -> {
                                            Text(
                                                text = stringResource(R.string.scrabble_turn_swap),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TvMuted
                                            )
                                        }

                                        ScrabbleTurnKind.WORD -> {
                                            if (turn.word.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = TvScrabbleTileBg,
                                                    contentColor = TvScrabbleTileFg
                                                ) {
                                                    Text(
                                                        text = turn.word,
                                                        style = MaterialTheme.typography.titleMediumEmphasized,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                            if (turn.isBingo) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = TvGold.copy(alpha = 0.22f)
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.scrabble_bingo_badge),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = TvGold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (turn.kind == ScrabbleTurnKind.WORD) {
                                        formatSignedScore(turn.points)
                                    } else {
                                        "0"
                                    },
                                    style = MaterialTheme.typography.headlineSmallEmphasized,
                                    color = if (turn.points > 0) TvPositive else TvMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
