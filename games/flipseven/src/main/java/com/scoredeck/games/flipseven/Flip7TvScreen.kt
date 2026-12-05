package com.scoredeck.games.flipseven

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.scoredeck.core.ui.components.TvDensity
import com.scoredeck.core.ui.components.TvGold
import com.scoredeck.core.ui.components.TvMuted
import com.scoredeck.core.ui.components.TvNegative
import com.scoredeck.core.ui.components.TvPositive
import com.scoredeck.core.ui.components.TvProgressBar
import com.scoredeck.core.ui.components.TvScaffold
import com.scoredeck.core.ui.components.TvSurface
import com.scoredeck.core.ui.components.TvSurfaceLeader
import com.scoredeck.core.ui.components.TvText
import com.scoredeck.core.ui.components.formatSignedScore
import com.scoredeck.core.ui.components.planTvCardGrid

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Flip7TvScreen(match: Flip7Match?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.flip7_game_title))
        return
    }

    val shown = match.tvRound()
    val leaderId = match.leaderId()
    val orderedPlayers = match.rankedPlayers()
    val badges = buildList {
        add(stringResource(CoreR.string.game_round_label, shown.roundNumber))
        match.targetScore?.let {
            add(stringResource(CoreR.string.game_target_badge, it))
        }
        when (match.deckMode) {
            Flip7DeckMode.CLASSIC -> Unit
            Flip7DeckMode.VENGEANCE -> add(stringResource(R.string.flip7_mode_vengeance))
            Flip7DeckMode.COMBINED -> add(stringResource(R.string.flip7_mode_combined))
        }
        if (match.isBrutalActive) {
            add(stringResource(R.string.flip7_brutal_badge))
        }
    }

    TvScaffold(
        title = "${stringResource(R.string.flip7_game_title)}  ·  ${match.groupName}",
        subtitle = null,
        badges = badges
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            if (orderedPlayers.isEmpty()) {
                CastTvWaiting(title = "")
                return@BoxWithConstraints
            }
            val gap = if (orderedPlayers.size >= 9) 8.dp else 10.dp
            val plan = planTvCardGrid(
                itemCount = orderedPlayers.size,
                availableWidthDp = maxWidth.value,
                availableHeightDp = maxHeight.value,
                minCardWidthDp = if (maxWidth.value < 540f) 240f else 220f,
                preferredRowHeightDp = 114f,
                minRowHeightDp = 64f,
                gapDp = gap.value,
                maxColumns = 4
            )
            val rows = orderedPlayers.withIndex().chunked(plan.columns)

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                rows.forEach { rowPlayers ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        rowPlayers.forEach { (index, player) ->
                            val hand = shown.hands[player.id] ?: Flip7PlayerHand()
                            val roundPoints = shown.roundPoints[player.id] ?: 0
                            val total = shown.totals[player.id] ?: 0
                            val isLeader = player.id == leaderId
                            Flip7TvPlayerCard(
                                rank = index + 1,
                                match = match,
                                shown = shown,
                                player = player,
                                hand = hand,
                                roundPoints = roundPoints,
                                total = total,
                                isLeader = isLeader,
                                density = plan.density,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        repeat(plan.columns - rowPlayers.size) {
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
private fun Flip7TvPlayerCard(
    rank: Int,
    match: Flip7Match,
    shown: Flip7TvRound,
    player: Flip7Player,
    hand: Flip7PlayerHand,
    roundPoints: Int,
    total: Int,
    isLeader: Boolean,
    density: TvDensity,
    modifier: Modifier = Modifier
) {
    val deckMode = match.deckMode
    val brutal = match.isBrutalActive
    val hasFlip7 = hand.hasFlip7Bonus(deckMode)
    val hasZeroPenalty = hand.hasZeroPenalty(deckMode)
    val attackName = hand.flip7AttackTargetId?.let { targetId ->
        match.players.firstOrNull { it.id == targetId }?.name
    }
    val incoming = incomingFromHands(match, shown, player.id)

    val horizontalPad = when (density) {
        TvDensity.COMFORTABLE -> 16.dp
        TvDensity.COMPACT -> 12.dp
        TvDensity.DENSE -> 10.dp
    }
    val verticalPad = when (density) {
        TvDensity.COMFORTABLE -> 12.dp
        TvDensity.COMPACT -> 8.dp
        TvDensity.DENSE -> 6.dp
    }
    val avatarSize = when (density) {
        TvDensity.COMFORTABLE -> 38.dp
        TvDensity.COMPACT -> 30.dp
        TvDensity.DENSE -> 24.dp
    }
    val nameStyle = when (density) {
        TvDensity.COMFORTABLE -> MaterialTheme.typography.titleLargeEmphasized
        TvDensity.COMPACT -> MaterialTheme.typography.titleMediumEmphasized
        TvDensity.DENSE -> MaterialTheme.typography.labelLarge
    }
    val totalStyle = when (density) {
        TvDensity.COMFORTABLE -> MaterialTheme.typography.headlineMediumEmphasized
        TvDensity.COMPACT -> MaterialTheme.typography.headlineSmallEmphasized
        TvDensity.DENSE -> MaterialTheme.typography.titleLargeEmphasized
    }
    val deltaStyle = when (density) {
        TvDensity.COMFORTABLE -> MaterialTheme.typography.titleMediumEmphasized
        TvDensity.COMPACT -> MaterialTheme.typography.titleSmall
        TvDensity.DENSE -> MaterialTheme.typography.labelMedium
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (density == TvDensity.DENSE) 12.dp else 16.dp),
        color = if (isLeader) TvSurfaceLeader else TvSurface,
        border = BorderStroke(
            width = if (isLeader) 2.dp else 1.dp,
            color = if (isLeader) TvGold else TvBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPad, vertical = verticalPad),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (density == TvDensity.DENSE) 6.dp else 10.dp)
            ) {
                Text(
                    text = "#$rank",
                    style = if (density == TvDensity.DENSE) {
                        MaterialTheme.typography.labelMedium
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (isLeader) TvGold else TvMuted,
                    maxLines = 1,
                    softWrap = false
                )
                PlayerAvatarBadge(
                    name = player.name,
                    colorHex = player.colorHex,
                    size = avatarSize
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = player.name,
                        style = nameStyle,
                        color = TvText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLeader) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = TvGold,
                            modifier = Modifier.size(if (density == TvDensity.DENSE) 14.dp else 20.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatSignedScore(roundPoints),
                        style = deltaStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            roundPoints > 0 -> TvPositive
                            roundPoints < 0 -> TvNegative
                            else -> TvMuted
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = total.toString(),
                        style = totalStyle,
                        color = if (isLeader) TvPositive else TvText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            val target = match.targetScore
            if (target != null && target > 0 && density != TvDensity.DENSE) {
                TvProgressBar(
                    fraction = total.toFloat() / target.toFloat(),
                    isLeader = isLeader
                )
            }

            if (density == TvDensity.DENSE) {
                val summary = buildDenseHandSummary(
                    hand = hand,
                    deckMode = deckMode,
                    brutal = brutal,
                    hasFlip7 = hasFlip7,
                    attackName = attackName,
                    incoming = incoming,
                    bustLabel = stringResource(R.string.flip7_bust_button)
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hand.busted) TvNegative else TvMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    maxLines = if (density == TvDensity.COMFORTABLE) 2 else 1
                ) {
                    Flip7TvChips(
                        hand = hand,
                        deckMode = deckMode,
                        brutal = brutal,
                        hasFlip7 = hasFlip7,
                        hasZeroPenalty = hasZeroPenalty,
                        attackName = attackName,
                        incoming = incoming,
                        compact = density != TvDensity.COMFORTABLE
                    )
                }
            }
        }
    }
}

private fun buildDenseHandSummary(
    hand: Flip7PlayerHand,
    deckMode: Flip7DeckMode,
    brutal: Boolean,
    hasFlip7: Boolean,
    attackName: String?,
    incoming: Int,
    bustLabel: String
): String {
    if (hand.isEmpty && incoming == 0) return "—"
    val parts = mutableListOf<String>()
    if (hand.busted) {
        parts += bustLabel
        if (brutal) {
            hand.modifiers.filter { it.flatPoints < 0 }.forEach { parts += it.label }
        }
    } else {
        hand.numberCards.forEach { parts += it.toString() }
        if (deckMode.hasVengeanceRules && hand.hasLucky13) parts += "13★"
        hand.modifiers.forEach { parts += it.label }
        if (hasFlip7) {
            parts += if (brutal && attackName != null) "-15 $attackName" else "+15"
        }
    }
    if (incoming > 0) parts += "-$incoming"
    return parts.joinToString(" · ")
}

@Composable
private fun Flip7TvChips(
    hand: Flip7PlayerHand,
    deckMode: Flip7DeckMode,
    brutal: Boolean,
    hasFlip7: Boolean,
    hasZeroPenalty: Boolean,
    attackName: String?,
    incoming: Int,
    compact: Boolean
) {
    if (hand.isEmpty && incoming == 0) {
        Text(
            text = "—",
            style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
            color = TvMuted
        )
        return
    }

    if (hand.busted) {
        TvChip(
            label = stringResource(R.string.flip7_bust_button),
            container = Color(0xFF7F1D1D),
            content = Color(0xFFFECACA),
            compact = compact
        )
        if (brutal) {
            hand.modifiers.filter { it.flatPoints < 0 }.forEach { mod ->
                TvChip(
                    label = mod.label,
                    container = Color(0xFF4C0519),
                    content = Color(0xFFFDA4AF),
                    compact = compact
                )
            }
        }
    } else {
        hand.numberCards.forEach { num ->
            val zeroDanger = num == 0 && hasZeroPenalty
            TvChip(
                label = num.toString(),
                container = if (zeroDanger) Color(0xFF7F1D1D) else Color(0xFFF8FAFC),
                content = if (zeroDanger) Color(0xFFFECACA) else Color(0xFF0F172A),
                compact = compact
            )
        }
        if (deckMode.hasVengeanceRules && hand.hasLucky13) {
            TvChip(
                label = "13★",
                container = Color(0xFF78350F),
                content = Color(0xFFFDE68A),
                compact = compact
            )
        }
        hand.modifiers.forEach { mod ->
            val (bg, fg) = when {
                mod.isVengeance -> Color(0xFF4C0519) to Color(0xFFFDA4AF)
                mod.isMultiplier -> Color(0xFF78350F) to Color(0xFFFDE68A)
                else -> Color(0xFF064E3B) to Color(0xFF6EE7B7)
            }
            TvChip(label = mod.label, container = bg, content = fg, compact = compact)
        }
        if (hasFlip7) {
            if (brutal && attackName != null) {
                TvChip(
                    label = stringResource(R.string.flip7_brutal_attack_chip, attackName),
                    container = Color(0xFF7F1D1D),
                    content = Color(0xFFFECACA),
                    compact = compact
                )
            } else {
                TvChip(
                    label = "+15",
                    container = Color(0xFF065F46),
                    content = Color(0xFFD1FAE5),
                    compact = compact
                )
            }
        }
    }

    if (incoming > 0) {
        TvChip(
            label = stringResource(R.string.flip7_incoming_penalty_chip, incoming),
            container = Color(0xFF7F1D1D),
            content = Color(0xFFFECACA),
            compact = compact
        )
    }
}

private fun incomingFromHands(
    match: Flip7Match,
    shown: Flip7TvRound,
    playerId: String
): Int {
    if (!match.isBrutalActive) return 0
    val count = match.players.count { attacker ->
        attacker.id != playerId &&
            shown.hands[attacker.id]?.let { attackHand ->
                attackHand.hasFlip7Bonus(match.deckMode) && attackHand.flip7AttackTargetId == playerId
            } == true
    }
    return count * Flip7Controller.FLIP_SEVEN_BONUS
}

@Composable
private fun TvChip(
    label: String,
    container: Color,
    content: Color,
    compact: Boolean
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = container,
        contentColor = content
    ) {
        Text(
            text = label,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 2.dp else 3.dp
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}
