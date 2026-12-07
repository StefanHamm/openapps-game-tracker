package com.scoredeck.games.sushigo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.ui.components.LiveStatsChip
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PillSegmentedControl
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.ScoreGuardDialog
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton

@Composable
fun SushiGoScreen(
    match: SushiGoMatch?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup, SushiGoGameMode, SushiGoPartyMenu) -> Unit,
    onAdjustCard: (String, SushiGoCardType, Int) -> Unit,
    onSetCardCount: (String, SushiGoCardType, Int) -> Unit = { _, _, _ -> },
    onClearPlayerRound: (String) -> Unit,
    onPreviousRound: () -> Unit,
    onNextRound: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit = {},
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)? = null,
    onOpenLocalSync: () -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)? = null
) {
    if (match == null) {
        SushiGoLauncherView(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    } else {
        SushiGoLiveView(
            match = match,
            syncState = syncState,
            onAdjustCard = onAdjustCard,
            onSetCardCount = onSetCardCount,
            onClearPlayerRound = onClearPlayerRound,
            onPreviousRound = onPreviousRound,
            onNextRound = onNextRound,
            onRematch = onRematch,
            onSaveAndEndMatch = onSaveAndEndMatch,
            onEndMatch = onEndMatch,
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SushiGoLauncherView(
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup, SushiGoGameMode, SushiGoPartyMenu) -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
    var gameMode by remember { mutableStateOf(SushiGoGameMode.CLASSIC) }
    var partyMenu by remember { mutableStateOf(SushiGoPartyMenu.DEFAULT_PARTY) }
    var customizeMenuExpanded by remember { mutableStateOf(false) }
    var guideExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(groups) {
        if (groups.none { it.id == selectedGroupId }) {
            selectedGroupId = groups.firstOrNull()?.id
        }
    }

    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }
    val activeMenu = if (gameMode == SushiGoGameMode.PARTY) partyMenu else SushiGoPartyMenu.CLASSIC
    val matchingPreset = remember(partyMenu) { partyMenu.matchingPreset() }
    val maxPlayersForMode = if (gameMode == SushiGoGameMode.PARTY) {
        SushiGoController.PARTY_MAX_PLAYERS
    } else {
        SushiGoController.MAX_PLAYERS
    }
    val canStart = selectedGroup != null && (gameMode == SushiGoGameMode.CLASSIC || partyMenu.isValid)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (onSwitchGame != null) {
            item {
                OutlinedPillButton(
                    text = stringResource(R.string.sushigo_all_games),
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onClick = onSwitchGame,
                    height = 38.dp
                )
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetaPillBadge(
                    text = stringResource(
                        CoreR.string.game_player_range_badge,
                        SushiGoController.MIN_PLAYERS,
                        maxPlayersForMode
                    )
                )
                MetaPillBadge(text = stringResource(R.string.sushigo_rounds_badge))
                if (gameMode == SushiGoGameMode.PARTY) {
                    MetaPillBadge(text = stringResource(R.string.sushigo_party_badge))
                }
            }
        }

        // Select Group Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(CoreR.string.game_choose_group),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (groups.isEmpty()) {
                        Text(
                            text = stringResource(CoreR.string.game_no_groups_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TonalPillButton(
                            text = stringResource(CoreR.string.game_go_to_groups),
                            icon = Icons.Rounded.Groups,
                            onClick = onGoToGroups
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            groups.forEach { group ->
                                SelectablePillChip(
                                    label = "${group.name} (${group.players.size})",
                                    selected = selectedGroupId == group.id,
                                    leadingDotColor = Color(group.accentColorHex),
                                    onClick = { selectedGroupId = group.id }
                                )
                            }
                        }

                        selectedGroup?.let { grp ->
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                grp.players.forEach { player ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(
                                                start = 4.dp,
                                                end = 10.dp,
                                                top = 3.dp,
                                                bottom = 3.dp
                                            ),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            PlayerAvatarBadge(
                                                name = player.name,
                                                colorHex = player.colorHex,
                                                size = 20.dp
                                            )
                                            Text(
                                                text = player.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            val playerCount = grp.players.size
                            val dealCount = SushiGoScoring.cardsPerRound(playerCount, gameMode)
                            if (dealCount != null) {
                                if (gameMode == SushiGoGameMode.PARTY) {
                                    val dessertsText = listOfNotNull(
                                        SushiGoScoring.partyDessertsForRound(playerCount, 1),
                                        SushiGoScoring.partyDessertsForRound(playerCount, 2),
                                        SushiGoScoring.partyDessertsForRound(playerCount, 3)
                                    ).joinToString(" / ")
                                    Text(
                                        text = stringResource(
                                            R.string.sushigo_party_deal_hint,
                                            playerCount,
                                            dealCount,
                                            dessertsText
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        text = stringResource(
                                            R.string.sushigo_deal_hint,
                                            playerCount,
                                            dealCount
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Text(
                                    text = if (gameMode == SushiGoGameMode.PARTY) {
                                        stringResource(R.string.sushigo_party_player_count_note, playerCount)
                                    } else {
                                        stringResource(R.string.sushigo_player_count_note, playerCount)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Game Mode Card (Classic / Sushi Go Party!)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.sushigo_mode_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    PillSegmentedControl(
                        options = listOf(
                            SushiGoGameMode.CLASSIC to stringResource(R.string.sushigo_mode_classic),
                            SushiGoGameMode.PARTY to stringResource(R.string.sushigo_mode_party)
                        ),
                        selected = gameMode,
                        onSelect = { gameMode = it }
                    )

                    Text(
                        text = when (gameMode) {
                            SushiGoGameMode.CLASSIC -> stringResource(R.string.sushigo_mode_classic_desc)
                            SushiGoGameMode.PARTY -> stringResource(R.string.sushigo_mode_party_desc)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Sushi Go Party! Menu Selection Card
        if (gameMode == SushiGoGameMode.PARTY) {
            item {
                SushiGoPartyMenuCard(
                    menu = partyMenu,
                    matchingPreset = matchingPreset,
                    playerCount = selectedGroup?.players?.size ?: 4,
                    customizeExpanded = customizeMenuExpanded,
                    onToggleCustomize = { customizeMenuExpanded = !customizeMenuExpanded },
                    onSelectPreset = { preset -> partyMenu = preset.toMenu() },
                    onUpdateMenu = { updated -> partyMenu = updated }
                )
            }
        }

        item {
            PrimaryPillButton(
                text = stringResource(CoreR.string.game_start_button),
                icon = Icons.Rounded.PlayArrow,
                enabled = canStart,
                onClick = {
                    selectedGroup?.let { grp -> onStartMatch(grp, gameMode, partyMenu) }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Collapsible Scoring Quick Guide Card (adapts to Classic or selected Party Menu)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { guideExpanded = !guideExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.sushigo_guide_title),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (guideExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    AnimatedVisibility(visible = guideExpanded) {
                        SushiGoGuideLines(
                            menu = activeMenu,
                            isPartyMode = gameMode == SushiGoGameMode.PARTY,
                            playerCount = selectedGroup?.players?.size ?: 4
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SushiGoPartyMenuCard(
    menu: SushiGoPartyMenu,
    matchingPreset: SushiGoPartyPreset?,
    playerCount: Int,
    customizeExpanded: Boolean,
    onToggleCustomize: () -> Unit,
    onSelectPreset: (SushiGoPartyPreset) -> Unit,
    onUpdateMenu: (SushiGoPartyMenu) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.sushigo_menu_section),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                MetaPillBadge(
                    text = if (matchingPreset != null) {
                        presetLabel(matchingPreset)
                    } else {
                        stringResource(R.string.sushigo_menu_custom)
                    }
                )
            }

            // Official 8 Preset Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SushiGoPartyPreset.entries.forEach { preset ->
                    SelectablePillChip(
                        label = presetLabel(preset),
                        selected = matchingPreset == preset,
                        onClick = { onSelectPreset(preset) }
                    )
                }
            }

            // Compact summary of currently selected menu cards
            ActiveMenuSummaryPills(menu = menu)

            if (playerCount == 2 && (
                    menu.hasAppetizer(SushiGoAppetizerType.EDAMAME) ||
                        menu.hasSpecial(SushiGoSpecialType.SPOON)
                    )
            ) {
                Text(
                    text = stringResource(R.string.sushigo_party_two_player_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            if (!menu.isValid) {
                Text(
                    text = stringResource(R.string.sushigo_menu_incomplete_hint),
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Expandable Custom Menu Picker
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCustomize),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.sushigo_menu_customize),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (customizeExpanded) {
                        Icons.Rounded.KeyboardArrowUp
                    } else {
                        Icons.Rounded.KeyboardArrowDown
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = customizeExpanded) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.sushigo_menu_always_nigiri),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // 1. Roll (choose 1)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader(text = stringResource(R.string.sushigo_menu_cat_roll))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SushiGoRollType.entries.forEach { roll ->
                                SelectablePillChip(
                                    label = rollLabel(roll),
                                    selected = menu.roll == roll,
                                    onClick = { onUpdateMenu(menu.copy(roll = roll)) }
                                )
                            }
                        }
                    }

                    // 2. Appetizers (choose 3)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader(
                            text = stringResource(
                                R.string.sushigo_menu_cat_appetizers,
                                menu.appetizers.distinct().size,
                                SushiGoPartyMenu.REQUIRED_APPETIZERS
                            )
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SushiGoAppetizerType.entries.forEach { app ->
                                SelectablePillChip(
                                    label = appetizerLabel(app),
                                    selected = menu.hasAppetizer(app),
                                    onClick = { onUpdateMenu(menu.toggleAppetizer(app)) }
                                )
                            }
                        }
                    }

                    // 3. Specials (choose 2)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader(
                            text = stringResource(
                                R.string.sushigo_menu_cat_specials,
                                menu.specials.distinct().size,
                                SushiGoPartyMenu.REQUIRED_SPECIALS
                            )
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SushiGoSpecialType.entries.forEach { special ->
                                SelectablePillChip(
                                    label = specialLabel(special),
                                    selected = menu.hasSpecial(special),
                                    onClick = { onUpdateMenu(menu.toggleSpecial(special)) }
                                )
                            }
                        }
                    }

                    // 4. Dessert (choose 1)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader(text = stringResource(R.string.sushigo_menu_cat_dessert))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SushiGoDessertType.entries.forEach { dessert ->
                                SelectablePillChip(
                                    label = dessertLabel(dessert),
                                    selected = menu.dessert == dessert,
                                    onClick = { onUpdateMenu(menu.copy(dessert = dessert)) }
                                )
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
private fun ActiveMenuSummaryPills(menu: SushiGoPartyMenu) {
    val tags = buildList {
        add(rollLabel(menu.roll))
        menu.appetizers.forEach { add(appetizerLabel(it)) }
        menu.specials.forEach { add(specialLabel(it)) }
        add(dessertLabel(menu.dessert))
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tags.forEach { label ->
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SushiGoGuideLines(
    menu: SushiGoPartyMenu,
    isPartyMode: Boolean,
    playerCount: Int
) {
    Column(
        modifier = Modifier.padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (menu.roll) {
            SushiGoRollType.MAKI -> {
                if (isPartyMode && playerCount >= 6) {
                    GuideLine(text = stringResource(R.string.sushigo_guide_maki_large))
                } else {
                    GuideLine(text = stringResource(R.string.sushigo_guide_maki))
                }
            }

            SushiGoRollType.TEMAKI -> GuideLine(text = stringResource(R.string.sushigo_guide_temaki))
            SushiGoRollType.URAMAKI -> GuideLine(text = stringResource(R.string.sushigo_guide_uramaki))
        }

        menu.appetizers.forEach { app ->
            val res = when (app) {
                SushiGoAppetizerType.TEMPURA -> R.string.sushigo_guide_tempura
                SushiGoAppetizerType.SASHIMI -> R.string.sushigo_guide_sashimi
                SushiGoAppetizerType.DUMPLING -> R.string.sushigo_guide_dumplings
                SushiGoAppetizerType.EEL -> R.string.sushigo_guide_eel
                SushiGoAppetizerType.TOFU -> R.string.sushigo_guide_tofu
                SushiGoAppetizerType.ONIGIRI -> R.string.sushigo_guide_onigiri
                SushiGoAppetizerType.EDAMAME -> R.string.sushigo_guide_edamame
                SushiGoAppetizerType.MISO_SOUP -> R.string.sushigo_guide_miso_soup
            }
            GuideLine(text = stringResource(res))
        }

        GuideLine(
            text = if (menu.hasWasabi) {
                stringResource(R.string.sushigo_guide_nigiri)
            } else {
                stringResource(R.string.sushigo_guide_nigiri_plain)
            }
        )

        if (menu.hasSoySauce) {
            GuideLine(text = stringResource(R.string.sushigo_guide_soy_sauce))
        }
        if (menu.hasTea) {
            GuideLine(text = stringResource(R.string.sushigo_guide_tea))
        }
        if (menu.hasTakeoutBox) {
            GuideLine(text = stringResource(R.string.sushigo_guide_takeout_box))
        }

        val dessertGuideRes = when (menu.dessert) {
            SushiGoDessertType.PUDDING -> R.string.sushigo_guide_pudding
            SushiGoDessertType.GREEN_TEA_ICE_CREAM -> R.string.sushigo_guide_ice_cream
            SushiGoDessertType.FRUIT -> R.string.sushigo_guide_fruit
        }
        GuideLine(text = stringResource(dessertGuideRes))
    }
}

@Composable
private fun GuideLine(text: String) {
    Text(
        text = "• $text",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SushiGoLiveView(
    match: SushiGoMatch,
    syncState: LocalSyncUiState,
    onAdjustCard: (String, SushiGoCardType, Int) -> Unit,
    onSetCardCount: (String, SushiGoCardType, Int) -> Unit,
    onClearPlayerRound: (String) -> Unit,
    onPreviousRound: () -> Unit,
    onNextRound: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)?,
    onOpenLocalSync: () -> Unit
) {
    var showEndConfirm by remember { mutableStateOf(false) }
    var showIncompleteRound by remember { mutableStateOf(false) }
    var showDiscardRound by remember { mutableStateOf(false) }
    var historyExpanded by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var expandedPlayerId by remember(match.round, match.isFinished) {
        mutableStateOf(if (match.isFinished) null else match.players.firstOrNull()?.id)
    }

    val canEdit = syncState.canEditScores
    val activeMenu = match.activeMenu
    val rollBonuses = remember(match.currentEntries, match.players, match.mode, match.menu) {
        match.currentRollBonuses()
    }
    val edamameBonuses = remember(match.currentEntries, match.players, match.mode, match.menu) {
        match.currentEdamameBonuses()
    }
    val dessertBonuses = remember(match.history, match.currentEntries, match.isFinished, match.round, match.menu) {
        match.dessertBonuses()
    }
    val leaders = remember(match.previousScores, match.currentEntries, match.history, match.isFinished, match.round) {
        match.leaderIds()
    }
    val winners = remember(match.isFinished, match.previousScores, match.history, match.players) {
        match.winners()
    }
    val displayPlayers = remember(match.isFinished, match.players, match.previousScores, match.currentEntries, match.history) {
        if (match.isFinished) match.rankedPlayers() else match.players
    }
    val cardsDealt = SushiGoScoring.cardsPerRound(match.players.size, match.mode)
    val partyDessertsThisRound = if (match.isPartyMode && !match.isFinished) {
        SushiGoScoring.partyDessertsForRound(match.players.size, match.round)
    } else {
        null
    }
    val matchingPreset = remember(match.menu) { match.menu.matchingPreset() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Local Sync Status Banner
        if (syncState.isHost || syncState.isGuest) {
            item {
                val bannerText = when {
                    syncState.isHost -> stringResource(
                        CoreR.string.sync_banner_hosting,
                        syncState.connectedPeers.size
                    )

                    syncState.isGuestViewOnly -> stringResource(
                        CoreR.string.sync_banner_view_only,
                        syncState.hostName.orEmpty()
                    )

                    else -> stringResource(
                        CoreR.string.sync_banner_collab,
                        syncState.hostName.orEmpty()
                    )
                }
                val containerColor = when {
                    syncState.isHost -> MaterialTheme.colorScheme.primaryContainer
                    syncState.isGuestViewOnly -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer
                }
                val contentColor = when {
                    syncState.isHost -> MaterialTheme.colorScheme.onPrimaryContainer
                    syncState.isGuestViewOnly -> MaterialTheme.colorScheme.onTertiaryContainer
                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                }
                Surface(
                    onClick = onOpenLocalSync,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    color = containerColor,
                    contentColor = contentColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (syncState.isGuestViewOnly) {
                                Icons.Rounded.Visibility
                            } else {
                                Icons.Rounded.WifiTethering
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(CoreR.string.sync_banner_manage),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Match Header Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = match.groupName,
                                style = MaterialTheme.typography.titleLargeEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (onOpenLiveStats != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            LiveStatsChip(onClick = onOpenLiveStats)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = if (match.isFinished) {
                                    stringResource(R.string.sushigo_final_badge)
                                } else {
                                    stringResource(
                                        R.string.sushigo_round_of_total,
                                        match.round,
                                        match.totalRounds
                                    )
                                },
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        if (match.isPartyMode) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.sushigo_party_badge),
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (!match.isFinished && cardsDealt != null) {
                            MetaPillBadge(
                                text = stringResource(R.string.sushigo_cards_badge, cardsDealt)
                            )
                        }
                        if (partyDessertsThisRound != null) {
                            MetaPillBadge(
                                text = stringResource(
                                    R.string.sushigo_party_desserts_round_badge,
                                    partyDessertsThisRound
                                )
                            )
                        }
                    }

                    // Collapsible Active Party Menu Strip
                    if (match.isPartyMode) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { menuExpanded = !menuExpanded },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val menuHeader = buildString {
                                        append(stringResource(R.string.sushigo_active_menu_label))
                                        append(": ")
                                        append(
                                            if (matchingPreset != null) {
                                                presetLabel(matchingPreset)
                                            } else {
                                                stringResource(R.string.sushigo_menu_custom)
                                            }
                                        )
                                    }
                                    Text(
                                        text = menuHeader,
                                        style = MaterialTheme.typography.labelMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (menuExpanded) {
                                            Icons.Rounded.KeyboardArrowUp
                                        } else {
                                            Icons.Rounded.KeyboardArrowDown
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                AnimatedVisibility(visible = menuExpanded) {
                                    Box(modifier = Modifier.padding(top = 8.dp)) {
                                        ActiveMenuSummaryPills(menu = activeMenu)
                                    }
                                }
                            }
                        }
                    }

                    // Live Roll, Edamame & Dessert Standing Strip
                    if (!match.isFinished) {
                        SushiGoStandingStrip(
                            match = match,
                            rollBonuses = rollBonuses,
                            edamameBonuses = edamameBonuses,
                            dessertBonuses = dessertBonuses
                        )
                    }

                    // Round Navigation Actions
                    if (!match.isFinished && canEdit) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedPillButton(
                                text = stringResource(CoreR.string.game_previous_round),
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                enabled = match.canGoToPreviousRound,
                                onClick = {
                                    if (match.hasInProgressEntries) {
                                        showDiscardRound = true
                                    } else {
                                        onPreviousRound()
                                    }
                                },
                                height = 50.dp,
                                modifier = Modifier.weight(1f)
                            )
                            PrimaryPillButton(
                                text = if (match.isFinalRound) {
                                    stringResource(R.string.sushigo_finish_game)
                                } else {
                                    stringResource(CoreR.string.game_next_round)
                                },
                                icon = if (match.isFinalRound) {
                                    Icons.Rounded.EmojiEvents
                                } else {
                                    Icons.AutoMirrored.Rounded.ArrowForward
                                },
                                onClick = {
                                    if (match.playersMissingRoundEntry().isNotEmpty()) {
                                        showIncompleteRound = true
                                    } else {
                                        onNextRound()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Winner Banner Card (when finished)
        if (match.isFinished && winners.isNotEmpty()) {
            item {
                val winnerNames = winners.joinToString(" & ") { it.name }
                val winningScore = match.totalScore(winners.first().id)
                val wonByTiebreak = match.wonByDessertTiebreaker()
                val winningDesserts = match.totalDessertCardCount(winners.first().id)

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (winners.size > 1) {
                                        stringResource(R.string.sushigo_winner_tie_title, winnerNames)
                                    } else {
                                        stringResource(CoreR.string.game_winner_title, winnerNames)
                                    },
                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = stringResource(
                                        R.string.sushigo_winner_subtitle,
                                        winningScore,
                                        match.totalRounds
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
                                if (wonByTiebreak) {
                                    Text(
                                        text = if (match.activeDessert == SushiGoDessertType.PUDDING) {
                                            stringResource(
                                                R.string.sushigo_winner_pudding_tiebreak,
                                                winningDesserts
                                            )
                                        } else {
                                            stringResource(
                                                R.string.sushigo_winner_dessert_tiebreak,
                                                winningDesserts
                                            )
                                        },
                                        style = MaterialTheme.typography.labelMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }

                        if (!syncState.isGuest) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PrimaryPillButton(
                                    text = stringResource(CoreR.string.game_finish_save),
                                    icon = Icons.Rounded.Save,
                                    onClick = onSaveAndEndMatch,
                                    modifier = Modifier.weight(1f)
                                )
                                TonalPillButton(
                                    text = stringResource(CoreR.string.game_reset_scores),
                                    icon = Icons.Rounded.Replay,
                                    onClick = onRematch,
                                    height = 50.dp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (match.canGoToPreviousRound) {
                                OutlinedPillButton(
                                    text = stringResource(CoreR.string.game_previous_round),
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    onClick = onPreviousRound,
                                    height = 40.dp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Player Cards
        items(displayPlayers, key = { it.id }) { player ->
            val entry = match.entryOf(player.id)
            val rollBonus = rollBonuses[player.id] ?: 0
            val edamameBonus = edamameBonuses[player.id] ?: 0
            val roundScore = match.currentRoundScore(player.id)
            val appliedDessert = match.appliedDessertBonus(player.id)
            val isExpanded = !match.isFinished && expandedPlayerId == player.id

            SushiGoPlayerCard(
                match = match,
                rank = match.rankOf(player.id),
                player = player,
                totalScore = match.totalScore(player.id),
                roundScore = roundScore,
                rollBonus = rollBonus,
                edamameBonus = edamameBonus,
                appliedDessertBonus = appliedDessert,
                entry = entry,
                isLeader = player.id in leaders,
                isExpanded = isExpanded,
                canEdit = canEdit && !match.isFinished,
                onToggleExpanded = {
                    if (!match.isFinished) {
                        expandedPlayerId = if (expandedPlayerId == player.id) null else player.id
                    }
                },
                onAdjustCard = { type, delta -> onAdjustCard(player.id, type, delta) },
                onSetCardCount = { type, count -> onSetCardCount(player.id, type, count) },
                onClearRound = { onClearPlayerRound(player.id) }
            )
        }

        // Collapsible Round History Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(CoreR.string.game_history_title)} (${match.history.size})",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TonalPillButton(
                            text = if (historyExpanded) {
                                stringResource(CoreR.string.action_close)
                            } else {
                                "${match.history.size}"
                            },
                            icon = if (historyExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            onClick = { historyExpanded = !historyExpanded },
                            height = 36.dp,
                            horizontalPadding = 12.dp
                        )
                    }

                    AnimatedVisibility(visible = historyExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (match.history.isEmpty()) {
                                Text(
                                    text = stringResource(CoreR.string.game_history_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                match.history.sortedBy { it.roundNumber }.forEach { rec ->
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Text(
                                        text = stringResource(CoreR.string.game_round_label, rec.roundNumber),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val recRolls = rec.effectiveRollBonuses()
                                        match.players.forEach { p ->
                                            val delta = rec.roundDeltas[p.id] ?: 0
                                            val rollPts = recRolls[p.id] ?: 0
                                            val recEntry = rec.entries[p.id] ?: SushiGoRoundEntry()
                                            val extra = buildList {
                                                if (rollPts != 0) {
                                                    val prefix = when (match.activeRoll) {
                                                        SushiGoRollType.MAKI -> "M"
                                                        SushiGoRollType.TEMAKI -> "T"
                                                        SushiGoRollType.URAMAKI -> "U"
                                                    }
                                                    add("$prefix${formatSignedPoints(rollPts)}")
                                                }
                                                when (match.activeDessert) {
                                                    SushiGoDessertType.PUDDING -> {
                                                        if (recEntry.puddings > 0) add("P×${recEntry.puddings}")
                                                    }

                                                    SushiGoDessertType.GREEN_TEA_ICE_CREAM -> {
                                                        if (recEntry.greenTeaIceCream > 0) {
                                                            add("IC×${recEntry.greenTeaIceCream}")
                                                        }
                                                    }

                                                    SushiGoDessertType.FRUIT -> {
                                                        if (recEntry.fruitIconsThisRound > 0) {
                                                            add("F×${recEntry.fruitIconsThisRound}")
                                                        }
                                                    }
                                                }
                                            }.joinToString(" ")
                                            val label = if (extra.isNotEmpty()) {
                                                "${p.name}: ${formatSignedPoints(delta)} ($extra)"
                                            } else {
                                                "${p.name}: ${formatSignedPoints(delta)}"
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (match.isFinished) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Text(
                                        text = if (match.activeDessert == SushiGoDessertType.PUDDING) {
                                            stringResource(R.string.sushigo_history_pudding_title)
                                        } else {
                                            stringResource(R.string.sushigo_history_dessert_title)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        maxLines = 1
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        match.players.forEach { p ->
                                            val bonus = dessertBonuses[p.id] ?: 0
                                            val countText = when (match.activeDessert) {
                                                SushiGoDessertType.PUDDING -> "×${match.totalPuddings(p.id)}"
                                                SushiGoDessertType.GREEN_TEA_ICE_CREAM -> "×${match.totalGreenTeaIceCream(p.id)}"
                                                SushiGoDessertType.FRUIT -> {
                                                    val (w, pi, o) = match.totalFruitCounts(p.id)
                                                    "$w/$pi/$o"
                                                }
                                            }
                                            val bg = when {
                                                bonus > 0 -> MaterialTheme.colorScheme.secondaryContainer
                                                bonus < 0 -> MaterialTheme.colorScheme.errorContainer
                                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                            }
                                            val fg = when {
                                                bonus > 0 -> MaterialTheme.colorScheme.onSecondaryContainer
                                                bonus < 0 -> MaterialTheme.colorScheme.onErrorContainer
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Surface(shape = CircleShape, color = bg) {
                                                Text(
                                                    text = "${p.name}: $countText (${formatSignedPoints(bonus)})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = fg,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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

        // Bottom Controls
        if (!syncState.isGuest) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedPillButton(
                        text = stringResource(CoreR.string.game_reset_scores),
                        icon = Icons.Rounded.Replay,
                        onClick = onRematch,
                        height = 46.dp,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedPillButton(
                        text = stringResource(CoreR.string.game_end),
                        icon = Icons.Rounded.Stop,
                        contentColor = MaterialTheme.colorScheme.error,
                        onClick = { showEndConfirm = true },
                        height = 46.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showIncompleteRound) {
        val names = match.playersMissingRoundEntry().joinToString(", ") { it.name }
        ScoreGuardDialog(
            title = stringResource(CoreR.string.game_incomplete_round_title),
            body = stringResource(CoreR.string.game_incomplete_round_body, names),
            confirmLabel = stringResource(CoreR.string.game_incomplete_round_continue),
            onConfirm = {
                showIncompleteRound = false
                onNextRound()
            },
            onDismiss = { showIncompleteRound = false }
        )
    }

    if (showDiscardRound) {
        ScoreGuardDialog(
            title = stringResource(CoreR.string.game_discard_round_title),
            body = stringResource(CoreR.string.game_discard_round_body),
            confirmLabel = stringResource(CoreR.string.game_discard_round_confirm),
            onConfirm = {
                showDiscardRound = false
                onPreviousRound()
            },
            onDismiss = { showDiscardRound = false }
        )
    }

    if (showEndConfirm) {
        val canSaveStats = match.hasAnyRecordedProgress()
        AlertDialog(
            onDismissRequest = { showEndConfirm = false },
            title = { Text(stringResource(CoreR.string.game_end_confirm_title)) },
            text = { Text(stringResource(CoreR.string.game_end_confirm_body)) },
            confirmButton = {
                if (canSaveStats) {
                    PrimaryPillButton(
                        text = stringResource(CoreR.string.game_save_and_end),
                        onClick = {
                            showEndConfirm = false
                            onSaveAndEndMatch()
                        }
                    )
                } else {
                    PrimaryPillButton(
                        text = stringResource(CoreR.string.game_end),
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White,
                        onClick = {
                            showEndConfirm = false
                            onEndMatch()
                        }
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canSaveStats) {
                        TextButton(
                            onClick = {
                                showEndConfirm = false
                                onEndMatch()
                            },
                            shapes = ButtonDefaults.shapes()
                        ) {
                            Text(
                                text = stringResource(CoreR.string.game_discard),
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    TextButton(
                        onClick = { showEndConfirm = false },
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(
                            text = stringResource(CoreR.string.action_cancel),
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SushiGoStandingStrip(
    match: SushiGoMatch,
    rollBonuses: Map<String, Int>,
    edamameBonuses: Map<String, Int>,
    dessertBonuses: Map<String, Int>
) {
    val rollScorers = match.players
        .mapNotNull { p ->
            val bonus = rollBonuses[p.id] ?: 0
            if (bonus != 0) p to bonus else null
        }
        .sortedByDescending { it.second }

    val edamameScorers = if (match.activeMenu.hasAppetizer(SushiGoAppetizerType.EDAMAME)) {
        match.players.mapNotNull { p ->
            val bonus = edamameBonuses[p.id] ?: 0
            if (bonus > 0) p to bonus else null
        }.sortedByDescending { it.second }
    } else {
        emptyList()
    }

    val dessertPlayers = if (match.isFinalRound) {
        match.players
    } else {
        match.players.filter { match.dessertTiebreakValue(it.id) > 0 }
    }
    val showDessertRow = match.isFinalRound || dessertPlayers.isNotEmpty()

    if (rollScorers.isEmpty() && edamameScorers.isEmpty() && !showDessertRow) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (rollScorers.isNotEmpty()) {
                val rollTitle = when (match.activeRoll) {
                    SushiGoRollType.MAKI -> stringResource(R.string.sushigo_maki_strip_label)
                    SushiGoRollType.TEMAKI -> stringResource(R.string.sushigo_card_temaki)
                    SushiGoRollType.URAMAKI -> stringResource(R.string.sushigo_card_uramaki)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$rollTitle:",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    rollScorers.forEach { (player, bonus) ->
                        val bg = if (bonus > 0) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        }
                        val fg = if (bonus > 0) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        }
                        Surface(shape = CircleShape, color = bg) {
                            Text(
                                text = "${player.name} ${formatSignedPoints(bonus)}",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = fg,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (edamameScorers.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.sushigo_edamame_strip_label)}:",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    edamameScorers.forEach { (player, bonus) ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "${player.name} ${formatSignedPoints(bonus)}",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (showDessertRow) {
                val dessertTitle = when (match.activeDessert) {
                    SushiGoDessertType.PUDDING -> stringResource(R.string.sushigo_pudding_strip_label)
                    SushiGoDessertType.GREEN_TEA_ICE_CREAM -> stringResource(R.string.sushigo_card_ice_cream_short)
                    SushiGoDessertType.FRUIT -> stringResource(R.string.sushigo_card_fruit)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$dessertTitle:",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    dessertPlayers.forEach { p ->
                        val bonus = if (match.isFinalRound) (dessertBonuses[p.id] ?: 0) else 0
                        val chipBg = when {
                            bonus > 0 -> MaterialTheme.colorScheme.secondaryContainer
                            bonus < 0 -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                        val chipFg = when {
                            bonus > 0 -> MaterialTheme.colorScheme.onSecondaryContainer
                            bonus < 0 -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val countStr = when (match.activeDessert) {
                            SushiGoDessertType.PUDDING -> "×${match.totalPuddings(p.id)}"
                            SushiGoDessertType.GREEN_TEA_ICE_CREAM -> "×${match.totalGreenTeaIceCream(p.id)}"
                            SushiGoDessertType.FRUIT -> {
                                val (w, pi, o) = match.totalFruitCounts(p.id)
                                "$w/$pi/$o"
                            }
                        }
                        val suffix = if (match.isFinalRound && bonus != 0) {
                            " (${formatSignedPoints(bonus)})"
                        } else {
                            ""
                        }
                        Surface(shape = CircleShape, color = chipBg) {
                            Text(
                                text = "${p.name} $countStr$suffix",
                                style = MaterialTheme.typography.labelSmall,
                                color = chipFg,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                if (match.isFinalRound) {
                    Text(
                        text = if (match.activeDessert == SushiGoDessertType.PUDDING) {
                            stringResource(R.string.sushigo_pudding_final_note)
                        } else {
                            stringResource(R.string.sushigo_dessert_final_note)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SushiGoPlayerCard(
    match: SushiGoMatch,
    rank: Int,
    player: SushiGoPlayer,
    totalScore: Int,
    roundScore: Int,
    rollBonus: Int,
    edamameBonus: Int,
    appliedDessertBonus: Int,
    entry: SushiGoRoundEntry,
    isLeader: Boolean,
    isExpanded: Boolean,
    canEdit: Boolean,
    onToggleExpanded: () -> Unit,
    onAdjustCard: (SushiGoCardType, Int) -> Unit,
    onSetCardCount: (SushiGoCardType, Int) -> Unit,
    onClearRound: () -> Unit
) {
    val activeMenu = match.activeMenu
    val isFinished = match.isFinished
    val isFinalRound = match.isFinalRound
    val totalPuddings = match.totalPuddings(player.id)
    val totalIceCream = match.totalGreenTeaIceCream(player.id)
    val totalFruitTriple = match.totalFruitCounts(player.id)
    val totalFruitIcons = totalFruitTriple.first + totalFruitTriple.second + totalFruitTriple.third
    val hasAnyDessert = match.dessertTiebreakValue(player.id) > 0

    val borderColor = when {
        isLeader -> MaterialTheme.colorScheme.tertiary
        isExpanded -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isLeader || isExpanded) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Player Header Row (tappable to expand/collapse card counter)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isFinished, onClick = onToggleExpanded),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isLeader) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            maxLines = 1,
                            softWrap = false,
                            color = if (isLeader) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                PlayerAvatarBadge(name = player.name, colorHex = player.colorHex, size = 34.dp)
                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = player.name,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isLeader) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = stringResource(CoreR.string.game_leader_badge),
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    val subtitle = when {
                        isFinished -> {
                            val base = when (match.activeDessert) {
                                SushiGoDessertType.PUDDING -> stringResource(R.string.sushigo_pudding_chip, totalPuddings)
                                SushiGoDessertType.GREEN_TEA_ICE_CREAM -> stringResource(R.string.sushigo_ice_cream_chip, totalIceCream)
                                SushiGoDessertType.FRUIT -> stringResource(R.string.sushigo_fruit_chip, totalFruitIcons)
                            }
                            if (appliedDessertBonus != 0) {
                                "$base (${formatSignedPoints(appliedDessertBonus)})"
                            } else {
                                base
                            }
                        }

                        entry.isEmpty && rollBonus == 0 && edamameBonus == 0 -> {
                            stringResource(R.string.sushigo_tap_to_score)
                        }

                        else -> buildList {
                            add(stringResource(R.string.sushigo_round_pts_label, formatSignedPoints(roundScore)))
                            if (rollBonus != 0) {
                                val rollRes = when (match.activeRoll) {
                                    SushiGoRollType.MAKI -> R.string.sushigo_maki_bonus_chip
                                    SushiGoRollType.TEMAKI -> R.string.sushigo_temaki_bonus_chip
                                    SushiGoRollType.URAMAKI -> R.string.sushigo_uramaki_bonus_chip
                                }
                                add(stringResource(rollRes, formatSignedPoints(rollBonus)))
                            }
                            if (edamameBonus > 0) {
                                add(stringResource(R.string.sushigo_edamame_bonus_chip, formatSignedPoints(edamameBonus)))
                            }
                            if (isFinalRound && appliedDessertBonus != 0) {
                                val bonusRes = when (match.activeDessert) {
                                    SushiGoDessertType.PUDDING -> R.string.sushigo_pudding_bonus_chip
                                    SushiGoDessertType.GREEN_TEA_ICE_CREAM -> R.string.sushigo_ice_cream_bonus_chip
                                    SushiGoDessertType.FRUIT -> R.string.sushigo_fruit_bonus_chip
                                }
                                add(stringResource(bonusRes, formatSignedPoints(appliedDessertBonus)))
                            } else if (hasAnyDessert) {
                                val countChip = when (match.activeDessert) {
                                    SushiGoDessertType.PUDDING -> stringResource(R.string.sushigo_pudding_chip, totalPuddings)
                                    SushiGoDessertType.GREEN_TEA_ICE_CREAM -> stringResource(R.string.sushigo_ice_cream_chip, totalIceCream)
                                    SushiGoDessertType.FRUIT -> stringResource(R.string.sushigo_fruit_chip, totalFruitIcons)
                                }
                                add(countChip)
                            }
                        }.joinToString(" • ")
                    }

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = totalScore.toString(),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = if (isLeader) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (!isFinished) {
                        Icon(
                            imageVector = if (isExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Compact summary pills when collapsed and has cards
            if (!isFinished && !isExpanded && (!entry.isEmpty || hasAnyDessert)) {
                CollapsedEntryChips(
                    match = match,
                    entry = entry,
                    rollBonus = rollBonus,
                    edamameBonus = edamameBonus,
                    totalPuddings = totalPuddings,
                    totalIceCream = totalIceCream,
                    totalFruitIcons = totalFruitIcons
                )
            }

            // Expanded Card Counter Pad
            AnimatedVisibility(visible = isExpanded) {
                var wasabiMode by remember(player.id, activeMenu.hasWasabi) { mutableStateOf(false) }
                val plainNigiriCount = entry.eggNigiri + entry.salmonNigiri + entry.squidNigiri
                val wasabiNigiriCount = entry.wasabiEgg + entry.wasabiSalmon + entry.wasabiSquid
                val rowDividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                val nonOnigiriAppetizers = activeMenu.appetizers.filter { it != SushiGoAppetizerType.ONIGIRI }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Section 1: Rolls & Appetizers
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader(text = stringResource(R.string.sushigo_section_sets))
                        StepperGroupCard {
                            // Active Roll
                            when (match.activeRoll) {
                                SushiGoRollType.MAKI -> {
                                    val makiHint = if (match.usesSixToEightMakiRules) {
                                        stringResource(R.string.sushigo_hint_maki_large)
                                    } else {
                                        stringResource(R.string.sushigo_hint_maki)
                                    }
                                    CardStepperRow(
                                        label = stringResource(R.string.sushigo_card_maki),
                                        sublabel = if (rollBonus > 0) {
                                            formatSignedPoints(rollBonus)
                                        } else {
                                            makiHint
                                        },
                                        highlightSublabel = rollBonus > 0,
                                        count = entry.makiIcons,
                                        enabled = canEdit,
                                        onDecrement = { onAdjustCard(SushiGoCardType.MAKI, -1) },
                                        onIncrement = { onAdjustCard(SushiGoCardType.MAKI, 1) }
                                    )
                                }

                                SushiGoRollType.TEMAKI -> {
                                    val temakiHint = if (match.players.size <= 2) {
                                        stringResource(R.string.sushigo_hint_temaki_2p)
                                    } else {
                                        stringResource(R.string.sushigo_hint_temaki)
                                    }
                                    CardStepperRow(
                                        label = stringResource(R.string.sushigo_card_temaki),
                                        sublabel = if (rollBonus != 0) {
                                            formatSignedPoints(rollBonus)
                                        } else {
                                            temakiHint
                                        },
                                        highlightSublabel = rollBonus > 0,
                                        errorSublabel = rollBonus < 0,
                                        count = entry.temaki,
                                        enabled = canEdit,
                                        onDecrement = { onAdjustCard(SushiGoCardType.TEMAKI, -1) },
                                        onIncrement = { onAdjustCard(SushiGoCardType.TEMAKI, 1) }
                                    )
                                }

                                SushiGoRollType.URAMAKI -> {
                                    UramakiRaceRow(
                                        entry = entry,
                                        enabled = canEdit,
                                        onTogglePlace = { cardType, currentlySet ->
                                            onSetCardCount(cardType, if (currentlySet) 0 else 1)
                                        }
                                    )
                                }
                            }

                            // Active non-Onigiri Appetizers
                            nonOnigiriAppetizers.forEach { appetizer ->
                                HorizontalDivider(color = rowDividerColor)
                                when (appetizer) {
                                    SushiGoAppetizerType.TEMPURA -> {
                                        CardStepperRow(
                                            label = stringResource(R.string.sushigo_card_tempura),
                                            sublabel = if (entry.tempuraPoints > 0) {
                                                formatSignedPoints(entry.tempuraPoints)
                                            } else {
                                                stringResource(R.string.sushigo_hint_tempura)
                                            },
                                            highlightSublabel = entry.tempuraPoints > 0,
                                            count = entry.tempura,
                                            enabled = canEdit,
                                            onDecrement = { onAdjustCard(SushiGoCardType.TEMPURA, -1) },
                                            onIncrement = { onAdjustCard(SushiGoCardType.TEMPURA, 1) }
                                        )
                                    }

                                    SushiGoAppetizerType.SASHIMI -> {
                                        CardStepperRow(
                                            label = stringResource(R.string.sushigo_card_sashimi),
                                            sublabel = if (entry.sashimiPoints > 0) {
                                                formatSignedPoints(entry.sashimiPoints)
                                            } else {
                                                stringResource(R.string.sushigo_hint_sashimi)
                                            },
                                            highlightSublabel = entry.sashimiPoints > 0,
                                            count = entry.sashimi,
                                            enabled = canEdit,
                                            onDecrement = { onAdjustCard(SushiGoCardType.SASHIMI, -1) },
                                            onIncrement = { onAdjustCard(SushiGoCardType.SASHIMI, 1) }
                                        )
                                    }

                                    SushiGoAppetizerType.DUMPLING -> {
                                        CardStepperRow(
                                            label = stringResource(R.string.sushigo_card_dumplings),
                                            sublabel = if (entry.dumplingPoints > 0) {
                                                formatSignedPoints(entry.dumplingPoints)
                                            } else {
                                                stringResource(R.string.sushigo_hint_dumplings)
                                            },
                                            highlightSublabel = entry.dumplingPoints > 0,
                                            count = entry.dumplings,
                                            enabled = canEdit,
                                            onDecrement = { onAdjustCard(SushiGoCardType.DUMPLING, -1) },
                                            onIncrement = { onAdjustCard(SushiGoCardType.DUMPLING, 1) }
                                        )
                                    }

                                    SushiGoAppetizerType.EEL -> {
                                        CardStepperRow(
                                            label = stringResource(R.string.sushigo_card_eel),
                                            sublabel = if (entry.eel > 0) {
                                                formatSignedPoints(entry.eelPoints)
                                            } else {
                                                stringResource(R.string.sushigo_hint_eel)
                                            },
                                            highlightSublabel = entry.eelPoints > 0,
                                            errorSublabel = entry.eelPoints < 0,
                                            count = entry.eel,
                                            enabled = canEdit,
                                            onDecrement = { onAdjustCard(SushiGoCardType.EEL, -1) },
                                            onIncrement = { onAdjustCard(SushiGoCardType.EEL, 1) }
                                        )
                                    }

                                    SushiGoAppetizerType.TOFU -> {
                                        CardStepperRow(
                                            label = stringResource(R.string.sushigo_card_tofu),
                                            sublabel = when {
                                                entry.tofu >= 3 -> stringResource(R.string.sushigo_hint_tofu_spoiled)
                                                entry.tofuPoints > 0 -> formatSignedPoints(entry.tofuPoints)
                                                else -> stringResource(R.string.sushigo_hint_tofu)
                                            },
                                            highlightSublabel = entry.tofuPoints > 0,
                                            errorSublabel = entry.tofu >= 3,
                                            count = entry.tofu,
                                            enabled = canEdit,
                                            onDecrement = { onAdjustCard(SushiGoCardType.TOFU, -1) },
                                            onIncrement = { onAdjustCard(SushiGoCardType.TOFU, 1) }
                                        )
                                    }

                                    SushiGoAppetizerType.MISO_SOUP -> {
                                        CardStepperRow(
                                            label = stringResource(R.string.sushigo_card_miso_soup),
                                            sublabel = if (entry.misoSoupPoints > 0) {
                                                formatSignedPoints(entry.misoSoupPoints)
                                            } else {
                                                stringResource(R.string.sushigo_hint_miso_soup)
                                            },
                                            highlightSublabel = entry.misoSoupPoints > 0,
                                            count = entry.misoSoup,
                                            enabled = canEdit,
                                            onDecrement = { onAdjustCard(SushiGoCardType.MISO_SOUP, -1) },
                                            onIncrement = { onAdjustCard(SushiGoCardType.MISO_SOUP, 1) }
                                        )
                                    }

                                    SushiGoAppetizerType.EDAMAME -> {
                                        CardStepperRow(
                                            label = stringResource(R.string.sushigo_card_edamame),
                                            sublabel = if (edamameBonus > 0) {
                                                formatSignedPoints(edamameBonus)
                                            } else {
                                                stringResource(R.string.sushigo_hint_edamame)
                                            },
                                            highlightSublabel = edamameBonus > 0,
                                            count = entry.edamame,
                                            enabled = canEdit,
                                            onDecrement = { onAdjustCard(SushiGoCardType.EDAMAME, -1) },
                                            onIncrement = { onAdjustCard(SushiGoCardType.EDAMAME, 1) }
                                        )
                                    }

                                    SushiGoAppetizerType.ONIGIRI -> Unit
                                }
                            }
                        }

                        // Dedicated Onigiri Shape Card (when Onigiri is on the menu)
                        if (activeMenu.hasAppetizer(SushiGoAppetizerType.ONIGIRI)) {
                            val onigiriHeader = if (entry.onigiriPoints > 0) {
                                "${stringResource(R.string.sushigo_card_onigiri)} • ${formatSignedPoints(entry.onigiriPoints)}"
                            } else {
                                "${stringResource(R.string.sushigo_card_onigiri)} • ${stringResource(R.string.sushigo_hint_onigiri)}"
                            }
                            Column(
                                modifier = Modifier.padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SectionHeader(text = onigiriHeader)
                                StepperGroupCard {
                                    CardStepperRow(
                                        label = "○  ${stringResource(R.string.sushigo_onigiri_circle)}",
                                        sublabel = stringResource(R.string.sushigo_hint_onigiri),
                                        count = entry.onigiriCircle,
                                        enabled = canEdit,
                                        onDecrement = { onAdjustCard(SushiGoCardType.ONIGIRI_CIRCLE, -1) },
                                        onIncrement = { onAdjustCard(SushiGoCardType.ONIGIRI_CIRCLE, 1) }
                                    )
                                    HorizontalDivider(color = rowDividerColor)
                                    CardStepperRow(
                                        label = "△  ${stringResource(R.string.sushigo_onigiri_triangle)}",
                                        sublabel = stringResource(R.string.sushigo_hint_onigiri),
                                        count = entry.onigiriTriangle,
                                        enabled = canEdit,
                                        onDecrement = { onAdjustCard(SushiGoCardType.ONIGIRI_TRIANGLE, -1) },
                                        onIncrement = { onAdjustCard(SushiGoCardType.ONIGIRI_TRIANGLE, 1) }
                                    )
                                    HorizontalDivider(color = rowDividerColor)
                                    CardStepperRow(
                                        label = "□  ${stringResource(R.string.sushigo_onigiri_square)}",
                                        sublabel = stringResource(R.string.sushigo_hint_onigiri),
                                        count = entry.onigiriSquare,
                                        enabled = canEdit,
                                        onDecrement = { onAdjustCard(SushiGoCardType.ONIGIRI_SQUARE, -1) },
                                        onIncrement = { onAdjustCard(SushiGoCardType.ONIGIRI_SQUARE, 1) }
                                    )
                                    HorizontalDivider(color = rowDividerColor)
                                    CardStepperRow(
                                        label = "▭  ${stringResource(R.string.sushigo_onigiri_rectangle)}",
                                        sublabel = stringResource(R.string.sushigo_hint_onigiri),
                                        count = entry.onigiriRectangle,
                                        enabled = canEdit,
                                        onDecrement = { onAdjustCard(SushiGoCardType.ONIGIRI_RECTANGLE, -1) },
                                        onIncrement = { onAdjustCard(SushiGoCardType.ONIGIRI_RECTANGLE, 1) }
                                    )
                                }
                            }
                        }
                    }

                    // Section 2: Nigiri (Plain / Wasabi ×3 switch only when Wasabi is on the menu)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(text = stringResource(R.string.sushigo_section_nigiri))
                        val effectiveWasabiMode = activeMenu.hasWasabi && wasabiMode
                        if (activeMenu.hasWasabi) {
                            val plainLabel = stringResource(R.string.sushigo_nigiri_plain).let { base ->
                                if (plainNigiriCount > 0) "$base ($plainNigiriCount)" else base
                            }
                            val wasabiLabel = stringResource(R.string.sushigo_nigiri_wasabi).let { base ->
                                if (wasabiNigiriCount > 0) "$base ($wasabiNigiriCount)" else base
                            }
                            PillSegmentedControl(
                                options = listOf(
                                    false to plainLabel,
                                    true to wasabiLabel
                                ),
                                selected = effectiveWasabiMode,
                                onSelect = { wasabiMode = it }
                            )
                        }

                        val eggType = if (effectiveWasabiMode) SushiGoCardType.WASABI_EGG else SushiGoCardType.EGG_NIGIRI
                        val salmonType = if (effectiveWasabiMode) SushiGoCardType.WASABI_SALMON else SushiGoCardType.SALMON_NIGIRI
                        val squidType = if (effectiveWasabiMode) SushiGoCardType.WASABI_SQUID else SushiGoCardType.SQUID_NIGIRI
                        val eggCount = entry.countOf(eggType)
                        val salmonCount = entry.countOf(salmonType)
                        val squidCount = entry.countOf(squidType)
                        val eggPts = if (effectiveWasabiMode) 3 else 1
                        val salmonPts = if (effectiveWasabiMode) 6 else 2
                        val squidPts = if (effectiveWasabiMode) 9 else 3

                        StepperGroupCard(accentSecondary = effectiveWasabiMode) {
                            CardStepperRow(
                                label = stringResource(R.string.sushigo_card_egg),
                                sublabel = nigiriSublabel(eggCount, eggPts),
                                highlightSublabel = eggCount > 0,
                                count = eggCount,
                                enabled = canEdit,
                                useSecondaryAccent = effectiveWasabiMode,
                                onDecrement = { onAdjustCard(eggType, -1) },
                                onIncrement = { onAdjustCard(eggType, 1) }
                            )
                            HorizontalDivider(color = rowDividerColor)
                            CardStepperRow(
                                label = stringResource(R.string.sushigo_card_salmon),
                                sublabel = nigiriSublabel(salmonCount, salmonPts),
                                highlightSublabel = salmonCount > 0,
                                count = salmonCount,
                                enabled = canEdit,
                                useSecondaryAccent = effectiveWasabiMode,
                                onDecrement = { onAdjustCard(salmonType, -1) },
                                onIncrement = { onAdjustCard(salmonType, 1) }
                            )
                            HorizontalDivider(color = rowDividerColor)
                            CardStepperRow(
                                label = stringResource(R.string.sushigo_card_squid),
                                sublabel = nigiriSublabel(squidCount, squidPts),
                                highlightSublabel = squidCount > 0,
                                count = squidCount,
                                enabled = canEdit,
                                useSecondaryAccent = effectiveWasabiMode,
                                onDecrement = { onAdjustCard(squidType, -1) },
                                onIncrement = { onAdjustCard(squidType, 1) }
                            )
                        }
                    }

                    // Section 3: Party Scoring Specials (only shown when Soy Sauce / Tea / Takeout Box active)
                    if (activeMenu.hasScoringSpecials || activeMenu.hasSpecialOrder) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionHeader(text = stringResource(R.string.sushigo_section_specials))
                            if (activeMenu.hasScoringSpecials) {
                                StepperGroupCard {
                                    var needDivider = false
                                    if (activeMenu.hasSoySauce) {
                                        CardStepperRow(
                                            label = stringResource(R.string.sushigo_soy_sauce_row),
                                            sublabel = if (entry.soySaucePoints > 0) {
                                                formatSignedPoints(entry.soySaucePoints)
                                            } else {
                                                stringResource(R.string.sushigo_hint_soy_sauce)
                                            },
                                            highlightSublabel = entry.soySaucePoints > 0,
                                            count = entry.soySauce,
                                            enabled = canEdit,
                                            onDecrement = { onAdjustCard(SushiGoCardType.SOY_SAUCE, -1) },
                                            onIncrement = { onAdjustCard(SushiGoCardType.SOY_SAUCE, 1) }
                                        )
                                        needDivider = true
                                    }
                                    if (activeMenu.hasTea) {
                                        if (needDivider) HorizontalDivider(color = rowDividerColor)
                                        CardStepperRow(
                                            label = stringResource(R.string.sushigo_card_tea),
                                            sublabel = if (entry.teaPoints > 0) {
                                                formatSignedPoints(entry.teaPoints)
                                            } else {
                                                stringResource(R.string.sushigo_hint_tea)
                                            },
                                            highlightSublabel = entry.teaPoints > 0,
                                            count = entry.tea,
                                            enabled = canEdit,
                                            onDecrement = { onAdjustCard(SushiGoCardType.TEA, -1) },
                                            onIncrement = { onAdjustCard(SushiGoCardType.TEA, 1) }
                                        )
                                        HorizontalDivider(color = rowDividerColor)
                                        CardStepperRow(
                                            label = stringResource(R.string.sushigo_tea_color_set),
                                            sublabel = if (entry.tea > 0 && entry.teaColorSet > 0) {
                                                "${entry.tea} × ${entry.teaColorSet} = ${formatSignedPoints(entry.teaPoints)}"
                                            } else {
                                                stringResource(R.string.sushigo_hint_tea_set)
                                            },
                                            highlightSublabel = entry.teaPoints > 0,
                                            errorSublabel = entry.tea > 0 && entry.teaColorSet == 0,
                                            count = entry.teaColorSet,
                                            enabled = canEdit && entry.tea > 0,
                                            onDecrement = { onAdjustCard(SushiGoCardType.TEA_COLOR_SET, -1) },
                                            onIncrement = { onAdjustCard(SushiGoCardType.TEA_COLOR_SET, 1) }
                                        )
                                        needDivider = true
                                    }
                                    if (activeMenu.hasTakeoutBox) {
                                        if (needDivider) HorizontalDivider(color = rowDividerColor)
                                        CardStepperRow(
                                            label = stringResource(R.string.sushigo_takeout_box_row),
                                            sublabel = if (entry.takeoutBoxPoints > 0) {
                                                formatSignedPoints(entry.takeoutBoxPoints)
                                            } else {
                                                stringResource(R.string.sushigo_hint_takeout_box)
                                            },
                                            highlightSublabel = entry.takeoutBoxPoints > 0,
                                            count = entry.takeoutBoxCards,
                                            enabled = canEdit,
                                            onDecrement = { onAdjustCard(SushiGoCardType.TAKEOUT_BOX_CARDS, -1) },
                                            onIncrement = { onAdjustCard(SushiGoCardType.TAKEOUT_BOX_CARDS, 1) }
                                        )
                                    }
                                }
                            }
                            if (activeMenu.hasSpecialOrder) {
                                Text(
                                    text = stringResource(R.string.sushigo_special_order_tip),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Section 4: Dessert (Kept All Game)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader(text = stringResource(R.string.sushigo_section_dessert))
                        when (match.activeDessert) {
                            SushiGoDessertType.PUDDING -> {
                                val puddingSublabel = buildString {
                                    append(stringResource(R.string.sushigo_pudding_total_hint, totalPuddings))
                                    if (isFinalRound && appliedDessertBonus != 0) {
                                        append(" • ")
                                        append(formatSignedPoints(appliedDessertBonus))
                                    }
                                }
                                StepperGroupCard {
                                    CardStepperRow(
                                        label = stringResource(R.string.sushigo_card_pudding),
                                        sublabel = puddingSublabel,
                                        highlightSublabel = isFinalRound && appliedDessertBonus > 0,
                                        errorSublabel = isFinalRound && appliedDessertBonus < 0,
                                        count = entry.puddings,
                                        enabled = canEdit,
                                        onDecrement = { onAdjustCard(SushiGoCardType.PUDDING, -1) },
                                        onIncrement = { onAdjustCard(SushiGoCardType.PUDDING, 1) }
                                    )
                                }
                            }

                            SushiGoDessertType.GREEN_TEA_ICE_CREAM -> {
                                val iceCreamSublabel = buildString {
                                    append(stringResource(R.string.sushigo_pudding_total_hint, totalIceCream))
                                    append(" • ")
                                    if (isFinalRound && appliedDessertBonus > 0) {
                                        append(formatSignedPoints(appliedDessertBonus))
                                    } else {
                                        append(stringResource(R.string.sushigo_hint_ice_cream))
                                    }
                                }
                                StepperGroupCard {
                                    CardStepperRow(
                                        label = stringResource(R.string.sushigo_card_ice_cream),
                                        sublabel = iceCreamSublabel,
                                        highlightSublabel = isFinalRound && appliedDessertBonus > 0,
                                        count = entry.greenTeaIceCream,
                                        enabled = canEdit,
                                        onDecrement = { onAdjustCard(SushiGoCardType.GREEN_TEA_ICE_CREAM, -1) },
                                        onIncrement = { onAdjustCard(SushiGoCardType.GREEN_TEA_ICE_CREAM, 1) }
                                    )
                                }
                            }

                            SushiGoDessertType.FRUIT -> {
                                val (totalW, totalP, totalO) = totalFruitTriple
                                val wPts = SushiGoScoring.fruitTypePoints(totalW)
                                val pPts = SushiGoScoring.fruitTypePoints(totalP)
                                val oPts = SushiGoScoring.fruitTypePoints(totalO)
                                StepperGroupCard {
                                    CardStepperRow(
                                        label = stringResource(R.string.sushigo_fruit_watermelon),
                                        sublabel = fruitSublabel(totalW, wPts, isFinalRound),
                                        highlightSublabel = isFinalRound && wPts > 0,
                                        errorSublabel = isFinalRound && wPts < 0,
                                        count = entry.fruitWatermelon,
                                        enabled = canEdit,
                                        onDecrement = { onAdjustCard(SushiGoCardType.FRUIT_WATERMELON, -1) },
                                        onIncrement = { onAdjustCard(SushiGoCardType.FRUIT_WATERMELON, 1) }
                                    )
                                    HorizontalDivider(color = rowDividerColor)
                                    CardStepperRow(
                                        label = stringResource(R.string.sushigo_fruit_pineapple),
                                        sublabel = fruitSublabel(totalP, pPts, isFinalRound),
                                        highlightSublabel = isFinalRound && pPts > 0,
                                        errorSublabel = isFinalRound && pPts < 0,
                                        count = entry.fruitPineapple,
                                        enabled = canEdit,
                                        onDecrement = { onAdjustCard(SushiGoCardType.FRUIT_PINEAPPLE, -1) },
                                        onIncrement = { onAdjustCard(SushiGoCardType.FRUIT_PINEAPPLE, 1) }
                                    )
                                    HorizontalDivider(color = rowDividerColor)
                                    CardStepperRow(
                                        label = stringResource(R.string.sushigo_fruit_orange),
                                        sublabel = fruitSublabel(totalO, oPts, isFinalRound),
                                        highlightSublabel = isFinalRound && oPts > 0,
                                        errorSublabel = isFinalRound && oPts < 0,
                                        count = entry.fruitOrange,
                                        enabled = canEdit,
                                        onDecrement = { onAdjustCard(SushiGoCardType.FRUIT_ORANGE, -1) },
                                        onIncrement = { onAdjustCard(SushiGoCardType.FRUIT_ORANGE, 1) }
                                    )
                                }
                            }
                        }
                    }

                    // Dedicated Footer Action Bar (never shifts any stepper buttons above)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canEdit) {
                            OutlinedPillButton(
                                text = stringResource(R.string.sushigo_clear_round),
                                icon = Icons.Rounded.DeleteSweep,
                                enabled = !entry.isEmpty,
                                onClick = onClearRound,
                                height = 36.dp,
                                horizontalPadding = 12.dp
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            shape = CircleShape,
                            color = if (roundScore > 0) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.sushigo_round_pts_label,
                                    formatSignedPoints(roundScore)
                                ),
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = if (roundScore > 0) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UramakiRaceRow(
    entry: SushiGoRoundEntry,
    enabled: Boolean,
    onTogglePlace: (SushiGoCardType, Boolean) -> Unit
) {
    val active = entry.uramakiPoints > 0
    val rowTint = if (active) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
    } else {
        Color.Transparent
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowTint)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.sushigo_card_uramaki),
                style = MaterialTheme.typography.titleSmallEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (active) {
                    formatSignedPoints(entry.uramakiPoints)
                } else {
                    stringResource(R.string.sushigo_hint_uramaki)
                },
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = if (active) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                softWrap = false
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SelectablePillChip(
                label = stringResource(R.string.sushigo_uramaki_1st),
                selected = entry.uramaki1st > 0,
                onClick = {
                    if (enabled) onTogglePlace(SushiGoCardType.URAMAKI_1ST, entry.uramaki1st > 0)
                }
            )
            SelectablePillChip(
                label = stringResource(R.string.sushigo_uramaki_2nd),
                selected = entry.uramaki2nd > 0,
                onClick = {
                    if (enabled) onTogglePlace(SushiGoCardType.URAMAKI_2ND, entry.uramaki2nd > 0)
                }
            )
            SelectablePillChip(
                label = stringResource(R.string.sushigo_uramaki_3rd),
                selected = entry.uramaki3rd > 0,
                onClick = {
                    if (enabled) onTogglePlace(SushiGoCardType.URAMAKI_3RD, entry.uramaki3rd > 0)
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollapsedEntryChips(
    match: SushiGoMatch,
    entry: SushiGoRoundEntry,
    rollBonus: Int,
    edamameBonus: Int,
    totalPuddings: Int,
    totalIceCream: Int,
    totalFruitIcons: Int
) {
    val chips = buildList {
        when (match.activeRoll) {
            SushiGoRollType.MAKI -> {
                if (entry.makiIcons > 0) {
                    val bonusSuffix = if (rollBonus > 0) " (${formatSignedPoints(rollBonus)})" else ""
                    add("${stringResource(R.string.sushigo_maki_strip_label)} ${entry.makiIcons}$bonusSuffix")
                }
            }

            SushiGoRollType.TEMAKI -> {
                if (entry.temaki > 0 || rollBonus != 0) {
                    val bonusSuffix = if (rollBonus != 0) " (${formatSignedPoints(rollBonus)})" else ""
                    add("${stringResource(R.string.sushigo_card_temaki)} ×${entry.temaki}$bonusSuffix")
                }
            }

            SushiGoRollType.URAMAKI -> {
                if (entry.uramakiPoints > 0) {
                    add("${stringResource(R.string.sushigo_card_uramaki)} ${formatSignedPoints(entry.uramakiPoints)}")
                }
            }
        }
        if (entry.tempura > 0) {
            add("${stringResource(R.string.sushigo_card_tempura)} ×${entry.tempura} (${formatSignedPoints(entry.tempuraPoints)})")
        }
        if (entry.sashimi > 0) {
            add("${stringResource(R.string.sushigo_card_sashimi)} ×${entry.sashimi} (${formatSignedPoints(entry.sashimiPoints)})")
        }
        if (entry.dumplings > 0) {
            add("${stringResource(R.string.sushigo_card_dumplings)} ×${entry.dumplings} (${formatSignedPoints(entry.dumplingPoints)})")
        }
        if (entry.eel > 0) {
            add("${stringResource(R.string.sushigo_card_eel)} ×${entry.eel} (${formatSignedPoints(entry.eelPoints)})")
        }
        if (entry.tofu > 0) {
            add("${stringResource(R.string.sushigo_card_tofu)} ×${entry.tofu} (${formatSignedPoints(entry.tofuPoints)})")
        }
        if (entry.misoSoup > 0) {
            add("${stringResource(R.string.sushigo_card_miso_soup)} ×${entry.misoSoup} (${formatSignedPoints(entry.misoSoupPoints)})")
        }
        if (entry.onigiriCount > 0) {
            add("${stringResource(R.string.sushigo_card_onigiri)} ×${entry.onigiriCount} (${formatSignedPoints(entry.onigiriPoints)})")
        }
        if (entry.edamame > 0) {
            add("${stringResource(R.string.sushigo_card_edamame)} ×${entry.edamame} (${formatSignedPoints(edamameBonus)})")
        }
        if (entry.nigiriPoints > 0) {
            add("${stringResource(R.string.sushigo_section_nigiri)} ${formatSignedPoints(entry.nigiriPoints)}")
        }
        if (entry.soySauce > 0) {
            add("${stringResource(R.string.sushigo_card_soy_sauce)} ×${entry.soySauce} (${formatSignedPoints(entry.soySaucePoints)})")
        }
        if (entry.tea > 0) {
            add("${stringResource(R.string.sushigo_card_tea)} ×${entry.tea} (${formatSignedPoints(entry.teaPoints)})")
        }
        if (entry.takeoutBoxCards > 0) {
            add("${stringResource(R.string.sushigo_card_takeout_box)} ×${entry.takeoutBoxCards} (${formatSignedPoints(entry.takeoutBoxPoints)})")
        }
        when (match.activeDessert) {
            SushiGoDessertType.PUDDING -> {
                if (totalPuddings > 0) add(stringResource(R.string.sushigo_pudding_chip, totalPuddings))
            }

            SushiGoDessertType.GREEN_TEA_ICE_CREAM -> {
                if (totalIceCream > 0) add(stringResource(R.string.sushigo_ice_cream_chip, totalIceCream))
            }

            SushiGoDessertType.FRUIT -> {
                if (totalFruitIcons > 0) add(stringResource(R.string.sushigo_fruit_chip, totalFruitIcons))
            }
        }
    }
    if (chips.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        chips.forEach { label ->
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun fruitSublabel(totalIcons: Int, points: Int, isFinalRound: Boolean): String = buildString {
    append(stringResource(R.string.sushigo_pudding_total_hint, totalIcons))
    if (isFinalRound) {
        append(" • ")
        append(formatSignedPoints(points))
    }
}

@Composable
private fun presetLabel(preset: SushiGoPartyPreset): String = when (preset) {
    SushiGoPartyPreset.MY_FIRST_MEAL -> stringResource(R.string.sushigo_preset_my_first_meal)
    SushiGoPartyPreset.CLASSIC_SUSHI_GO -> stringResource(R.string.sushigo_preset_classic)
    SushiGoPartyPreset.PARTY_SAMPLER -> stringResource(R.string.sushigo_preset_party_sampler)
    SushiGoPartyPreset.MASTER_MENU -> stringResource(R.string.sushigo_preset_master_menu)
    SushiGoPartyPreset.POINTS_PLATTER -> stringResource(R.string.sushigo_preset_points_platter)
    SushiGoPartyPreset.CUTTHROAT_COMBO -> stringResource(R.string.sushigo_preset_cutthroat_combo)
    SushiGoPartyPreset.BIG_BANQUET -> stringResource(R.string.sushigo_preset_big_banquet)
    SushiGoPartyPreset.DINNER_FOR_TWO -> stringResource(R.string.sushigo_preset_dinner_for_two)
}

@Composable
private fun rollLabel(roll: SushiGoRollType): String = when (roll) {
    SushiGoRollType.MAKI -> stringResource(R.string.sushigo_card_maki_name)
    SushiGoRollType.TEMAKI -> stringResource(R.string.sushigo_card_temaki)
    SushiGoRollType.URAMAKI -> stringResource(R.string.sushigo_card_uramaki)
}

@Composable
private fun appetizerLabel(app: SushiGoAppetizerType): String = when (app) {
    SushiGoAppetizerType.TEMPURA -> stringResource(R.string.sushigo_card_tempura)
    SushiGoAppetizerType.SASHIMI -> stringResource(R.string.sushigo_card_sashimi)
    SushiGoAppetizerType.DUMPLING -> stringResource(R.string.sushigo_card_dumplings)
    SushiGoAppetizerType.EEL -> stringResource(R.string.sushigo_card_eel)
    SushiGoAppetizerType.TOFU -> stringResource(R.string.sushigo_card_tofu)
    SushiGoAppetizerType.ONIGIRI -> stringResource(R.string.sushigo_card_onigiri)
    SushiGoAppetizerType.EDAMAME -> stringResource(R.string.sushigo_card_edamame)
    SushiGoAppetizerType.MISO_SOUP -> stringResource(R.string.sushigo_card_miso_soup)
}

@Composable
private fun specialLabel(special: SushiGoSpecialType): String = when (special) {
    SushiGoSpecialType.WASABI -> stringResource(R.string.sushigo_card_wasabi)
    SushiGoSpecialType.CHOPSTICKS -> stringResource(R.string.sushigo_card_chopsticks)
    SushiGoSpecialType.SOY_SAUCE -> stringResource(R.string.sushigo_card_soy_sauce)
    SushiGoSpecialType.TEA -> stringResource(R.string.sushigo_card_tea)
    SushiGoSpecialType.MENU -> stringResource(R.string.sushigo_card_menu)
    SushiGoSpecialType.SPOON -> stringResource(R.string.sushigo_card_spoon)
    SushiGoSpecialType.SPECIAL_ORDER -> stringResource(R.string.sushigo_card_special_order)
    SushiGoSpecialType.TAKEOUT_BOX -> stringResource(R.string.sushigo_card_takeout_box)
}

@Composable
private fun dessertLabel(dessert: SushiGoDessertType): String = when (dessert) {
    SushiGoDessertType.PUDDING -> stringResource(R.string.sushigo_card_pudding)
    SushiGoDessertType.GREEN_TEA_ICE_CREAM -> stringResource(R.string.sushigo_card_ice_cream)
    SushiGoDessertType.FRUIT -> stringResource(R.string.sushigo_card_fruit)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMediumEmphasized,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun nigiriSublabel(count: Int, pointsPerCard: Int): String {
    val totalPts = count * pointsPerCard
    return when {
        totalPts > 0 -> formatSignedPoints(totalPts)
        pointsPerCard == 1 -> stringResource(R.string.sushigo_hint_pts, pointsPerCard)
        else -> stringResource(R.string.sushigo_hint_pts_plural, pointsPerCard)
    }
}

@Composable
private fun StepperGroupCard(
    modifier: Modifier = Modifier,
    accentSecondary: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (accentSecondary) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CardStepperRow(
    label: String,
    sublabel: String,
    count: Int,
    enabled: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    highlightSublabel: Boolean = false,
    errorSublabel: Boolean = false,
    useSecondaryAccent: Boolean = false
) {
    val active = count > 0
    val rowTint = when {
        !active -> Color.Transparent
        useSecondaryAccent -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
    }
    val subColor = when {
        errorSublabel -> MaterialTheme.colorScheme.error
        highlightSublabel -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val countColor = when {
        !active -> MaterialTheme.colorScheme.onSurfaceVariant
        useSecondaryAccent -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowTint)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmallEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StepperMiniButton(
                icon = Icons.Rounded.Remove,
                enabled = enabled && count > 0,
                onClick = onDecrement
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = countColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 26.dp)
            )
            StepperMiniButton(
                icon = Icons.Rounded.Add,
                enabled = enabled,
                onClick = onIncrement
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StepperMiniButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    sizeDp: Int = 32
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(sizeDp.dp),
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
    }
}

private fun formatSignedPoints(points: Int): String =
    if (points > 0) "+$points" else points.toString()
