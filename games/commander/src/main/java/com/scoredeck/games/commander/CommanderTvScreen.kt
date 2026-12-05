package com.scoredeck.games.commander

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
import androidx.compose.material.icons.rounded.Explore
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
import com.scoredeck.core.ui.components.TvSurfaceMuted
import com.scoredeck.core.ui.components.TvText

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CommanderTvScreen(match: CommanderMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.commander_game_title))
        return
    }

    val ranked = match.rankedPlayers()
    val leaders = match.leaderIds()
    val badges = listOf(
        stringResource(R.string.commander_starting_life_badge, match.startingLife),
        stringResource(R.string.commander_turn_label, match.turn),
        stringResource(R.string.commander_survivors_badge, match.standingPlayers().size, match.players.size)
    )

    TvScaffold(
        title = "${stringResource(R.string.commander_game_title)}  ·  ${match.groupName}",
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
                            CommanderTvPlayerCard(
                                rank = index + 1,
                                match = match,
                                seat = seat,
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
private fun CommanderTvPlayerCard(
    rank: Int,
    match: CommanderMatch,
    seat: CommanderSeat,
    isLeader: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val playerAccent = Color(seat.colorHex)
    val borderColor = when {
        seat.isEliminated -> TvNegative.copy(alpha = 0.65f)
        isLeader -> TvGold
        else -> TvBorder
    }

    Surface(
        modifier = modifier.alpha(if (seat.isEliminated) 0.65f else 1f),
        shape = RoundedCornerShape(18.dp),
        color = if (isLeader && !seat.isEliminated) TvSurfaceLeader else TvSurface,
        border = BorderStroke(
            width = if (isLeader || seat.isEliminated) 2.dp else 1.dp,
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
                    size = if (compact) 34.dp else 42.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = seat.name,
                            style = if (compact) {
                                MaterialTheme.typography.titleLargeEmphasized
                            } else {
                                MaterialTheme.typography.headlineSmallEmphasized
                            },
                            color = if (isLeader) TvGold else TvText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (match.monarchPlayerId == seat.id) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = stringResource(R.string.commander_monarch),
                                tint = TvGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (match.initiativePlayerId == seat.id) {
                            Icon(
                                imageVector = Icons.Rounded.Explore,
                                contentDescription = stringResource(R.string.commander_initiative),
                                tint = TvPositive,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Secondary status chips (KO, Poison, Tax)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        seat.eliminationReason?.let { reason ->
                            val reasonText = when (reason) {
                                CommanderEliminationReason.LIFE -> stringResource(R.string.commander_ko_life)
                                CommanderEliminationReason.POISON -> stringResource(R.string.commander_ko_poison)
                                CommanderEliminationReason.COMMANDER_DAMAGE -> stringResource(R.string.commander_ko_cmdr)
                                CommanderEliminationReason.CONCEDED -> stringResource(R.string.commander_ko_conceded)
                            }
                            TvMiniPill(
                                text = "${stringResource(R.string.commander_ko)} · $reasonText",
                                accent = TvNegative
                            )
                        }
                        if (seat.poison > 0) {
                            TvMiniPill(
                                text = "☠ ${seat.poison}/${CommanderRules.LETHAL_POISON_COUNTERS}",
                                accent = if (seat.poison >= CommanderRules.LETHAL_POISON_COUNTERS) TvNegative else Color(0xFFC084FC)
                            )
                        }
                        if (seat.commanderCasts > 0) {
                            TvMiniPill(
                                text = stringResource(R.string.commander_tax_short, seat.commanderTaxMana),
                                accent = TvAccent
                            )
                        }
                    }
                }

                // Giant life total
                Text(
                    text = seat.life.toString(),
                    style = (if (compact) {
                        MaterialTheme.typography.headlineLargeEmphasized
                    } else {
                        MaterialTheme.typography.displayMediumEmphasized
                    }).copy(fontFeatureSettings = "tnum"),
                    color = when {
                        seat.life <= 0 -> TvNegative
                        isLeader -> TvPositive
                        else -> TvText
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Per-opponent Commander Damage strip
            val damageEntries = match.players
                .filter { it.id != seat.id }
                .mapNotNull { attacker ->
                    val dmg = seat.commanderDamageFrom(attacker.id)
                    if (dmg > 0) attacker to dmg else null
                }

            if (damageEntries.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${stringResource(R.string.commander_tv_cmdr_damage)}:",
                        style = MaterialTheme.typography.labelMedium,
                        color = TvMuted,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    damageEntries.forEach { (attacker, dmg) ->
                        val lethal = dmg >= CommanderRules.LETHAL_COMMANDER_DAMAGE
                        TvMiniPill(
                            text = "${attacker.name} $dmg/${CommanderRules.LETHAL_COMMANDER_DAMAGE}",
                            accent = if (lethal) TvNegative else Color(attacker.colorHex)
                        )
                    }
                }
            } else {
                // Subtle player accent bar when no commander damage yet
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    color = playerAccent.copy(alpha = 0.25f)
                ) {
                    Spacer(modifier = Modifier.size(width = 1.dp, height = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun TvMiniPill(
    text: String,
    accent: Color
) {
    Surface(
        shape = CircleShape,
        color = TvSurfaceMuted,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
