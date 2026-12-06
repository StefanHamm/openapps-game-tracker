package com.scoredeck.games.poker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton

/**
 * Cash-Out & Settlement sheet: lets players enter final counted stacks (even if they didn't track
 * every hand) and computes the minimum number of transfers to settle all net balances.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PokerSettlementSheet(
    match: PokerMatch,
    canEdit: Boolean,
    onSetExactChips: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val summary = remember(match.players) { PokerSettlementEngine.calculate(match.players) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.poker_settlement_title),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(CoreR.string.action_close)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Balance status banner
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (summary.isBalanced) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (summary.isBalanced) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (summary.isBalanced) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (summary.isBalanced) {
                                    stringResource(R.string.poker_chips_balanced, summary.totalChips)
                                } else {
                                    stringResource(
                                        R.string.poker_chips_mismatch,
                                        summary.totalChips,
                                        summary.totalBuyIn,
                                        formatSignedChips(summary.discrepancy)
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.poker_settlement_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Editable final stacks
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.poker_final_stacks_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        match.players.forEach { seat ->
                            var draft by remember(seat.id, seat.chips) { mutableStateOf(seat.chips.toString()) }
                            val netColor = when {
                                seat.netProfit > 0 -> MaterialTheme.colorScheme.primary
                                seat.netProfit < 0 -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PlayerAvatarBadge(
                                    name = seat.name,
                                    colorHex = seat.colorHex,
                                    size = 30.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = seat.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.poker_buyin_and_net_inline,
                                            seat.totalBuyIn,
                                            formatSignedChips(seat.netProfit)
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = netColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (canEdit) {
                                    OutlinedTextField(
                                        value = draft,
                                        onValueChange = { raw ->
                                            val cleaned = raw.filter(Char::isDigit).take(7)
                                            draft = cleaned
                                            cleaned.toIntOrNull()?.let { parsed ->
                                                if (parsed != seat.chips) {
                                                    onSetExactChips(seat.id, parsed)
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.width(98.dp),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                } else {
                                    Text(
                                        text = "${seat.chips}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Suggested transfers
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.poker_transfers_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        if (summary.transfers.isEmpty()) {
                            Text(
                                text = stringResource(R.string.poker_transfers_even),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            summary.transfers.forEach { transfer ->
                                val from = match.seat(transfer.fromPlayerId)
                                val to = match.seat(transfer.toPlayerId)
                                if (from != null && to != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = from.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = to.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "${transfer.amount}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
}

/**
 * Tools Sheet: Blinds & Ante editor, optional Blind Level Countdown Timer, and Poker Hand Rankings cheat sheet.
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
internal fun PokerToolsSheet(
    match: PokerMatch,
    canEdit: Boolean,
    timerRemainingSeconds: Int,
    timerDurationMinutes: Int,
    timerRunning: Boolean,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onSetTimerDurationMinutes: (Int) -> Unit,
    onSetBlinds: (Int, Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var sbText by remember(match.smallBlind) { mutableStateOf(match.smallBlind.toString()) }
    var bbText by remember(match.bigBlind) { mutableStateOf(match.bigBlind.toString()) }
    var anteText by remember(match.ante) { mutableStateOf(if (match.ante > 0) match.ante.toString() else "") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.poker_tools_title),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(CoreR.string.action_close)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Blind Level Timer Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.poker_blind_timer_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = formatTimerClock(timerRemainingSeconds),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (timerRemainingSeconds == 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(10, 15, 20, 30).forEach { mins ->
                                SelectablePillChip(
                                    label = stringResource(R.string.poker_timer_minutes_short, mins),
                                    selected = timerDurationMinutes == mins,
                                    onClick = { onSetTimerDurationMinutes(mins) }
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TonalPillButton(
                                text = stringResource(
                                    if (timerRunning) R.string.poker_timer_pause else R.string.poker_timer_start
                                ),
                                icon = if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                onClick = onToggleTimer
                            )
                            OutlinedPillButton(
                                text = stringResource(R.string.poker_timer_reset),
                                icon = Icons.Rounded.RestartAlt,
                                onClick = onResetTimer
                            )
                            if (canEdit) {
                                OutlinedPillButton(
                                    text = stringResource(R.string.poker_blinds_double),
                                    icon = Icons.Rounded.SkipNext,
                                    onClick = {
                                        onSetBlinds(match.smallBlind * 2, match.bigBlind * 2, match.ante)
                                        onResetTimer()
                                    }
                                )
                            }
                        }
                    }
                }

                // Blinds & Ante Editor
                if (canEdit) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.poker_blinds_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PokerRules.BLIND_LEVEL_PRESETS.forEach { (sb, bb) ->
                                    SelectablePillChip(
                                        label = "$sb / $bb",
                                        selected = match.smallBlind == sb && match.bigBlind == bb,
                                        onClick = {
                                            sbText = sb.toString()
                                            bbText = bb.toString()
                                            onSetBlinds(sb, bb, match.ante)
                                        }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = sbText,
                                    onValueChange = { sbText = it.filter(Char::isDigit).take(6) },
                                    label = { Text(stringResource(R.string.poker_sb_short)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = bbText,
                                    onValueChange = { bbText = it.filter(Char::isDigit).take(6) },
                                    label = { Text(stringResource(R.string.poker_bb_short)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = anteText,
                                    onValueChange = { anteText = it.filter(Char::isDigit).take(6) },
                                    label = { Text(stringResource(R.string.poker_ante_short)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }

                            TonalPillButton(
                                text = stringResource(R.string.poker_save_blinds),
                                onClick = {
                                    val sb = sbText.toIntOrNull() ?: match.smallBlind
                                    val bb = (bbText.toIntOrNull() ?: match.bigBlind).coerceAtLeast(1)
                                    val ante = anteText.toIntOrNull() ?: 0
                                    onSetBlinds(sb, bb, ante)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Hand Rankings Reference Card
                PokerHandRankingsCard()
            }
        }
    }
}

@Composable
private fun PokerHandRankingsCard() {
    val rankings = listOf(
        Triple(1, R.string.poker_hand_royal_flush, "A♠ K♠ Q♠ J♠ 10♠"),
        Triple(2, R.string.poker_hand_straight_flush, "9♥ 8♥ 7♥ 6♥ 5♥"),
        Triple(3, R.string.poker_hand_four_kind, "K♠ K♥ K♦ K♣ 2♠"),
        Triple(4, R.string.poker_hand_full_house, "Q♠ Q♥ Q♦ 8♣ 8♠"),
        Triple(5, R.string.poker_hand_flush, "A♦ J♦ 8♦ 5♦ 2♦"),
        Triple(6, R.string.poker_hand_straight, "10♣ 9♦ 8♥ 7♠ 6♣"),
        Triple(7, R.string.poker_hand_three_kind, "7♠ 7♥ 7♦ K♣ 4♠"),
        Triple(8, R.string.poker_hand_two_pair, "J♠ J♦ 4♣ 4♥ A♠"),
        Triple(9, R.string.poker_hand_one_pair, "A♣ A♦ 9♠ 6♥ 3♣"),
        Triple(10, R.string.poker_hand_high_card, "A♠ K♦ 9♣ 6♥ 2♠")
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.poker_hand_rankings_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            rankings.forEachIndexed { idx, (rank, nameRes, example) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$rank.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(22.dp)
                    )
                    Text(
                        text = stringResource(nameRes),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = example,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
                if (idx < rankings.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }
}

/**
 * Dialog for editing a specific player's exact chips, custom rebuy/add-on, wins, dealer button, or sitting out.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PokerPlayerEditDialog(
    seat: PokerSeat,
    defaultRebuyAmount: Int,
    isDealer: Boolean,
    onSetExactChips: (Int) -> Unit,
    onRebuy: (Int) -> Unit,
    onAdjustHandsWon: (Int) -> Unit,
    onSetDealer: () -> Unit,
    onToggleSittingOut: () -> Unit,
    onDismiss: () -> Unit
) {
    var chipsText by remember(seat.id, seat.chips) { mutableStateOf(seat.chips.toString()) }
    var rebuyText by remember(defaultRebuyAmount) { mutableStateOf(defaultRebuyAmount.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlayerAvatarBadge(
                    name = seat.name,
                    colorHex = seat.colorHex,
                    size = 32.dp
                )
                Column {
                    Text(
                        text = seat.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            R.string.poker_buyin_and_net_inline,
                            seat.totalBuyIn,
                            formatSignedChips(seat.netProfit)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Exact stack editor
                OutlinedTextField(
                    value = chipsText,
                    onValueChange = { chipsText = it.filter(Char::isDigit).take(7) },
                    label = { Text(stringResource(R.string.poker_exact_chips_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                // Hands won stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.poker_wins_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = { onAdjustHandsWon(-1) },
                            enabled = seat.handsWon > 0,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = "${seat.handsWon}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FilledTonalIconButton(
                            onClick = { onAdjustHandsWon(1) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Custom Rebuy / Add-On
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = rebuyText,
                        onValueChange = { rebuyText = it.filter(Char::isDigit).take(7) },
                        label = { Text(stringResource(R.string.poker_rebuy_amount_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    TonalPillButton(
                        text = stringResource(R.string.poker_rebuy_button),
                        icon = Icons.Rounded.Add,
                        onClick = {
                            val amt = rebuyText.toIntOrNull()?.coerceAtLeast(1) ?: defaultRebuyAmount
                            onRebuy(amt)
                            onDismiss()
                        }
                    )
                }

                // Quick seat actions
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isDealer) {
                        OutlinedPillButton(
                            text = stringResource(R.string.poker_make_dealer),
                            onClick = {
                                onSetDealer()
                                onDismiss()
                            },
                            height = 36.dp
                        )
                    }
                    OutlinedPillButton(
                        text = stringResource(
                            if (seat.sittingOut) R.string.poker_rejoin_table else R.string.poker_sit_out
                        ),
                        onClick = {
                            onToggleSittingOut()
                            onDismiss()
                        },
                        height = 36.dp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    chipsText.toIntOrNull()?.let(onSetExactChips)
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.poker_save_chips))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(CoreR.string.action_cancel))
            }
        }
    )
}

internal fun formatTimerClock(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}
