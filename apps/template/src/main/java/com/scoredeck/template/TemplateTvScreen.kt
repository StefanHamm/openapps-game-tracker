package com.scoredeck.template

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import com.scoredeck.core.ui.components.TvText
import com.scoredeck.core.ui.components.formatSignedScore

private val RoundColumnWidth = 72.dp
private val PlayerColumnWidth = 148.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TemplateTvScreen(match: TemplateMatch?, gameTitle: String) {
    if (match == null) {
        CastTvWaiting(title = gameTitle)
        return
    }

    val rounds = match.recentRoundsForTv()
    val leaderId = match.leaderId()
    val subtitle = buildString {
        append(stringResource(CoreR.string.game_round_label, match.round))
        match.targetScore?.let {
            append("  ·  ")
            append(stringResource(CoreR.string.game_target_badge, it))
        }
    }

    TvScaffold(
        title = "$gameTitle  ·  ${match.groupName}",
        subtitle = subtitle
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(CoreR.string.cast_tv_total),
                        modifier = Modifier.width(RoundColumnWidth),
                        style = MaterialTheme.typography.labelLarge,
                        color = TvMuted
                    )
                    match.players.forEach { player ->
                        val isLeader = player.id == leaderId
                        Column(
                            modifier = Modifier.width(PlayerColumnWidth),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PlayerAvatarBadge(
                                name = player.name,
                                colorHex = player.colorHex,
                                size = 36.dp
                            )
                            Text(
                                text = player.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isLeader) TvGold else TvText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = (match.scores[player.id] ?: 0).toString(),
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                                color = if (isLeader) TvPositive else TvText
                            )
                        }
                    }
                }

                rounds.forEach { row ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = TvSurface,
                        border = BorderStroke(1.dp, TvBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(CoreR.string.cast_tv_round_short, row.roundNumber),
                                modifier = Modifier.width(RoundColumnWidth),
                                style = MaterialTheme.typography.titleMedium,
                                color = TvMuted,
                                textAlign = TextAlign.Center
                            )
                            match.players.forEach { player ->
                                val delta = row.deltas[player.id] ?: 0
                                Text(
                                    text = formatSignedScore(delta),
                                    modifier = Modifier.width(PlayerColumnWidth),
                                    style = MaterialTheme.typography.headlineSmallEmphasized,
                                    color = when {
                                        delta > 0 -> TvPositive
                                        delta < 0 -> TvNegative
                                        else -> TvMuted
                                    },
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
