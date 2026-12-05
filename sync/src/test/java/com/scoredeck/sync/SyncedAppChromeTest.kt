package com.scoredeck.sync

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Style
import androidx.compose.runtime.Composable
import com.scoredeck.core.game.GameController
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.sync.LocalSyncUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncedAppChromeTest {

    private val flip7 = fakePlugin(
        id = "flip7",
        titleRes = 101,
        iconDrawableRes = 201,
        launcherForegroundRes = 301
    )

    private val legacyIconGame = fakePlugin(
        id = "legacy",
        titleRes = 102,
        iconDrawableRes = null,
        launcherForegroundRes = 302
    )

    private val noArtworkGame = fakePlugin(
        id = "plain",
        titleRes = 103,
        iconDrawableRes = null,
        launcherForegroundRes = null
    )

    @Test
    fun `standalone app resolves active plugin and matches hub game chrome`() {
        val standalonePlugin = SyncedAppChrome.resolveCurrentPlugin(
            plugins = listOf(flip7),
            selectedGameId = null,
            showHubGamePicker = false
        )
        val hubPlugin = SyncedAppChrome.resolveCurrentPlugin(
            plugins = listOf(flip7, legacyIconGame),
            selectedGameId = "flip7",
            showHubGamePicker = true
        )

        val standaloneChrome = SyncedAppChrome.resolve(
            activePlugin = standalonePlugin,
            fallbackTitleRes = flip7.descriptor.titleRes,
            fallbackSubtitleRes = null,
            fallbackBrandIconRes = null
        )
        val hubGameChrome = SyncedAppChrome.resolve(
            activePlugin = hubPlugin,
            fallbackTitleRes = 900,
            fallbackSubtitleRes = 901,
            fallbackBrandIconRes = 902
        )

        assertEquals(standaloneChrome, hubGameChrome)
        assertTrue(standaloneChrome.hasActivePlugin)
        assertEquals(101, standaloneChrome.titleRes)
        assertNull(standaloneChrome.subtitleRes)
        assertEquals(201, standaloneChrome.iconDrawableRes)
    }

    @Test
    fun `hub overview with no open game uses hub fallback title, subtitle, and icon`() {
        val current = SyncedAppChrome.resolveCurrentPlugin(
            plugins = listOf(flip7, legacyIconGame),
            selectedGameId = null,
            showHubGamePicker = true
        )
        assertNull(current)

        val chrome = SyncedAppChrome.resolve(
            activePlugin = current,
            fallbackTitleRes = 900,
            fallbackSubtitleRes = 901,
            fallbackBrandIconRes = 902
        )

        assertFalse(chrome.hasActivePlugin)
        assertEquals(900, chrome.titleRes)
        assertEquals(901, chrome.subtitleRes)
        assertEquals(902, chrome.iconDrawableRes)
    }

    @Test
    fun `active plugin suppresses subtitle even when fallback subtitle is provided`() {
        val chrome = SyncedAppChrome.resolve(
            activePlugin = flip7,
            fallbackTitleRes = 900,
            fallbackSubtitleRes = 901,
            fallbackBrandIconRes = 902
        )

        assertTrue(chrome.hasActivePlugin)
        assertEquals(101, chrome.titleRes)
        assertNull(chrome.subtitleRes)
    }

    @Test
    fun `icon resolution prefers iconDrawableRes, then launcherForegroundRes, then fallback`() {
        val withModernIcon = SyncedAppChrome.resolve(flip7, 900, 901, 902)
        val withLegacyIcon = SyncedAppChrome.resolve(legacyIconGame, 900, 901, 902)
        val withNoGameIcon = SyncedAppChrome.resolve(noArtworkGame, 900, 901, 902)

        assertEquals(201, withModernIcon.iconDrawableRes)
        assertEquals(302, withLegacyIcon.iconDrawableRes)
        assertEquals(902, withNoGameIcon.iconDrawableRes)
    }

    private fun fakePlugin(
        id: String,
        titleRes: Int,
        iconDrawableRes: Int?,
        launcherForegroundRes: Int?
    ): GameTrackerPlugin = object : GameTrackerPlugin {
        override val descriptor = GameDescriptor(
            id = id,
            titleRes = titleRes,
            taglineRes = 0,
            descriptionRes = 0,
            icon = Icons.Rounded.Style,
            accentColorHex = 0xFF000000,
            version = "0.1.0",
            iconDrawableRes = iconDrawableRes,
            launcherForegroundRes = launcherForegroundRes
        )

        override fun createController(): GameController {
            error("Not used in chrome resolution tests")
        }

        @Composable
        override fun GameContent(
            controller: GameController,
            groups: List<PlayerGroup>,
            syncState: LocalSyncUiState,
            onSendRemoteAction: (String) -> Unit,
            onOpenLocalSync: () -> Unit,
            onGoToGroups: () -> Unit,
            onSwitchGame: (() -> Unit)?,
            onCompleteMatch: (CompletedMatchRecord) -> Unit,
            onOpenLiveStats: (() -> Unit)?,
            onUpdateGroupOrder: (String, List<String>) -> Unit
        ) = Unit
    }
}
