package com.scoredeck.games.wizard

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
fun WizardTvScreen(match: WizardMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.wizard_game_title))
        return
    }

    val rounds = match.recentRoundsForTv()
    val leaders = match.leaderIds()
    val roundSubtitle = stringResource(R.string.wizard_round_of_total, match.round, match.totalRounds)
    val subtitle = when (match.mode) {
        WizardGameMode.STANDARD -> roundSubtitle
        WizardGameMode.EXTENDED -> "$roundSubtitle  ·  ${stringResource(R.string.wizard_mode_extended)}"
        WizardGameMode.EXTREME -> "$roundSubtitle  ·  ${stringResource(R.string.wizard_mode_extreme)}"
    }

    TvScaffold(
        title = "${stringResource(R.string.wizard_game_title)}  ·  ${match.groupName}",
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
                                Column(
                                    modifier = Modifier.width(RoundColumnWidth),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = stringResource(CoreR.string.cast_tv_round_short, row.roundNumber),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TvMuted,
                                        textAlign = TextAlign.Center
                                    )
                                    if (row.bombedTricks > 0) {
                                        Text(
                                            text = "-${row.bombedTricks}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TvNegative,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                match.players.forEach { player ->
                                    if (match.isExtremeMode) {
                                        WizardExtremeTvCell(
                                            entry = row.entries[player.id],
                                            penalty = row.deltas[player.id],
                                            modifier = Modifier.width(PlayerColumnWidth)
                                        )
                                    } else {
                                        WizardTvCell(
                                            entry = row.entries[player.id],
                                            modifier = Modifier.width(PlayerColumnWidth)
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WizardTvCell(
    entry: WizardPlayerEntry?,
    modifier: Modifier = Modifier
) {
    val effectiveBid = entry?.effectiveBid
    val tricks = entry?.tricks
    val score = entry?.calculateScore()
    val cloudMarker = if ((entry?.cloudAdjustment ?: 0) != 0) "*" else ""
    val label = when {
        effectiveBid == null && tricks == null -> "–"
        else -> "${effectiveBid?.toString()?.plus(cloudMarker) ?: "–"}/${tricks ?: "–"}"
    }
    val scoreColor = when {
        score == null -> TvMuted
        entry.isExactHit -> TvPositive
        else -> TvNegative
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            color = TvText
        )
        if (score != null) {
            Text(
                text = formatSignedScore(score),
                style = MaterialTheme.typography.titleMedium,
                color = scoreColor
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WizardExtremeTvCell(
    entry: WizardPlayerEntry?,
    penalty: Int?,
    modifier: Modifier = Modifier
) {
    val isBlackMagician = entry?.isBlackMagician == true
    val badge = when {
        isBlackMagician -> "★"
        entry == null -> "–"
        entry.totalExtremeSeals == 0 -> "0"
        else -> "${entry.coloredSeals}/${entry.blackSeals}/${entry.whiteSeals}"
    }
    val scoreColor = when {
        penalty == null -> TvMuted
        penalty == 0 -> TvPositive
        else -> TvNegative
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = badge,
            style = MaterialTheme.typography.titleMedium,
            color = if (isBlackMagician) TvGold else TvText
        )
        if (penalty != null) {
            Text(
                text = if (penalty == 0) "0" else "+$penalty",
                style = MaterialTheme.typography.titleMedium,
                color = scoreColor
            )
        }
    }
}
