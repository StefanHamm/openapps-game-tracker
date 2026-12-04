package com.scoredeck.hub

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.core.ui.components.GameAppIcon
import com.scoredeck.core.ui.components.MetaPillBadge

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun HubGamePickerScreen(
    plugins: List<GameTrackerPlugin>,
    onSelectPlugin: (GameTrackerPlugin) -> Unit,
    activeGameRounds: Map<String, Int?> = emptyMap()
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.hub_library_title),
                style = MaterialTheme.typography.headlineMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Installed Game Trackers
        items(plugins, key = { it.descriptor.id }) { plugin ->
            val descriptor = plugin.descriptor
            Surface(
                onClick = { onSelectPlugin(plugin) },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val launcherBackgroundRes = descriptor.launcherBackgroundRes
                    val launcherForegroundRes = descriptor.launcherForegroundRes
                    val iconDrawableRes = descriptor.iconDrawableRes
                    if (launcherBackgroundRes != null && launcherForegroundRes != null) {
                        GameAppIcon(
                            backgroundRes = launcherBackgroundRes,
                            foregroundRes = launcherForegroundRes,
                            contentDescription = stringResource(descriptor.titleRes),
                            modifier = Modifier.size(48.dp)
                        )
                    } else if (iconDrawableRes != null) {
                        Image(
                            painter = painterResource(iconDrawableRes),
                            contentDescription = null,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(descriptor.accentColorHex)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = descriptor.icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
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
                            if (descriptor.id in activeGameRounds) {
                                val round = activeGameRounds[descriptor.id]
                                val liveText = if (round != null) {
                                    "${stringResource(com.scoredeck.core.R.string.nav_live_game)} • R$round"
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
                            MetaPillBadge(text = "v${descriptor.version}")
                            descriptor.defaultTargetScore?.let { target ->
                                MetaPillBadge(
                                    text = stringResource(
                                        com.scoredeck.core.R.string.game_target_badge,
                                        target
                                    )
                                )
                            }
                            descriptor.maxPlayers?.let { maxPlayers ->
                                MetaPillBadge(
                                    text = stringResource(
                                        com.scoredeck.core.R.string.game_max_players_badge,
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
    }
}
