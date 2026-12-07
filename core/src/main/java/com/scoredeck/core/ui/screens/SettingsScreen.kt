package com.scoredeck.core.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R
import com.scoredeck.core.model.AppLanguage
import com.scoredeck.core.model.ComponentKind
import com.scoredeck.core.model.ComponentVersion
import com.scoredeck.core.model.CoreSettings
import com.scoredeck.core.model.NAV_BAR_AUTO_HIDE_OPTIONS_SECONDS
import com.scoredeck.core.model.NavBarPosition
import com.scoredeck.core.model.ThemeMode
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.PillSegmentedControl
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    settings: CoreSettings,
    versionLabel: String,
    componentVersions: List<ComponentVersion> = emptyList(),
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleCollapseNavBar: (Boolean) -> Unit,
    onSelectNavBarPosition: (NavBarPosition) -> Unit = {},
    onSelectNavBarAutoHideSeconds: (Int) -> Unit = {},
    onToggleSwipeTabsBetweenScreens: (Boolean) -> Unit = {},
    onToggleSwipeNavBubble: (Boolean) -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onOpenCastSheet: (() -> Unit)? = null,
    onSendFeedback: () -> Unit = {},
    modifier: Modifier = Modifier,
    extraGameplaySettings: (@Composable ColumnScope.() -> Unit)? = null
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Appearance Section
        item {
            SettingsCard(
                title = stringResource(R.string.settings_appearance_section),
                icon = Icons.Rounded.DarkMode
            ) {
                PillSegmentedControl(
                    options = listOf(
                        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                        ThemeMode.LIGHT to stringResource(R.string.theme_light),
                        ThemeMode.DARK to stringResource(R.string.theme_dark)
                    ),
                    selected = settings.themeMode,
                    onSelect = onSelectThemeMode
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_dynamic_color),
                        subtitle = stringResource(R.string.settings_dynamic_color_desc),
                        checked = settings.dynamicColor,
                        onCheckedChange = onToggleDynamicColor
                    )
                }
            }
        }

        // Navigation Section
        item {
            SettingsCard(
                title = stringResource(R.string.settings_navigation_section),
                icon = Icons.Rounded.Swipe
            ) {
                SettingsToggleRow(
                    title = stringResource(R.string.settings_swipe_tabs),
                    subtitle = stringResource(R.string.settings_swipe_tabs_desc),
                    checked = settings.swipeTabsBetweenScreens,
                    onCheckedChange = onToggleSwipeTabsBetweenScreens
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = stringResource(R.string.settings_collapse_nav),
                    subtitle = stringResource(R.string.settings_collapse_nav_desc),
                    checked = settings.collapseNavBarWhenIdle,
                    onCheckedChange = onToggleCollapseNavBar
                )

                AnimatedVisibility(
                    visible = settings.collapseNavBarWhenIdle,
                    enter = expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                        fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                    exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                        fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_nav_position),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        PillSegmentedControl(
                            options = listOf(
                                NavBarPosition.LEFT to stringResource(R.string.nav_position_left),
                                NavBarPosition.CENTER to stringResource(R.string.nav_position_center),
                                NavBarPosition.RIGHT to stringResource(R.string.nav_position_right)
                            ),
                            selected = settings.navBarPosition,
                            onSelect = onSelectNavBarPosition
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = stringResource(R.string.settings_nav_auto_hide_delay),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        PillSegmentedControl(
                            options = NAV_BAR_AUTO_HIDE_OPTIONS_SECONDS.map { seconds ->
                                seconds to stringResource(R.string.settings_nav_auto_hide_seconds, seconds)
                            },
                            selected = settings.navBarAutoHideSeconds,
                            onSelect = onSelectNavBarAutoHideSeconds
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        SettingsToggleRow(
                            title = stringResource(R.string.settings_swipe_nav_bubble),
                            subtitle = stringResource(R.string.settings_swipe_nav_bubble_desc),
                            checked = settings.swipeNavBubble,
                            onCheckedChange = onToggleSwipeNavBubble
                        )
                    }
                }
            }
        }

        // Multi-Language Section
        item {
            SettingsCard(
                title = stringResource(R.string.settings_language_section),
                icon = Icons.Rounded.Language
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        SelectablePillChip(
                            label = stringResource(lang.labelRes),
                            selected = settings.language == lang,
                            onClick = { onSelectLanguage(lang) }
                        )
                    }
                }
            }
        }

        // Gameplay Defaults Section
        item {
            SettingsCard(
                title = stringResource(R.string.settings_gameplay_section),
                icon = Icons.Rounded.Style
            ) {
                SettingsToggleRow(
                    title = stringResource(R.string.settings_keep_screen_on),
                    subtitle = stringResource(R.string.settings_keep_screen_on_desc),
                    checked = settings.keepScreenOn,
                    onCheckedChange = onToggleKeepScreenOn
                )
                if (extraGameplaySettings != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    extraGameplaySettings()
                }
            }
        }

        // Cast Shortcut Section
        if (onOpenCastSheet != null) {
            item {
                SettingsCard(
                    title = stringResource(R.string.settings_cast_section),
                    icon = Icons.Rounded.Cast
                ) {
                    TonalPillButton(
                        text = stringResource(R.string.settings_cast_action),
                        icon = Icons.Rounded.Cast,
                        onClick = onOpenCastSheet,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Feedback Section
        item {
            SettingsCard(
                title = stringResource(R.string.settings_feedback_section),
                icon = Icons.Rounded.Email
            ) {
                Text(
                    text = stringResource(R.string.settings_feedback_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TonalPillButton(
                    text = stringResource(R.string.settings_feedback_action),
                    icon = Icons.Rounded.Email,
                    onClick = onSendFeedback,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // About Section
        item {
            val trackers = componentVersions.filter { it.kind == ComponentKind.TRACKER }
            val modules = componentVersions.filter { it.kind == ComponentKind.MODULE }

            SettingsCard(
                title = stringResource(R.string.settings_about_section),
                icon = Icons.Rounded.Info
            ) {
                Text(
                    text = versionLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (trackers.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = stringResource(R.string.settings_about_trackers),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    trackers.forEach { tracker ->
                        VersionDetailRow(
                            label = tracker.displayName,
                            version = "v${tracker.versionName}"
                        )
                    }
                }

                if (modules.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = stringResource(R.string.settings_about_modules),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    modules.forEach { module ->
                        VersionDetailRow(
                            label = module.displayName,
                            version = "v${module.versionName}"
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            content()
        }
    }
}

@Composable
fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun VersionDetailRow(
    label: String,
    version: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        MetaPillBadge(text = version)
    }
}
