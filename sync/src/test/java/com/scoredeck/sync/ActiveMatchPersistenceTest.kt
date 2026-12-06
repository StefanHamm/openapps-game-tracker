package com.scoredeck.sync

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveMatchPersistenceTest {

    @Test
    fun `codec round-trips multiple snapshots and selected game id`() {
        val original = PersistedActiveMatches(
            snapshots = mapOf(
                "flip7" to """{"group":"Crew","round":3}""",
                "wizard" to """{"group":"Family","round":5}"""
            ),
            selectedGameId = "wizard"
        )

        val encoded = ActiveMatchCodec.encode(original)
        val decoded = ActiveMatchCodec.decode(encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun `codec falls back to empty state for null blank or corrupt json`() {
        assertEquals(PersistedActiveMatches(), ActiveMatchCodec.decode(null))
        assertEquals(PersistedActiveMatches(), ActiveMatchCodec.decode(""))
        assertEquals(PersistedActiveMatches(), ActiveMatchCodec.decode("   "))
        assertEquals(PersistedActiveMatches(), ActiveMatchCodec.decode("{not-valid-json"))
    }

    @Test
    fun `withUpdatedSnapshot adds updates and removes games cleanly`() {
        var state = PersistedActiveMatches()
        state = ActiveMatchPersistence.withUpdatedSnapshot(state, "flip7", "snap-1")
        state = ActiveMatchPersistence.withUpdatedSnapshot(state, "wizard", "snap-2")
        state = ActiveMatchPersistence.withSelectedGameId(state, "flip7")

        assertEquals(mapOf("flip7" to "snap-1", "wizard" to "snap-2"), state.snapshots)
        assertEquals("flip7", state.selectedGameId)

        // Ending a non-selected game keeps selectedGameId intact
        state = ActiveMatchPersistence.withUpdatedSnapshot(state, "wizard", null)
        assertEquals(mapOf("flip7" to "snap-1"), state.snapshots)
        assertEquals("flip7", state.selectedGameId)

        // Ending the selected game clears selectedGameId
        state = ActiveMatchPersistence.withUpdatedSnapshot(state, "flip7", null)
        assertTrue(state.snapshots.isEmpty())
        assertNull(state.selectedGameId)
    }

    @Test
    fun `restore hydrates multiple running games and reopens the selected running game`() {
        val flip7 = FakeSnapshotController("flip7")
        val wizard = FakeSnapshotController("wizard")
        val kniffel = FakeSnapshotController("kniffel")
        val controllers = mapOf(
            "flip7" to flip7,
            "wizard" to wizard,
            "kniffel" to kniffel
        )

        val persisted = PersistedActiveMatches(
            snapshots = mapOf(
                "flip7" to "flip7-r3",
                "wizard" to "wizard-r5"
            ),
            selectedGameId = "wizard"
        )

        val selected = ActiveMatchPersistence.restore(
            persisted = persisted,
            controllers = controllers,
            currentSelectedGameId = null,
            autoSelectSingle = false
        )

        assertEquals("wizard", selected)
        assertTrue(flip7.hasActiveMatch.value)
        assertEquals("flip7-r3", flip7.appliedSnapshot)
        assertTrue(wizard.hasActiveMatch.value)
        assertEquals("wizard-r5", wizard.appliedSnapshot)
        assertFalse(kniffel.hasActiveMatch.value)
    }

    @Test
    fun `restore stays on hub picker when selected game has no active match`() {
        val flip7 = FakeSnapshotController("flip7")
        val wizard = FakeSnapshotController("wizard")

        val persisted = PersistedActiveMatches(
            snapshots = mapOf("flip7" to "flip7-r2"),
            selectedGameId = "wizard"
        )

        val selected = ActiveMatchPersistence.restore(
            persisted = persisted,
            controllers = mapOf("flip7" to flip7, "wizard" to wizard),
            currentSelectedGameId = null,
            autoSelectSingle = false
        )

        assertNull(selected)
        assertTrue(flip7.hasActiveMatch.value)
        assertFalse(wizard.hasActiveMatch.value)
    }

    @Test
    fun `restore does not overwrite a controller that was already mutated in this session`() {
        val flip7 = FakeSnapshotController("flip7")
        flip7.mutateLocally("fresh-local-match")

        val persisted = PersistedActiveMatches(
            snapshots = mapOf("flip7" to "stale-disk-match"),
            selectedGameId = "flip7"
        )

        val selected = ActiveMatchPersistence.restore(
            persisted = persisted,
            controllers = mapOf("flip7" to flip7),
            currentSelectedGameId = null,
            autoSelectSingle = false
        )

        assertEquals("flip7", selected)
        assertEquals("fresh-local-match", flip7.appliedSnapshot)
    }

    @Test
    fun `restore ignores unknown games and rejected snapshots and respects autoSelectSingle`() {
        val flip7 = FakeSnapshotController("flip7", rejectSnapshots = true)
        val persisted = PersistedActiveMatches(
            snapshots = mapOf(
                "retired_game" to "old-snap",
                "flip7" to "corrupt-snap"
            ),
            selectedGameId = "retired_game"
        )

        val selected = ActiveMatchPersistence.restore(
            persisted = persisted,
            controllers = mapOf("flip7" to flip7),
            currentSelectedGameId = null,
            autoSelectSingle = true
        )

        assertEquals("flip7", selected)
        assertFalse(flip7.hasActiveMatch.value)
    }

    @Test
    fun `restore preserves currentSelectedGameId when already set`() {
        val flip7 = FakeSnapshotController("flip7")
        val wizard = FakeSnapshotController("wizard")
        val persisted = PersistedActiveMatches(
            snapshots = mapOf("flip7" to "flip7-r1", "wizard" to "wizard-r1"),
            selectedGameId = "flip7"
        )

        val selected = ActiveMatchPersistence.restore(
            persisted = persisted,
            controllers = mapOf("flip7" to flip7, "wizard" to wizard),
            currentSelectedGameId = "wizard",
            autoSelectSingle = false
        )

        assertEquals("wizard", selected)
    }

    private class FakeSnapshotController(
        override val gameId: String,
        private val rejectSnapshots: Boolean = false
    ) : GameController {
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

        var appliedSnapshot: String? = null
            private set

        fun mutateLocally(snapshot: String) {
            appliedSnapshot = snapshot
            _hasActiveMatch.value = true
            _stateVersion.value += 1L
        }

        override fun startMatch(group: PlayerGroup) {
            mutateLocally("started:${group.name}")
        }

        override fun endMatch() {
            appliedSnapshot = null
            _hasActiveMatch.value = false
            _stateVersion.value += 1L
        }

        override fun exportSyncSnapshotJson(): String? = appliedSnapshot

        override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
            if (rejectSnapshots) return false
            appliedSnapshot = snapshotJson
            _hasActiveMatch.value = true
            return true
        }

        override fun applyRemoteActionJson(actionJson: String): Boolean = false
    }
}
