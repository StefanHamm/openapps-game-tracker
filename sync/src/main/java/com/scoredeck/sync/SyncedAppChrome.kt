package com.scoredeck.sync

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.game.GameTrackerPlugin

/**
 * Resolved top-bar branding for a [SyncedScoreDeckActivity] (both the All-in-One Hub and
 * standalone per-game apps).
 *
 * Keeping this resolution in `:sync` guarantees that both the Hub (when a game is open) and
 * every standalone single-game app display the exact same game name, icon artwork, and clean
 * subtitle-free header.
 */
data class ResolvedAppChrome(
    val hasActivePlugin: Boolean,
    @StringRes val titleRes: Int?,
    @StringRes val subtitleRes: Int?,
    @DrawableRes val iconDrawableRes: Int?
)

object SyncedAppChrome {

    fun resolveCurrentPlugin(
        plugins: List<GameTrackerPlugin>,
        selectedGameId: String?,
        showHubGamePicker: Boolean
    ): GameTrackerPlugin? = when {
        selectedGameId != null -> plugins.firstOrNull { it.descriptor.id == selectedGameId }
        !showHubGamePicker -> plugins.firstOrNull()
        else -> null
    }

    fun resolve(
        activeDescriptor: GameDescriptor?,
        @StringRes fallbackTitleRes: Int?,
        @StringRes fallbackSubtitleRes: Int?,
        @DrawableRes fallbackBrandIconRes: Int?
    ): ResolvedAppChrome {
        if (activeDescriptor != null) {
            return ResolvedAppChrome(
                hasActivePlugin = true,
                titleRes = activeDescriptor.titleRes,
                subtitleRes = null,
                iconDrawableRes = activeDescriptor.iconDrawableRes
                    ?: activeDescriptor.launcherForegroundRes
                    ?: fallbackBrandIconRes
            )
        }
        return ResolvedAppChrome(
            hasActivePlugin = false,
            titleRes = fallbackTitleRes,
            subtitleRes = fallbackSubtitleRes,
            iconDrawableRes = fallbackBrandIconRes
        )
    }

    fun resolve(
        activePlugin: GameTrackerPlugin?,
        @StringRes fallbackTitleRes: Int?,
        @StringRes fallbackSubtitleRes: Int?,
        @DrawableRes fallbackBrandIconRes: Int?
    ): ResolvedAppChrome = resolve(
        activeDescriptor = activePlugin?.descriptor,
        fallbackTitleRes = fallbackTitleRes,
        fallbackSubtitleRes = fallbackSubtitleRes,
        fallbackBrandIconRes = fallbackBrandIconRes
    )
}
