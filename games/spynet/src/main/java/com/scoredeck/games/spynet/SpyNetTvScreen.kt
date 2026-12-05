package com.scoredeck.games.spynet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.scoredeck.core.ui.components.TvSurfaceLeader
import com.scoredeck.core.ui.components.TvSurfaceMuted
import com.scoredeck.core.ui.components.TvText

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpyNetTvScreen(match: SpyNetMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.spynet_game_title))
        return
    }

    val winningIds = match.winningSides().map { it.id }.toSet()
    val rankedSides = match.rankedSides()
    val badges = buildList {
        add(
            if (match.mode == SpyNetMode.TEAMS) {
                stringResource(R.string.spynet_mode_teams)
            } else {
                stringResource(R.string.spynet_mode_solo)
            }
        )
        when {
            match.decidedByFunding() -> add(stringResource(R.string.spynet_funding_decides))
            match.isSharedLead() -> add(stringResource(R.string.spynet_shared_lead))
        }
    }

    TvScaffold(
        title = "${stringResource(R.string.spynet_game_title)}  ·  ${match.groupName}",
        subtitle = null,
        badges = badges
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            if (rankedSides.isEmpty()) {
                CastTvWaiting(title = "")
                return@BoxWithConstraints
            }
            val columns = if (maxWidth >= 600.dp && rankedSides.size >= 2) 2 else 1
            val gap = 12.dp
            val rows = rankedSides.withIndex().chunked(columns)
            val compactCards = rows.size >= 3 || maxHeight < 360.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                rows.forEach { rowSides ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        rowSides.forEach { (index, side) ->
                            SpyNetTvSideCard(
                                rank = index + 1,
                                match = match,
                                side = side,
                                leading = side.id in winningIds,
                                compact = compactCards,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        repeat(columns - rowSides.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpyNetTvSideCard(
    rank: Int,
    match: SpyNetMatch,
    side: SpyNetSide,
    leading: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val members = side.playerIds.mapNotNull { match.player(it) }
    val title = if (members.size >= 2) {
        stringResource(R.string.spynet_pair, members[0].name, members[1].name)
    } else {
        members.firstOrNull()?.name.orEmpty()
    }
    val pendingStars = members.sumOf { it.pendingStars() }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (leading) TvSurfaceLeader else TvSurface,
        border = BorderStroke(
            width = if (leading) 2.dp else 1.dp,
            color = if (leading) TvGold else TvBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 14.dp else 20.dp, vertical = if (compact) 10.dp else 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "#$rank",
                    style = if (compact) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        MaterialTheme.typography.titleLargeEmphasized
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (leading) TvGold else TvMuted,
                    maxLines = 1,
                    softWrap = false
                )
                if (members.size == 1) {
                    PlayerAvatarBadge(
                        name = members.first().name,
                        colorHex = members.first().colorHex,
                        size = if (compact) 34.dp else 44.dp
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = if (compact) {
                                MaterialTheme.typography.titleLargeEmphasized
                            } else {
                                MaterialTheme.typography.headlineSmallEmphasized
                            },
                            color = if (leading) TvGold else TvText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (leading) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = TvGold,
                                modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = TvSurfaceMuted,
                            border = BorderStroke(1.dp, TvBorder)
                        ) {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.spynet_funding_count,
                                    side.funding,
                                    side.funding
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = TvMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        if (pendingStars > 0 && !compact) {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.spynet_pending_stars,
                                    pendingStars,
                                    pendingStars
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = TvGold.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = side.stars.toString(),
                        style = if (compact) {
                            MaterialTheme.typography.headlineMediumEmphasized
                        } else {
                            MaterialTheme.typography.displaySmallEmphasized
                        },
                        color = if (leading) TvPositive else TvText,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = pluralStringResource(R.plurals.spynet_star_count, side.stars, side.stars),
                        style = MaterialTheme.typography.labelMedium,
                        color = TvMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (members.size > 1) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    members.forEach { player ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = TvSurfaceMuted,
                            border = BorderStroke(1.dp, TvBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PlayerAvatarBadge(
                                    name = player.name,
                                    colorHex = player.colorHex,
                                    size = if (compact) 26.dp else 32.dp
                                )
                                Text(
                                    text = player.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TvText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.spynet_funding_count,
                                        player.funding,
                                        player.funding
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TvMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "${player.countingStars()}★",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TvGold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
