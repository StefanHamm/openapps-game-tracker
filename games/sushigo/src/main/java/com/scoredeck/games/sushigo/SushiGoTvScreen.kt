package com.scoredeck.games.sushigo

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

private val RoundColumnWidth = 88.dp
private val PlayerColumnWidth = 148.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SushiGoTvScreen(match: SushiGoMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.sushigo_game_title))
        return
    }

    val rounds = match.roundsForTv()
    val leaders = match.leaderIds()
    val puddingTotals = match.puddingTotalsMap()
    val puddingBonuses = match.puddingBonuses()
    val showPuddingBonus = match.isFinished || match.isFinalRound
    val subtitle = if (match.isFinished) {
        stringResource(R.string.sushigo_final_badge)
    } else {
        stringResource(R.string.sushigo_round_of_total, match.round, match.totalRounds)
    }

    TvScaffold(
        title = "${stringResource(R.string.sushigo_game_title)}  ·  ${match.groupName}",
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
                        val isLeader = player.id in leaders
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
                                text = match.totalScore(player.id).toString(),
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                                color = if (isLeader) TvPositive else TvText
                            )
                        }
                    }
                }

                if (rounds.isEmpty()) {
                    Text(
                        text = stringResource(CoreR.string.cast_tv_waiting),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvMuted,
                        modifier = Modifier.padding(top = 24.dp)
                    )
                } else {
                    rounds.forEach { row ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = TvSurface,
                            border = BorderStroke(1.dp, TvBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp),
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
                                    val delta = row.roundDeltas[player.id] ?: 0
                                    val maki = row.makiBonuses[player.id] ?: 0
                                    Column(
                                        modifier = Modifier.width(PlayerColumnWidth),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = formatSignedScore(delta),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (delta > 0) TvPositive else TvText
                                        )
                                        if (maki > 0) {
                                            Text(
                                                text = stringResource(
                                                    R.string.sushigo_tv_maki_short,
                                                    formatSignedScore(maki)
                                                ),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = TvGold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Dedicated Pudding summary row
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = TvSurface,
                        border = BorderStroke(1.dp, TvBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.sushigo_tv_pudding_row),
                                modifier = Modifier.width(RoundColumnWidth),
                                style = MaterialTheme.typography.titleSmall,
                                color = TvGold,
                                textAlign = TextAlign.Center
                            )
                            match.players.forEach { player ->
                                val count = puddingTotals[player.id] ?: 0
                                val bonus = if (showPuddingBonus) (puddingBonuses[player.id] ?: 0) else 0
                                Column(
                                    modifier = Modifier.width(PlayerColumnWidth),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "×$count",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TvText
                                    )
                                    if (showPuddingBonus && bonus != 0) {
                                        Text(
                                            text = formatSignedScore(bonus),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (bonus > 0) TvPositive else TvNegative
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
