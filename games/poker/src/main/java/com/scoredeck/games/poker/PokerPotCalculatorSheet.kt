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
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
internal fun PokerPotCalculatorSheet(
    match: PokerMatch,
    canEdit: Boolean,
    onSetChipUnit: (Int) -> Unit,
    onApplySidePot: (
        contributions: List<PotContributionInput>,
        winnersByPot: Map<Int, List<String>>,
        deadChips: Int,
        rotateDealer: Boolean
    ) -> Unit,
    onApplyQuickSplit: (totalPot: Int, winnerIds: List<String>, rotateDealer: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember { mutableStateOf(PokerPotMode.SIDE_POT) }
    var chipUnit by remember(match.chipUnit) { mutableStateOf(match.chipUnit) }
    var rotateDealer by remember { mutableStateOf(true) }

    // Side & Split Pot state
    val contributionsText = remember(match.players.map { it.id }) {
        mutableStateMapOf<String, String>().apply {
            match.players.forEach { put(it.id, "") }
        }
    }
    val foldedFlags = remember(match.players.map { it.id }) {
        mutableStateMapOf<String, Boolean>().apply {
            match.players.forEach { put(it.id, it.sittingOut) }
        }
    }
    var deadChipsText by remember { mutableStateOf("") }
    val winnersByPot = remember { mutableStateMapOf<Int, List<String>>() }

    // Quick Split state
    var quickPotText by remember { mutableStateOf("") }
    var quickWinnerIds by remember { mutableStateOf<List<String>>(emptyList()) }

    val clockwiseOrder = remember(match.players, match.dealerIndex) {
        match.clockwiseFromLeftOfDealerIds()
    }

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
            // Header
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
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.poker_pot_calc_title),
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

            // Mode switcher
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectablePillChip(
                    label = stringResource(R.string.poker_calc_mode_side_pots),
                    selected = mode == PokerPotMode.SIDE_POT,
                    onClick = { mode = PokerPotMode.SIDE_POT }
                )
                SelectablePillChip(
                    label = stringResource(R.string.poker_calc_mode_quick_split),
                    selected = mode == PokerPotMode.QUICK_SPLIT,
                    onClick = { mode = PokerPotMode.QUICK_SPLIT }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Chip denomination selector (controls odd-chip rounding)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.poker_chip_unit_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PokerRules.CHIP_UNIT_PRESETS.forEach { unit ->
                            SelectablePillChip(
                                label = unit.toString(),
                                selected = chipUnit == unit,
                                onClick = {
                                    chipUnit = unit
                                    if (canEdit) onSetChipUnit(unit)
                                }
                            )
                        }
                    }
                }

                if (mode == PokerPotMode.SIDE_POT) {
                    val inputs = match.players.map { seat ->
                        PotContributionInput(
                            playerId = seat.id,
                            contribution = contributionsText[seat.id]?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                            folded = foldedFlags[seat.id] == true
                        )
                    }
                    val deadChips = deadChipsText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val breakdown = PokerPotCalculator.calculateBreakdown(
                        inputs = inputs,
                        winnersByPot = winnersByPot.toMap(),
                        clockwiseFromDealerOrder = clockwiseOrder,
                        chipUnit = chipUnit,
                        deadChips = deadChips
                    )

                    SidePotInputsSection(
                        match = match,
                        contributionsText = contributionsText,
                        foldedFlags = foldedFlags,
                        deadChipsText = deadChipsText,
                        onDeadChipsChange = { deadChipsText = it.filter(Char::isDigit).take(7) },
                        onResetInputs = {
                            match.players.forEach { seat ->
                                contributionsText[seat.id] = ""
                                foldedFlags[seat.id] = seat.sittingOut
                            }
                            deadChipsText = ""
                            winnersByPot.clear()
                        }
                    )

                    if (breakdown.slices.isNotEmpty()) {
                        PotSlicesSection(
                            match = match,
                            breakdown = breakdown,
                            winnersByPot = winnersByPot
                        )
                    }

                    if (breakdown.isComplete && breakdown.totalPot > 0) {
                        PayoutSummaryCard(
                            match = match,
                            breakdown = breakdown,
                            showNetColumn = true
                        )
                    }

                    if (canEdit) {
                        RotateDealerToggleRow(
                            checked = rotateDealer,
                            onCheckedChange = { rotateDealer = it }
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Footer actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedPillButton(
                            text = stringResource(CoreR.string.action_close),
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        if (canEdit) {
                            PrimaryPillButton(
                                text = stringResource(R.string.poker_apply_to_tracker),
                                icon = Icons.Rounded.Check,
                                enabled = breakdown.isComplete && breakdown.totalPot > 0,
                                onClick = {
                                    onApplySidePot(
                                        inputs,
                                        breakdown.winnersByPot,
                                        deadChips,
                                        rotateDealer
                                    )
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1.5f)
                            )
                        }
                    }
                } else {
                    val quickTotal = quickPotText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val breakdown = PokerPotCalculator.calculateQuickSplit(
                        totalPot = quickTotal,
                        winnerIds = quickWinnerIds,
                        clockwiseFromDealerOrder = clockwiseOrder,
                        chipUnit = chipUnit
                    )

                    QuickSplitSection(
                        match = match,
                        quickPotText = quickPotText,
                        onQuickPotChange = { quickPotText = it.filter(Char::isDigit).take(7) },
                        selectedWinnerIds = quickWinnerIds,
                        onToggleWinner = { playerId ->
                            quickWinnerIds = if (playerId in quickWinnerIds) {
                                quickWinnerIds - playerId
                            } else {
                                quickWinnerIds + playerId
                            }
                        }
                    )

                    if (breakdown.isComplete && breakdown.totalPot > 0) {
                        PayoutSummaryCard(
                            match = match,
                            breakdown = breakdown,
                            showNetColumn = false
                        )
                    }

                    if (canEdit) {
                        RotateDealerToggleRow(
                            checked = rotateDealer,
                            onCheckedChange = { rotateDealer = it }
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedPillButton(
                            text = stringResource(CoreR.string.action_close),
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        if (canEdit) {
                            PrimaryPillButton(
                                text = stringResource(R.string.poker_award_pot_button),
                                icon = Icons.Rounded.EmojiEvents,
                                enabled = breakdown.isComplete && breakdown.totalPot > 0,
                                onClick = {
                                    onApplyQuickSplit(quickTotal, quickWinnerIds, rotateDealer)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SidePotInputsSection(
    match: PokerMatch,
    contributionsText: MutableMap<String, String>,
    foldedFlags: MutableMap<String, Boolean>,
    deadChipsText: String,
    onDeadChipsChange: (String) -> Unit,
    onResetInputs: () -> Unit
) {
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
                    text = stringResource(R.string.poker_contributions_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                OutlinedPillButton(
                    text = stringResource(R.string.poker_clear_inputs),
                    icon = Icons.Rounded.RestartAlt,
                    onClick = onResetInputs,
                    height = 32.dp,
                    horizontalPadding = 10.dp
                )
            }

            Text(
                text = stringResource(R.string.poker_contributions_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            match.players.forEach { seat ->
                val isFolded = foldedFlags[seat.id] == true
                val valueText = contributionsText[seat.id].orEmpty()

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
                            text = stringResource(R.string.poker_stack_inline, seat.chips),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { raw ->
                            contributionsText[seat.id] = raw.filter(Char::isDigit).take(7)
                        },
                        singleLine = true,
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(88.dp),
                        shape = RoundedCornerShape(14.dp)
                    )

                    if (seat.chips > 0) {
                        SelectablePillChip(
                            label = stringResource(R.string.poker_all_in_short),
                            selected = valueText.toIntOrNull() == seat.chips,
                            onClick = {
                                contributionsText[seat.id] = seat.chips.toString()
                                foldedFlags[seat.id] = false
                            }
                        )
                    }

                    SelectablePillChip(
                        label = stringResource(R.string.poker_fold_short),
                        selected = isFolded,
                        onClick = { foldedFlags[seat.id] = !isFolded }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.poker_dead_chips_label),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.poker_dead_chips_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedTextField(
                    value = deadChipsText,
                    onValueChange = onDeadChipsChange,
                    singleLine = true,
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(96.dp),
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PotSlicesSection(
    match: PokerMatch,
    breakdown: PotPayoutBreakdown,
    winnersByPot: MutableMap<Int, List<String>>
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.poker_pot_breakdown_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            MetaPillBadge(
                text = stringResource(R.string.poker_total_pot_badge, breakdown.totalPot)
            )
        }

        breakdown.slices.forEach { slice ->
            val potTitle = when {
                slice.isUncalledReturn -> stringResource(R.string.poker_uncalled_bet_title)
                slice.index == 0 -> stringResource(R.string.poker_main_pot_title)
                else -> stringResource(R.string.poker_side_pot_title, slice.index)
            }
            val selectedWinners = when {
                slice.autoWinnerId != null -> listOf(slice.autoWinnerId)
                else -> (winnersByPot[slice.index] ?: emptyList())
                    .filter { it in slice.eligiblePlayerIds }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (slice.isUncalledReturn) {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selectedWinners.isNotEmpty()) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = potTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedWinners.size > 1) {
                                MetaPillBadge(
                                    text = stringResource(R.string.poker_split_ways_badge, selectedWinners.size)
                                )
                            }
                            Text(
                                text = "${slice.amount}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    when {
                        slice.eligiblePlayerIds.isEmpty() -> {
                            Text(
                                text = stringResource(R.string.poker_no_eligible_players),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        slice.isUncalledReturn -> {
                            val name = match.seat(slice.autoWinnerId.orEmpty())?.name.orEmpty()
                            Text(
                                text = stringResource(R.string.poker_uncalled_return_desc, name),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        slice.autoWinnerId != null -> {
                            val name = match.seat(slice.autoWinnerId)?.name.orEmpty()
                            Text(
                                text = stringResource(R.string.poker_auto_winner_desc, name),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        else -> {
                            Text(
                                text = stringResource(R.string.poker_select_winners_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                slice.eligiblePlayerIds.forEach { playerId ->
                                    val seat = match.seat(playerId) ?: return@forEach
                                    val isSelected = playerId in selectedWinners
                                    SelectablePillChip(
                                        label = seat.name,
                                        selected = isSelected,
                                        leadingDotColor = Color(seat.colorHex),
                                        onClick = {
                                            val current = (winnersByPot[slice.index] ?: emptyList())
                                                .filter { it in slice.eligiblePlayerIds }
                                            winnersByPot[slice.index] = if (isSelected) {
                                                current - playerId
                                            } else {
                                                current + playerId
                                            }
                                        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickSplitSection(
    match: PokerMatch,
    quickPotText: String,
    onQuickPotChange: (String) -> Unit,
    selectedWinnerIds: List<String>,
    onToggleWinner: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.poker_quick_split_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = quickPotText,
                onValueChange = onQuickPotChange,
                label = { Text(stringResource(R.string.poker_total_pot_input_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            )

            // Quick add buttons
            val quickSteps = listOf(match.bigBlind, match.bigBlind * 5, 100, 500)
                .filter { it > 0 }
                .distinct()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickSteps.forEach { step ->
                    OutlinedPillButton(
                        text = "+$step",
                        onClick = {
                            val current = quickPotText.toIntOrNull() ?: 0
                            onQuickPotChange((current + step).toString())
                        },
                        height = 34.dp,
                        horizontalPadding = 12.dp
                    )
                }
                if (quickPotText.isNotEmpty()) {
                    OutlinedPillButton(
                        text = stringResource(R.string.poker_clear_inputs),
                        onClick = { onQuickPotChange("") },
                        height = 34.dp,
                        horizontalPadding = 12.dp
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Text(
                text = stringResource(R.string.poker_select_winners_hint),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                match.players.forEach { seat ->
                    SelectablePillChip(
                        label = seat.name,
                        selected = seat.id in selectedWinnerIds,
                        leadingDotColor = Color(seat.colorHex),
                        onClick = { onToggleWinner(seat.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PayoutSummaryCard(
    match: PokerMatch,
    breakdown: PotPayoutBreakdown,
    showNetColumn: Boolean
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.poker_payout_summary_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.poker_total_pot_badge, breakdown.totalPot),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            val relevantSeats = match.players.filter { seat ->
                (breakdown.payoutsByPlayer[seat.id] ?: 0) > 0 ||
                    (breakdown.contributionsByPlayer[seat.id] ?: 0) > 0
            }

            relevantSeats.forEach { seat ->
                val payout = breakdown.payoutsByPlayer[seat.id] ?: 0
                val net = breakdown.netByPlayer[seat.id] ?: 0
                val odd = breakdown.oddChipsByPlayer[seat.id] ?: 0

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayerAvatarBadge(
                        name = seat.name,
                        colorHex = seat.colorHex,
                        size = 26.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = seat.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (odd > 0) {
                            Text(
                                text = stringResource(R.string.poker_odd_chip_note, odd),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    if (payout > 0) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "+$payout",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (showNetColumn) {
                        val netText = formatSignedChips(net)
                        val netColor = when {
                            net > 0 -> MaterialTheme.colorScheme.primary
                            net < 0 -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = stringResource(R.string.poker_net_short, netText),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = netColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RotateDealerToggleRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.poker_rotate_dealer_after_apply),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

internal fun formatSignedChips(value: Int): String = when {
    value > 0 -> "+$value"
    value < 0 -> "−${-value}"
    else -> "0"
}
