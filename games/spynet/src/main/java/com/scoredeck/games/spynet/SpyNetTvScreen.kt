package com.scoredeck.games.spynet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.ui.components.CastTvWaiting
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.TvBorder
import com.scoredeck.core.ui.components.TvGold
import com.scoredeck.core.ui.components.TvMuted
import com.scoredeck.core.ui.components.TvPositive
import com.scoredeck.core.ui.components.TvScaffold
import com.scoredeck.core.ui.components.TvSurface
import com.scoredeck.core.ui.components.TvText

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpyNetTvScreen(match: SpyNetMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.spynet_game_title))
        return
    }

    val winningIds = match.winningSides().map { it.id }.toSet()
    val subtitle = when {
        match.decidedByFunding() -> stringResource(R.string.spynet_funding_decides)
        match.isSharedLead() -> stringResource(R.string.spynet_shared_lead)
        match.mode == SpyNetMode.TEAMS -> stringResource(R.string.spynet_mode_teams)
        else -> stringResource(R.string.spynet_mode_solo)
    }

    TvScaffold(
        title = "${stringResource(R.string.spynet_game_title)}  ·  ${match.groupName}",
        subtitle = subtitle
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            match.rankedSides().forEachIndexed { index, side ->
                val leading = side.id in winningIds
                val names = side.playerIds.mapNotNull { match.player(it)?.name }
                val title = if (names.size >= 2) {
                    stringResource(R.string.spynet_pair, names[0], names[1])
                } else {
                    names.firstOrNull().orEmpty()
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = TvSurface,
                    border = BorderStroke(
                        width = if (leading) 2.dp else 1.dp,
                        color = if (leading) TvGold else TvBorder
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
                            color = if (leading) TvGold else TvMuted
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                                color = if (leading) TvGold else TvText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pluralStringResource(R.plurals.spynet_funding_count, side.funding, side.funding),
                                style = MaterialTheme.typography.titleMedium,
                                color = TvMuted
                            )
                            if (side.playerIds.size > 1) {
                                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                    side.playerIds.forEach { playerId ->
                                        val player = match.player(playerId) ?: return@forEach
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            PlayerAvatarBadge(
                                                name = player.name,
                                                colorHex = player.colorHex,
                                                size = 28.dp
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = player.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TvText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = player.countingStars().toString(),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TvMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = side.stars.toString(),
                                style = MaterialTheme.typography.displaySmallEmphasized,
                                color = if (leading) TvPositive else TvText
                            )
                            Text(
                                text = pluralStringResource(R.plurals.spynet_star_count, side.stars, side.stars),
                                style = MaterialTheme.typography.titleMedium,
                                color = TvMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
