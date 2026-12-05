package com.scoredeck.sync

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.MatchRoundSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupPlayTargetTest {

    private val catalog = listOf("flip7", "wizard", "scrabble")

    private val groupA = PlayerGroup(
        id = "g-a",
        name = "Friday Crew",
        accentColorHex = 0xFF2563EB,
        players = listOf(
            Player(id = "p1", name = "Alex", colorHex = 0xFF2563EB),
            Player(id = "p2", name = "Bea", colorHex = 0xFF10B981)
        )
    )

    private val groupB = PlayerGroup(
        id = "g-b",
        name = "Family",
        accentColorHex = 0xFFEF4444,
        players = listOf(
            Player(id = "p3", name = "Chris", colorHex = 0xFFEF4444),
            Player(id = "p4", name = "Dana", colorHex = 0xFFF59E0B)
        )
    )

    @Test
    fun `open game wins over the last played game`() {
        assertEquals(
            "scrabble",
            GroupPlayTarget.resolve(
                selectedGameId = "scrabble",
                lastPlayedGameId = "wizard",
                pluginIds = catalog
            )
        )
    }

    @Test
    fun `last played game is used when nothing is open`() {
        assertEquals(
            "wizard",
            GroupPlayTarget.resolve(
                selectedGameId = null,
                lastPlayedGameId = "wizard",
                pluginIds = catalog
            )
        )
    }

    @Test
    fun `several games and no history does not pick the first plugin`() {
        assertNull(
            GroupPlayTarget.resolve(
                selectedGameId = null,
                lastPlayedGameId = null,
                pluginIds = catalog
            )
        )
    }

    @Test
    fun `unknown ids are ignored`() {
        assertEquals(
            "wizard",
            GroupPlayTarget.resolve(
                selectedGameId = "retired",
                lastPlayedGameId = "wizard",
                pluginIds = catalog
            )
        )
        assertNull(
            GroupPlayTarget.resolve(
                selectedGameId = "retired",
                lastPlayedGameId = "also-retired",
                pluginIds = catalog
            )
        )
    }

    @Test
    fun `a single game app always plays that game`() {
        assertEquals(
            "flip7",
            GroupPlayTarget.resolve(
                selectedGameId = null,
                lastPlayedGameId = null,
                pluginIds = listOf("flip7")
            )
        )
    }

    @Test
    fun `startIfIdle starts a match when no match is running`() {
        val controller = FakeGameController()

        val started = GroupPlayTarget.startIfIdle(controller, groupA)

        assertTrue(started)
        assertTrue(controller.hasActiveMatch.value)
        assertEquals(groupA.name, controller.activeGroupName.value)
        assertEquals(1, controller.startCount)
    }

    @Test
    fun `startIfIdle refuses to overwrite an already running match`() {
        val controller = FakeGameController()
        controller.startMatch(groupA)
        val versionBefore = controller.stateVersion.value

        val started = GroupPlayTarget.startIfIdle(controller, groupB)

        assertFalse(started)
        assertEquals(groupA.name, controller.activeGroupName.value)
        assertEquals(versionBefore, controller.stateVersion.value)
        assertEquals(1, controller.startCount)
    }

    @Test
    fun `replaceMatch saves previous match when requested`() {
        val controller = FakeGameController(hasProgress = true)
        controller.startMatch(groupA)
        val archived = mutableListOf<CompletedMatchRecord>()

        val replaced = GroupPlayTarget.replaceMatch(
            controller = controller,
            group = groupB,
            savePrevious = true,
            onArchiveMatch = { archived += it }
        )

        assertTrue(replaced)
        assertEquals(groupB.name, controller.activeGroupName.value)
        assertEquals(1, archived.size)
        assertEquals(groupA.name, archived.single().groupName)
    }

    @Test
    fun `replaceMatch discards previous match when savePrevious is false`() {
        val controller = FakeGameController(hasProgress = true)
        controller.startMatch(groupA)
        val archived = mutableListOf<CompletedMatchRecord>()

        val replaced = GroupPlayTarget.replaceMatch(
            controller = controller,
            group = groupB,
            savePrevious = false,
            onArchiveMatch = { archived += it }
        )

        assertTrue(replaced)
        assertEquals(groupB.name, controller.activeGroupName.value)
        assertTrue(archived.isEmpty())
    }

    @Test
    fun `replaceMatch disconnects guest sync and skips archiving`() {
        val controller = FakeGameController(hasProgress = true)
        controller.startMatch(groupA)
        val archived = mutableListOf<CompletedMatchRecord>()
        var disconnected = false

        val replaced = GroupPlayTarget.replaceMatch(
            controller = controller,
            group = groupB,
            savePrevious = true,
            isSyncedGuest = true,
            onArchiveMatch = { archived += it },
            onDisconnectSync = { disconnected = true }
        )

        assertTrue(replaced)
        assertTrue(disconnected)
        assertTrue(archived.isEmpty())
        assertEquals(groupB.name, controller.activeGroupName.value)
    }

    @Test
    fun `replaceMatch does not archive or disconnect when controller rejects the group`() {
        val controller = FakeGameController(hasProgress = true)
        controller.startMatch(groupA)
        controller.rejectNextStart = true
        val archived = mutableListOf<CompletedMatchRecord>()
        var disconnected = false

        val replaced = GroupPlayTarget.replaceMatch(
            controller = controller,
            group = groupB,
            savePrevious = true,
            isSyncedGuest = true,
            onArchiveMatch = { archived += it },
            onDisconnectSync = { disconnected = true }
        )

        assertFalse(replaced)
        assertFalse(disconnected)
        assertTrue(archived.isEmpty())
        assertEquals(groupA.name, controller.activeGroupName.value)
    }

    private class FakeGameController(
        private val hasProgress: Boolean = false
    ) : GameController {
        override val gameId: String = "flip7"
        private val _stateVersion = MutableStateFlow(0L)
        override val stateVersion: StateFlow<Long> = _stateVersion.asStateFlow()
        private val _hasActiveMatch = MutableStateFlow(false)
        override val hasActiveMatch: StateFlow<Boolean> = _hasActiveMatch.asStateFlow()
        private val _currentRound = MutableStateFlow<Int?>(null)
        override val currentRound: StateFlow<Int?> = _currentRound.asStateFlow()
        private val _activeGroupName = MutableStateFlow<String?>(null)
        override val activeGroupName: StateFlow<String?> = _activeGroupName.asStateFlow()
        private val _castScoreboard = MutableStateFlow<CastScoreboardState?>(null)
        override val castScoreboard: StateFlow<CastScoreboardState?> = _castScoreboard.asStateFlow()

        var startCount = 0
        var rejectNextStart = false
        private var activeGroup: PlayerGroup? = null

        override fun startMatch(group: PlayerGroup) {
            if (rejectNextStart) {
                rejectNextStart = false
                return
            }
            startCount += 1
            activeGroup = group
            _hasActiveMatch.value = true
            _currentRound.value = 1
            _activeGroupName.value = group.name
            _stateVersion.value += 1
        }

        override fun endMatch() {
            activeGroup = null
            _hasActiveMatch.value = false
            _currentRound.value = null
            _activeGroupName.value = null
            _stateVersion.value += 1
        }

        override fun exportSyncSnapshotJson(): String? = null
        override fun applySyncSnapshotJson(snapshotJson: String): Boolean = false
        override fun applyRemoteActionJson(actionJson: String): Boolean = false

        override fun buildCompletedMatchRecord(completedAtEpochMs: Long): CompletedMatchRecord? {
            val group = activeGroup ?: return null
            if (!hasProgress) return null
            return CompletedMatchRecord(
                gameId = gameId,
                gameTitle = "Flip 7",
                groupName = group.name,
                completedAtEpochMs = completedAtEpochMs,
                players = group.players,
                rounds = listOf(
                    MatchRoundSnapshot(
                        roundNumber = 1,
                        deltas = group.players.associate { it.id to 10 }
                    )
                ),
                finalScores = group.players.associate { it.id to 10 },
                winnerIds = listOf(group.players.first().id)
            )
        }
    }
}
