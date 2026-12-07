package com.scoredeck.games.skullking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PillSegmentedControl
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton

/**
 * Itemized official Skull King bonus points & Rascal of Roatan wager picker sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SkullKingBonusSheet(
    player: SkullKingPlayer,
    entry: SkullKingPlayerEntry,
    scoringMode: SkullKingScoringMode,
    onApply: (
        colorFourteens: Int,
        blackFourteens: Int,
        mermaidCaptures: Int,
        pirateCaptures: Int,
        skullKingCaptures: Int,
        lootAlliances: Int,
        customBonus: Int,
        wager: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var color14 by remember(player.id, entry) { mutableIntStateOf(entry.colorFourteens) }
    var black14 by remember(player.id, entry) { mutableIntStateOf(entry.blackFourteens) }
    var mermaids by remember(player.id, entry) { mutableIntStateOf(entry.mermaidCaptures) }
    var pirates by remember(player.id, entry) { mutableIntStateOf(entry.pirateCaptures) }
    var skullKing by remember(player.id, entry) { mutableIntStateOf(entry.skullKingCaptures) }
    var loot by remember(player.id, entry) { mutableIntStateOf(entry.lootAlliances) }
    var custom by remember(player.id, entry) { mutableIntStateOf(entry.customBonus) }
    var wager by remember(player.id, entry) { mutableIntStateOf(entry.wager) }

    val previewEntry = entry.copy(
        colorFourteens = color14,
        blackFourteens = black14,
        mermaidCaptures = mermaids,
        pirateCaptures = pirates,
        skullKingCaptures = skullKing,
        lootAlliances = loot,
        customBonus = custom,
        wager = wager
    )
    val totalBonus = previewEntry.totalBonus
    val isGlancing = previewEntry.isGlancingBlow(scoringMode)
    val isMissed = previewEntry.isScored && !previewEntry.isExactHit && !isGlancing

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
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PlayerAvatarBadge(name = player.name, colorHex = player.colorHex, size = 34.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.skullking_bonus_sheet_title),
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = player.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null
                    )
                }
            }

            // Live Total & Eligibility Hint
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = when {
                    isMissed && totalBonus > 0 -> MaterialTheme.colorScheme.errorContainer
                    totalBonus > 0 || wager > 0 -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                isMissed && totalBonus > 0 -> stringResource(R.string.skullking_bonus_missed_note)
                                isGlancing && totalBonus > 0 -> stringResource(
                                    R.string.skullking_bonus_glancing_note,
                                    totalBonus / 2
                                )

                                else -> stringResource(R.string.skullking_bonus_exact_note)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "+$totalBonus",
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Scrollable Itemized Bonus Rows + Wager
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BonusCounterRow(
                    title = stringResource(R.string.skullking_bonus_color_14),
                    pointsLabel = "+${SkullKingController.BONUS_COLOR_14}",
                    count = color14,
                    maxCount = SkullKingController.MAX_COLOR_14,
                    onDecrement = { color14 = (color14 - 1).coerceAtLeast(0) },
                    onIncrement = { color14 = (color14 + 1).coerceAtMost(SkullKingController.MAX_COLOR_14) }
                )
                BonusCounterRow(
                    title = stringResource(R.string.skullking_bonus_black_14),
                    pointsLabel = "+${SkullKingController.BONUS_BLACK_14}",
                    count = black14,
                    maxCount = SkullKingController.MAX_BLACK_14,
                    onDecrement = { black14 = (black14 - 1).coerceAtLeast(0) },
                    onIncrement = { black14 = (black14 + 1).coerceAtMost(SkullKingController.MAX_BLACK_14) }
                )
                BonusCounterRow(
                    title = stringResource(R.string.skullking_bonus_pirate_mermaid),
                    pointsLabel = "+${SkullKingController.BONUS_PIRATE_CAPTURES_MERMAID}",
                    count = mermaids,
                    maxCount = SkullKingController.MAX_MERMAID_CAPTURES,
                    onDecrement = { mermaids = (mermaids - 1).coerceAtLeast(0) },
                    onIncrement = { mermaids = (mermaids + 1).coerceAtMost(SkullKingController.MAX_MERMAID_CAPTURES) }
                )
                BonusCounterRow(
                    title = stringResource(R.string.skullking_bonus_sk_pirate),
                    pointsLabel = "+${SkullKingController.BONUS_SKULL_KING_CAPTURES_PIRATE}",
                    count = pirates,
                    maxCount = SkullKingController.MAX_PIRATE_CAPTURES,
                    onDecrement = { pirates = (pirates - 1).coerceAtLeast(0) },
                    onIncrement = { pirates = (pirates + 1).coerceAtMost(SkullKingController.MAX_PIRATE_CAPTURES) }
                )
                BonusCounterRow(
                    title = stringResource(R.string.skullking_bonus_mermaid_sk),
                    pointsLabel = "+${SkullKingController.BONUS_MERMAID_CAPTURES_SKULL_KING}",
                    count = skullKing,
                    maxCount = SkullKingController.MAX_SKULL_KING_CAPTURES,
                    onDecrement = { skullKing = (skullKing - 1).coerceAtLeast(0) },
                    onIncrement = {
                        skullKing = (skullKing + 1).coerceAtMost(SkullKingController.MAX_SKULL_KING_CAPTURES)
                    }
                )
                BonusCounterRow(
                    title = stringResource(R.string.skullking_bonus_loot),
                    pointsLabel = "+${SkullKingController.BONUS_LOOT_ALLIANCE}",
                    count = loot,
                    maxCount = SkullKingController.MAX_LOOT_ALLIANCES,
                    onDecrement = { loot = (loot - 1).coerceAtLeast(0) },
                    onIncrement = { loot = (loot + 1).coerceAtMost(SkullKingController.MAX_LOOT_ALLIANCES) }
                )

                // Custom Bonus Stepper (±10) for older editions (+50 Mermaid->SK) or house rules
                val minCustom = maxOf(SkullKingController.MIN_CUSTOM_BONUS, -previewEntry.itemizedBonus)
                val maxCustom = minOf(
                    SkullKingController.MAX_CUSTOM_BONUS,
                    SkullKingController.MAX_TOTAL_BONUS - previewEntry.itemizedBonus
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (custom != 0) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (custom != 0) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.skullking_bonus_custom),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.skullking_bonus_custom_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = { custom = (custom - 10).coerceAtLeast(minCustom) },
                                enabled = custom > minCustom,
                                modifier = Modifier.size(34.dp),
                                shapes = IconButtonDefaults.shapes()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = if (custom >= 0) "+$custom" else custom.toString(),
                                style = MaterialTheme.typography.titleSmallEmphasized,
                                maxLines = 1,
                                softWrap = false
                            )
                            FilledTonalIconButton(
                                onClick = { custom = (custom + 10).coerceAtMost(maxCustom) },
                                enabled = custom < maxCustom,
                                modifier = Modifier.size(34.dp),
                                shapes = IconButtonDefaults.shapes()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 2.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                // Rascal of Roatan Wager (0 / ±10 / ±20)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.skullking_wager_section),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.skullking_wager_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PillSegmentedControl(
                        options = listOf(
                            0 to stringResource(R.string.skullking_wager_none),
                            10 to "±10",
                            20 to "±20"
                        ),
                        selected = wager,
                        onSelect = { wager = it }
                    )
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedPillButton(
                    text = stringResource(R.string.skullking_bonus_clear),
                    icon = Icons.Rounded.RestartAlt,
                    enabled = totalBonus > 0 || wager > 0 || custom != 0,
                    onClick = {
                        color14 = 0
                        black14 = 0
                        mermaids = 0
                        pirates = 0
                        skullKing = 0
                        loot = 0
                        custom = 0
                        wager = 0
                    },
                    height = 46.dp,
                    modifier = Modifier.weight(0.85f)
                )
                PrimaryPillButton(
                    text = stringResource(R.string.skullking_bonus_apply),
                    onClick = {
                        onApply(color14, black14, mermaids, pirates, skullKing, loot, custom, wager)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.15f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BonusCounterRow(
    title: String,
    pointsLabel: String,
    count: Int,
    maxCount: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val active = count > 0
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (active) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = if (active) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (active) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Text(
                        text = pointsLabel,
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = if (active) {
                            MaterialTheme.colorScheme.onTertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalIconButton(
                    onClick = onDecrement,
                    enabled = count > 0,
                    modifier = Modifier.size(34.dp),
                    shapes = IconButtonDefaults.shapes()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    softWrap = false
                )
                FilledTonalIconButton(
                    onClick = onIncrement,
                    enabled = count < maxCount,
                    modifier = Modifier.size(34.dp),
                    shapes = IconButtonDefaults.shapes()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
