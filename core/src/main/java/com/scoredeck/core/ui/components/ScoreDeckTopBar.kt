package com.scoredeck.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScoreDeckTopBar(
    appTitle: String,
    appSubtitle: String,
    modifier: Modifier = Modifier,
    brandIcon: ImageVector = Icons.Rounded.Style,
    @DrawableRes brandLauncherForegroundRes: Int? = null,
    showCast: Boolean = false,
    isCasting: Boolean = false,
    onCastClick: (() -> Unit)? = null,
    showLocalSync: Boolean = false,
    isLocalSyncActive: Boolean = false,
    localSyncPeerCount: Int = 0,
    onLocalSyncClick: (() -> Unit)? = null
) {
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val castBg by animateColorAsState(
        targetValue = if (isCasting) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = effectsSpec,
        label = "castPillBg"
    )
    val castFg by animateColorAsState(
        targetValue = if (isCasting) {
            MaterialTheme.colorScheme.onSecondary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = effectsSpec,
        label = "castPillFg"
    )
    val syncBg by animateColorAsState(
        targetValue = if (isLocalSyncActive) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = effectsSpec,
        label = "syncPillBg"
    )
    val syncFg by animateColorAsState(
        targetValue = if (isLocalSyncActive) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = effectsSpec,
        label = "syncPillFg"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (brandLauncherForegroundRes != null) {
                GameAppIcon(
                    foregroundRes = brandLauncherForegroundRes,
                    modifier = Modifier.size(40.dp),
                    contentDescription = appTitle
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = brandIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column {
                Text(
                    text = appTitle,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                if (appSubtitle.isNotBlank()) {
                    Text(
                        text = appSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showLocalSync && onLocalSyncClick != null) {
                val syncLabel = when {
                    isLocalSyncActive && localSyncPeerCount > 0 ->
                        "${stringResource(R.string.sync_button_active)} ($localSyncPeerCount)"
                    isLocalSyncActive -> stringResource(R.string.sync_button_active)
                    else -> stringResource(R.string.sync_button)
                }
                Surface(
                    onClick = onLocalSyncClick,
                    shape = CircleShape,
                    color = syncBg,
                    contentColor = syncFg,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isLocalSyncActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    shadowElevation = if (isLocalSyncActive) 4.dp else 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isLocalSyncActive) Icons.Rounded.WifiTethering else Icons.Rounded.Hub,
                            contentDescription = syncLabel,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = syncLabel,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (showCast && onCastClick != null) {
                Surface(
                    onClick = onCastClick,
                    shape = CircleShape,
                    color = castBg,
                    contentColor = castFg,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isCasting) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    shadowElevation = if (isCasting) 4.dp else 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isCasting) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                            contentDescription = stringResource(R.string.cast_button),
                            modifier = Modifier.size(18.dp)
                        )
                        if (!showLocalSync) {
                            Text(
                                text = stringResource(if (isCasting) R.string.cast_active else R.string.cast_button),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}
