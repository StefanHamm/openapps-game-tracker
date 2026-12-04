package com.scoredeck.hub

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.core.ui.components.GameMark
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.PrimaryPillButton

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HubGamePickerScreen(
    pinnedPlugins: List<GameTrackerPlugin>,
    catalog: List<GameTrackerPlugin>,
    pinnedIds: Set<String>,
    onSelectPlugin: (GameTrackerPlugin) -> Unit,
    onAddPlugin: (GameTrackerPlugin) -> Unit,
    onRemovePlugin: (GameTrackerPlugin) -> Unit,
    activeGameRounds: Map<String, Int?> = emptyMap()
) {
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var pendingRemoveId by rememberSaveable { mutableStateOf<String?>(null) }

    if (pinnedPlugins.isEmpty()) {
        HubEmptyShelf(onAddClick = { showAddSheet = true })
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.hub_library_title),
                            style = MaterialTheme.typography.headlineMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.hub_hold_to_remove),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HubAddButton(
                        onClick = { showAddSheet = true },
                        modifier = Modifier.size(52.dp),
                        iconSize = 28.dp
                    )
                }
            }

            items(pinnedPlugins, key = { it.descriptor.id }) { plugin ->
                HubGameCard(
                    plugin = plugin,
                    activeRound = activeGameRounds[plugin.descriptor.id],
                    isLive = plugin.descriptor.id in activeGameRounds,
                    onClick = { onSelectPlugin(plugin) },
                    onLongClick = { pendingRemoveId = plugin.descriptor.id }
                )
            }
        }
    }

    if (showAddSheet) {
        HubAddGameSheet(
            catalog = catalog,
            pinnedIds = pinnedIds,
            onAdd = onAddPlugin,
            onDismiss = { showAddSheet = false }
        )
    }

    val pendingRemove = catalog.firstOrNull { it.descriptor.id == pendingRemoveId }
    if (pendingRemove != null) {
        HubRemoveGameDialog(
            plugin = pendingRemove,
            onConfirm = {
                onRemovePlugin(pendingRemove)
                pendingRemoveId = null
            },
            onDismiss = { pendingRemoveId = null }
        )
    }
}

@Composable
private fun HubEmptyShelf(onAddClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 96.dp, start = 32.dp, end = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            HubAddButton(
                onClick = onAddClick,
                modifier = Modifier.size(104.dp),
                iconSize = 52.dp
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.hub_add_game),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.hub_add_game_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HubAddButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.hub_add_game),
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun HubGameCard(
    plugin: GameTrackerPlugin,
    activeRound: Int?,
    isLive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val descriptor = plugin.descriptor
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = stringResource(R.string.hub_remove_game)
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HubGameIcon(plugin = plugin, size = 48.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(descriptor.titleRes),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isLive) {
                        val liveText = if (activeRound != null) {
                            "${stringResource(com.scoredeck.core.R.string.nav_live_game)} • R$activeRound"
                        } else {
                            stringResource(com.scoredeck.core.R.string.nav_live_game)
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondary)
                                )
                                Text(
                                    text = liveText,
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    val minPlayers = descriptor.minPlayers
                    val maxPlayers = descriptor.maxPlayers
                    if (minPlayers != null && maxPlayers != null) {
                        MetaPillBadge(
                            text = stringResource(
                                com.scoredeck.core.R.string.game_player_range_badge,
                                minPlayers,
                                maxPlayers
                            )
                        )
                    }
                }
                Text(
                    text = stringResource(descriptor.taglineRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun HubGameIcon(plugin: GameTrackerPlugin, size: Dp) {
    GameMark(
        descriptor = plugin.descriptor,
        contentDescription = stringResource(plugin.descriptor.titleRes),
        modifier = Modifier.size(size)
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HubAddGameSheet(
    catalog: List<GameTrackerPlugin>,
    pinnedIds: Set<String>,
    onAdd: (GameTrackerPlugin) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    val entries = mutableListOf<HubCatalogEntry>()
    for (plugin in catalog) {
        entries += HubCatalogEntry(
            plugin = plugin,
            title = stringResource(plugin.descriptor.titleRes),
            tagline = stringResource(plugin.descriptor.taglineRes),
            added = plugin.descriptor.id in pinnedIds
        )
    }
    val available = entries.filter { !it.added }
    val matches = available.filter { HubShelf.matchesQuery(it.title, it.tagline, query) }
    val queryHitsAddedGame = query.isNotBlank() &&
        matches.isEmpty() &&
        entries.any { it.added && HubShelf.matchesQuery(it.title, it.tagline, query) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.hub_search_title),
                style = MaterialTheme.typography.headlineSmallEmphasized
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.hub_search_placeholder)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { query = "" },
                            shapes = IconButtonDefaults.shapes()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.hub_search_clear)
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = MaterialTheme.shapes.large
            )

            when {
                matches.isNotEmpty() -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (entry in matches) {
                            HubSearchResultRow(
                                plugin = entry.plugin,
                                onAdd = { onAdd(entry.plugin) }
                            )
                        }
                    }
                }
                queryHitsAddedGame -> {
                    Text(
                        text = stringResource(R.string.hub_search_already_added),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                available.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.hub_search_all_added),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    Text(
                        text = stringResource(R.string.hub_search_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HubSearchResultRow(
    plugin: GameTrackerPlugin,
    onAdd: () -> Unit
) {
    val descriptor = plugin.descriptor
    Surface(
        onClick = onAdd,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HubGameIcon(plugin = plugin, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(descriptor.titleRes),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(descriptor.taglineRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.hub_add_game),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private data class HubCatalogEntry(
    val plugin: GameTrackerPlugin,
    val title: String,
    val tagline: String,
    val added: Boolean
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HubRemoveGameDialog(
    plugin: GameTrackerPlugin,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val title = stringResource(plugin.descriptor.titleRes)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.hub_remove_confirm_title, title)) },
        text = { Text(stringResource(R.string.hub_remove_confirm_body)) },
        confirmButton = {
            PrimaryPillButton(
                text = stringResource(R.string.hub_remove_game),
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = Color.White,
                horizontalPadding = 16.dp,
                onClick = onConfirm
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes()
            ) {
                Text(
                    text = stringResource(com.scoredeck.core.R.string.action_cancel),
                    style = MaterialTheme.typography.labelLargeEmphasized
                )
            }
        }
    )
}
