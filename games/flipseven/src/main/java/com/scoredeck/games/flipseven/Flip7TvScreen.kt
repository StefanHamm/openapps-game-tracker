package com.scoredeck.games.flipseven

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Flip7TvScreen(match: Flip7Match?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.flip7_game_title))
        return
    }

    val shown = match.tvRound()
    val leaderId = match.leaderId()
    val subtitle = buildString {
        append(stringResource(CoreR.string.game_round_label, shown.roundNumber))
        match.targetScore?.let {
            append("  ·  ")
            append(stringResource(CoreR.string.game_target_badge, it))
        }
    }

    TvScaffold(
        title = "${stringResource(R.string.flip7_game_title)}  ·  ${match.groupName}",
        subtitle = subtitle
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(match.players, key = { it.id }) { player ->
                val hand = shown.hands[player.id] ?: Flip7PlayerHand()
                val roundPoints = shown.roundPoints[player.id] ?: 0
                val total = shown.totals[player.id] ?: 0
                val isLeader = player.id == leaderId
                Flip7TvPlayerRow(
                    match = match,
                    player = player,
                    hand = hand,
                    roundPoints = roundPoints,
                    total = total,
                    isLeader = isLeader
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Flip7TvPlayerRow(
    match: Flip7Match,
    player: Flip7Player,
    hand: Flip7PlayerHand,
    roundPoints: Int,
    total: Int,
    isLeader: Boolean
) {
    val deckMode = match.deckMode
    val brutal = match.isBrutalActive
    val hasFlip7 = hand.hasFlip7Bonus(deckMode)
    val hasZeroPenalty = hand.hasZeroPenalty(deckMode)
    val attackName = hand.flip7AttackTargetId?.let { targetId ->
        match.players.firstOrNull { it.id == targetId }?.name
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = if (isLeader) TvSurfaceLeader else TvSurface,
        border = BorderStroke(
            width = if (isLeader) 2.dp else 1.dp,
            color = if (isLeader) TvGold else TvBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerAvatarBadge(
                name = player.name,
                colorHex = player.colorHex,
                size = 48.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = player.name,
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = TvText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLeader) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = TvGold
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Flip7TvChips(
                        match = match,
                        player = player,
                        hand = hand,
                        deckMode = deckMode,
                        brutal = brutal,
                        hasFlip7 = hasFlip7,
                        hasZeroPenalty = hasZeroPenalty,
                        attackName = attackName
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatSignedScore(roundPoints),
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = when {
                        roundPoints > 0 -> TvPositive
                        roundPoints < 0 -> TvNegative
                        else -> TvMuted
                    }
                )
                Text(
                    text = total.toString(),
                    style = MaterialTheme.typography.displaySmallEmphasized,
                    color = if (isLeader) TvPositive else TvText
                )
            }
        }
    }
}

@Composable
private fun Flip7TvChips(
    match: Flip7Match,
    player: Flip7Player,
    hand: Flip7PlayerHand,
    deckMode: Flip7DeckMode,
    brutal: Boolean,
    hasFlip7: Boolean,
    hasZeroPenalty: Boolean,
    attackName: String?
) {
    val incoming = incomingFromHands(match, player.id)
    if (hand.isEmpty && incoming == 0) {
        Text(
            text = "—",
            style = MaterialTheme.typography.titleMedium,
            color = TvMuted
        )
        return
    }

    if (hand.busted) {
        TvChip(
            label = stringResource(R.string.flip7_bust_button),
            container = Color(0xFF7F1D1D),
            content = Color(0xFFFECACA)
        )
        if (brutal) {
            hand.modifiers.filter { it.flatPoints < 0 }.forEach { mod ->
                TvChip(label = mod.label, container = Color(0xFF4C0519), content = Color(0xFFFDA4AF))
            }
        }
    } else {
        hand.numberCards.forEach { num ->
            val zeroDanger = num == 0 && hasZeroPenalty
            TvChip(
                label = num.toString(),
                container = if (zeroDanger) Color(0xFF7F1D1D) else Color(0xFFF8FAFC),
                content = if (zeroDanger) Color(0xFFFECACA) else Color(0xFF0F172A)
            )
        }
        if (deckMode.hasVengeanceRules && hand.hasLucky13) {
            TvChip(label = "13★", container = Color(0xFF78350F), content = Color(0xFFFDE68A))
        }
        hand.modifiers.forEach { mod ->
            val (bg, fg) = when {
                mod.isVengeance -> Color(0xFF4C0519) to Color(0xFFFDA4AF)
                mod.isMultiplier -> Color(0xFF78350F) to Color(0xFFFDE68A)
                else -> Color(0xFF064E3B) to Color(0xFF6EE7B7)
            }
            TvChip(label = mod.label, container = bg, content = fg)
        }
        if (hasFlip7) {
            if (brutal && attackName != null) {
                TvChip(
                    label = stringResource(R.string.flip7_brutal_attack_chip, attackName),
                    container = Color(0xFF7F1D1D),
                    content = Color(0xFFFECACA)
                )
            } else {
                TvChip(label = "+15", container = Color(0xFF065F46), content = Color(0xFFD1FAE5))
            }
        }
    }

    if (incoming > 0) {
        TvChip(
            label = stringResource(R.string.flip7_incoming_penalty_chip, incoming),
            container = Color(0xFF7F1D1D),
            content = Color(0xFFFECACA)
        )
    }
}

private fun incomingFromHands(match: Flip7Match, playerId: String): Int {
    if (!match.isBrutalActive) return 0
    val shown = match.tvRound()
    val count = match.players.count { attacker ->
        attacker.id != playerId &&
            shown.hands[attacker.id]?.let { attackHand ->
                attackHand.hasFlip7Bonus(match.deckMode) && attackHand.flip7AttackTargetId == playerId
            } == true
    }
    return count * Flip7Controller.FLIP_SEVEN_BONUS
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TvChip(
    label: String,
    container: Color,
    content: Color
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = container,
        contentColor = content
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
            softWrap = false
        )
    }
}
