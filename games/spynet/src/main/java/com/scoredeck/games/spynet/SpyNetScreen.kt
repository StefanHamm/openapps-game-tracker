package com.scoredeck.games.spynet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.ui.components.LiveStatsChip
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.ScoreGuardDialog
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpyNetScreen(
    match: SpyNetMatch?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup, String?) -> Unit,
    onAddMission: (String, Int, Boolean) -> Unit,
    onRemoveMission: (String, String) -> Unit,
    onToggleCondition: (String, String) -> Unit,
    onAddFunding: (String, Int) -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)?,
    onOpenLocalSync: () -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?
) {
    if (match == null) {
        SpyNetSetup(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
        return
    }

    val canEdit = syncState.canEditScores
    val ranked = match.rankedSides()
    val winningSideIds = match.winningSides().map { it.id }.toSet()
    var showEndConfirm by remember { mutableStateOf(false) }
    var showMissingSave by remember { mutableStateOf(false) }
    var conditionalPlayers by remember { mutableStateOf(setOf<String>()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (syncState.isHost || syncState.isGuest) {
            item {
                val text = when {
                    syncState.isHost -> stringResource(CoreR.string.sync_banner_hosting, syncState.connectedPeers.size)
                    syncState.isGuestViewOnly -> stringResource(CoreR.string.sync_banner_view_only, syncState.hostName.orEmpty())
                    else -> stringResource(CoreR.string.sync_banner_collab, syncState.hostName.orEmpty())
                }
                Surface(
                    onClick = onOpenLocalSync,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (syncState.isGuestViewOnly) Icons.Rounded.Visibility else Icons.Rounded.WifiTethering,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.spynet_game_title),
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = match.groupName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (onOpenLiveStats != null) {
                            LiveStatsChip(onClick = onOpenLiveStats)
                        }
                    }

                    MetaPillBadge(
                        text = stringResource(
                            if (match.mode == SpyNetMode.TEAMS) {
                                R.string.spynet_mode_teams
                            } else {
                                R.string.spynet_mode_solo
                            }
                        )
                    )
                    Text(
                        text = stringResource(R.string.spynet_play_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.spynet_standings),
                        style = MaterialTheme.typography.titleMediumEmphasized
                    )
                    ranked.forEachIndexed { index, side ->
                        val winning = side.id in winningSideIds
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MetaPillBadge(text = "#${index + 1}")
                            Spacer(modifier = Modifier.width(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                side.playerIds.forEach { playerId ->
                                    val player = match.player(playerId) ?: return@forEach
                                    PlayerAvatarBadge(
                                        name = player.name,
                                        colorHex = player.colorHex,
                                        size = 28.dp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sideTitle(match, side),
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (winning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.plurals.spynet_funding_count, side.funding, side.funding),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = side.stars.toString(),
                                    style = MaterialTheme.typography.headlineSmallEmphasized,
                                    color = if (winning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.plurals.spynet_star_count, side.stars, side.stars),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    when {
                        match.decidedByFunding() -> {
                            Text(
                                text = stringResource(R.string.spynet_funding_decides),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        match.isSharedLead() -> {
                            Text(
                                text = stringResource(R.string.spynet_shared_lead),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }

        items(match.players, key = { it.id }) { player ->
            val personal = player.countingStars()
            val pending = player.pendingStars()
            val partner = match.players.firstOrNull { it.teamId != null && it.teamId == player.teamId && it.id != player.id }
            val teamStars = match.sideOf(player.id)?.stars ?: personal
            val markingCondition = player.id in conditionalPlayers
            val fundingFull = match.fundingInPlay >= SpyNetRules.FUNDING_CARDS
            val winning = match.winningPlayerIds().contains(player.id)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    if (winning) 1.5.dp else 1.dp,
                    if (winning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerAvatarBadge(name = player.name, colorHex = player.colorHex)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = player.name,
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (partner != null) {
                                Text(
                                    text = stringResource(R.string.spynet_with_partner, partner.name),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (match.mode == SpyNetMode.TEAMS) {
                                Text(
                                    text = stringResource(R.string.spynet_team_total, teamStars),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (pending > 0) {
                                Text(
                                    text = stringResource(R.plurals.spynet_pending_stars, pending, pending),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = personal.toString(),
                                style = MaterialTheme.typography.displaySmallEmphasized
                            )
                            Text(
                                text = stringResource(R.plurals.spynet_star_count, personal, personal),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (player.missions.isEmpty()) {
                        Text(
                            text = stringResource(R.string.spynet_no_missions),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            player.missions.forEach { mission ->
                                MissionChip(
                                    mission = mission,
                                    canEdit = canEdit,
                                    onToggle = { onToggleCondition(player.id, mission.id) },
                                    onRemove = { onRemoveMission(player.id, mission.id) }
                                )
                            }
                        }
                    }

                    if (canEdit) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SelectablePillChip(
                                label = stringResource(R.string.spynet_condition),
                                selected = markingCondition,
                                onClick = {
                                    conditionalPlayers = if (markingCondition) {
                                        conditionalPlayers - player.id
                                    } else {
                                        conditionalPlayers + player.id
                                    }
                                }
                            )
                            (SpyNetRules.MIN_STARS..SpyNetRules.MAX_STARS).forEach { stars ->
                                TonalPillButton(
                                    text = stringResource(R.string.spynet_add_star, stars),
                                    onClick = {
                                        onAddMission(player.id, stars, markingCondition)
                                        if (markingCondition) {
                                            conditionalPlayers = conditionalPlayers - player.id
                                        }
                                    },
                                    enabled = player.missions.size < SpyNetRules.MAX_MISSIONS,
                                    height = 38.dp,
                                    horizontalPadding = 12.dp
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (canEdit) {
                            OutlinedPillButton(
                                text = "−",
                                onClick = { onAddFunding(player.id, -1) },
                                enabled = player.funding > 0,
                                height = 38.dp,
                                horizontalPadding = 16.dp
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.plurals.spynet_funding_count, player.funding, player.funding),
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(
                                    if (fundingFull) R.string.spynet_funding_cap else R.string.spynet_funding_help
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        if (canEdit) {
                            TonalPillButton(
                                text = "+",
                                onClick = { onAddFunding(player.id, 1) },
                                enabled = !fundingFull,
                                height = 38.dp,
                                horizontalPadding = 16.dp
                            )
                        }
                    }
                }
            }
        }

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

    if (showEndConfirm) {
        val canSave = match.hasAnyRecordedProgress()
        AlertDialog(
            onDismissRequest = { showEndConfirm = false },
            title = { Text(stringResource(CoreR.string.game_end_confirm_title)) },
            text = { Text(stringResource(CoreR.string.game_end_confirm_body)) },
            confirmButton = {
                if (canSave) {
                    PrimaryPillButton(
                        text = stringResource(CoreR.string.game_save_and_end),
                        onClick = {
                            showEndConfirm = false
                            if (match.playersMissingEntry().isNotEmpty()) {
                                showMissingSave = true
                            } else {
                                onSaveAndEndMatch()
                            }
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
                    if (canSave) {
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

    if (showMissingSave) {
        val names = match.playersMissingEntry().joinToString(", ") { it.name }
        ScoreGuardDialog(
            title = stringResource(CoreR.string.game_incomplete_save_title),
            body = stringResource(CoreR.string.game_incomplete_save_body, names),
            confirmLabel = stringResource(CoreR.string.game_incomplete_save_confirm),
            onConfirm = {
                showMissingSave = false
                onSaveAndEndMatch()
            },
            onDismiss = { showMissingSave = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpyNetSetup(
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup, String?) -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
    LaunchedEffect(groups) {
        if (groups.none { it.id == selectedGroupId }) {
            selectedGroupId = groups.firstOrNull()?.id
        }
    }
    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }
    val players = selectedGroup?.players.orEmpty()
    val rosterKey = players.joinToString { it.id }
    var partnerId by remember(rosterKey) { mutableStateOf(players.getOrNull(1)?.id) }
    val playerCount = players.size
    val validRoster = playerCount in SpyNetRules.MIN_PLAYERS..SpyNetRules.MAX_PLAYERS
    val teams = playerCount == SpyNetRules.TEAM_PLAYERS
    val anchor = players.firstOrNull()
    val others = if (teams && anchor != null) players.filter { it.id != anchor.id } else emptyList()
    val opposing = if (teams) players.filter { it.id != anchor?.id && it.id != partnerId } else emptyList()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (onSwitchGame != null) {
            item {
                OutlinedPillButton(
                    text = stringResource(R.string.spynet_all_games),
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onClick = onSwitchGame,
                    height = 38.dp
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.spynet_launcher_title),
                        style = MaterialTheme.typography.headlineMediumEmphasized
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.spynet_launcher_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MetaPillBadge(text = stringResource(R.string.spynet_roster))
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.spynet_rules),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(CoreR.string.game_choose_group),
                        style = MaterialTheme.typography.titleMediumEmphasized
                    )
                    if (groups.isEmpty()) {
                        Text(
                            text = stringResource(CoreR.string.game_no_groups_hint),
                            style = MaterialTheme.typography.bodyMedium,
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
                        when {
                            selectedGroup != null && !validRoster -> {
                                Text(
                                    text = stringResource(R.string.spynet_player_count, playerCount),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            teams && anchor != null -> {
                                Text(
                                    text = stringResource(R.string.spynet_teams_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(R.string.spynet_plays_with, anchor.name),
                                    style = MaterialTheme.typography.titleSmallEmphasized
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    others.forEach { candidate ->
                                        SelectablePillChip(
                                            label = candidate.name,
                                            selected = partnerId == candidate.id,
                                            leadingDotColor = Color(candidate.colorHex),
                                            onClick = { partnerId = candidate.id }
                                        )
                                    }
                                }
                                if (opposing.size == 2) {
                                    Text(
                                        text = stringResource(
                                            R.string.spynet_other_team,
                                            opposing[0].name,
                                            opposing[1].name
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            validRoster -> {
                                Text(
                                    text = stringResource(R.string.spynet_solo_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            PrimaryPillButton(
                text = stringResource(CoreR.string.game_start_button),
                icon = Icons.Rounded.PlayArrow,
                enabled = selectedGroup != null && validRoster && (!teams || partnerId != null),
                onClick = {
                    selectedGroup?.let { group ->
                        onStartMatch(group, if (teams) partnerId else null)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun sideTitle(match: SpyNetMatch, side: SpyNetSide): String {
    val names = side.playerIds.mapNotNull { match.player(it)?.name }
    return if (names.size >= 2) {
        stringResource(R.string.spynet_pair, names[0], names[1])
    } else {
        names.firstOrNull().orEmpty()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MissionChip(
    mission: SpyNetMission,
    canEdit: Boolean,
    onToggle: () -> Unit,
    onRemove: () -> Unit
) {
    val label = when {
        mission.conditional && mission.conditionMet -> stringResource(R.string.spynet_mission_met, mission.stars)
        mission.conditional -> stringResource(R.string.spynet_mission_pending, mission.stars)
        else -> stringResource(R.string.spynet_mission_stars, mission.stars)
    }
    val counting = mission.counts
    Row(verticalAlignment = Alignment.CenterVertically) {
        val chipColor = if (counting) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
        val chipContent = if (counting) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        val border = if (counting) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        if (mission.conditional && canEdit) {
            Surface(
                onClick = onToggle,
                shape = CircleShape,
                color = chipColor,
                contentColor = chipContent,
                border = border
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        } else {
            Surface(
                shape = CircleShape,
                color = chipColor,
                contentColor = chipContent,
                border = border
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        if (canEdit) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.spynet_remove_mission),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
