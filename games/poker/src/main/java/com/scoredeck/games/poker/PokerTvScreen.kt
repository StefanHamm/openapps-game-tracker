package com.scoredeck.games.poker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.ui.components.CastTvWaiting
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.TvAccent
import com.scoredeck.core.ui.components.TvBorder
import com.scoredeck.core.ui.components.TvGold
import com.scoredeck.core.ui.components.TvMuted
import com.scoredeck.core.ui.components.TvNegative
import com.scoredeck.core.ui.components.TvPositive
import com.scoredeck.core.ui.components.TvScaffold
import com.scoredeck.core.ui.components.TvSurface
import com.scoredeck.core.ui.components.TvSurfaceLeader
import com.scoredeck.core.ui.components.TvText

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PokerTvScreen(match: PokerMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.poker_game_title))
        return
    }

    val ranked = match.rankedPlayers()
    val leaders = match.leaderIds()
    val roles = match.seatRoles()

    val blindsBadge = if (match.ante > 0) {
        stringResource(R.string.poker_blinds_ante_badge, match.smallBlind, match.bigBlind, match.ante)
    } else {
        stringResource(R.string.poker_blinds_badge, match.smallBlind, match.bigBlind)
    }
    val badges = buildList {
        add(blindsBadge)
        add(stringResource(R.string.poker_table_total_badge, match.totalChipsOnTable))
        if (match.recordedPotsCount > 0) {
            add(stringResource(R.string.poker_pots_count_short, match.recordedPotsCount))
        }
    }

    TvScaffold(
        title = "${stringResource(R.string.poker_game_title)}  ·  ${match.groupName}",
        subtitle = null,
        badges = badges
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            if (ranked.isEmpty()) {
                CastTvWaiting(title = "")
                return@BoxWithConstraints
            }
            val columns = when {
                ranked.size >= 5 && maxWidth >= 780.dp -> 3
                ranked.size >= 2 && maxWidth >= 520.dp -> 2
                else -> 1
            }
            val gap = 12.dp
            val rows = ranked.withIndex().chunked(columns)
            val compact = rows.size >= 3 || maxHeight < 360.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                rows.forEach { rowSeats ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        rowSeats.forEach { (index, seat) ->
                            PokerTvPlayerCard(
                                rank = index + 1,
                                seat = seat,
                                role = roles[seat.id],
                                isLeader = seat.id in leaders,
                                compact = compact,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        repeat(columns - rowSeats.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PokerTvPlayerCard(
    rank: Int,
    seat: PokerSeat,
    role: PokerSeatRole?,
    isLeader: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        seat.isBusted -> TvNegative.copy(alpha = 0.65f)
        isLeader -> TvGold
        else -> TvBorder
    }

    Surface(
        modifier = modifier.alpha(if (seat.sittingOut) 0.62f else 1f),
        shape = RoundedCornerShape(18.dp),
        color = if (isLeader && !seat.sittingOut) TvSurfaceLeader else TvSurface,
        border = BorderStroke(
            width = if (isLeader || seat.isBusted) 2.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (compact) 14.dp else 18.dp,
                    vertical = if (compact) 10.dp else 14.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "#$rank",
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLargeEmphasized,
                    fontWeight = FontWeight.Bold,
                    color = if (isLeader) TvGold else TvMuted
                )
                PlayerAvatarBadge(
                    name = seat.name,
                    colorHex = seat.colorHex,
                    size = if (compact) 28.dp else 34.dp
                )
                Text(
                    text = seat.name,
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TvText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (role != null) {
                    val roleRes = when (role) {
                        PokerSeatRole.DEALER -> R.string.poker_role_dealer_short
                        PokerSeatRole.DEALER_SMALL_BLIND -> R.string.poker_role_dealer_sb_short
                        PokerSeatRole.SMALL_BLIND -> R.string.poker_role_sb_short
                        PokerSeatRole.BIG_BLIND -> R.string.poker_role_bb_short
                    }
                    Surface(shape = CircleShape, color = TvAccent) {
                        Text(
                            text = stringResource(roleRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = TvText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "${seat.chips}",
                    style = if (compact) {
                        MaterialTheme.typography.headlineMediumEmphasized
                    } else {
                        MaterialTheme.typography.displaySmallEmphasized
                    },
                    fontWeight = FontWeight.ExtraBold,
                    color = if (seat.isBusted) TvNegative else TvText
                )

                val netColor = when {
                    seat.netProfit > 0 -> TvPositive
                    seat.netProfit < 0 -> TvNegative
                    else -> TvMuted
                }
                Text(
                    text = if (seat.netProfit == 0) {
                        stringResource(R.string.poker_net_even)
                    } else {
                        formatSignedChips(seat.netProfit)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = netColor
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.poker_buyin_count_inline, seat.buyInCount, seat.totalBuyIn),
                    style = MaterialTheme.typography.labelMedium,
                    color = TvMuted
                )
                if (seat.handsWon > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = TvGold
                        )
                        Text(
                            text = "${seat.handsWon}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TvGold
                        )
                    }
                }
            }
        }
    }
}
