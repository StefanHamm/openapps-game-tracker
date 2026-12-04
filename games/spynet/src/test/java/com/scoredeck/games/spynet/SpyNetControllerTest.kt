package com.scoredeck.games.spynet

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpyNetControllerTest {

    private val group = PlayerGroup(
        id = "g1",
        name = "Agents",
        accentColorHex = 0xFF0EA5E9,
        players = listOf(
            Player(id = "p1", name = "Nova", colorHex = 0xFF38BDF8),
            Player(id = "p2", name = "Ghost", colorHex = 0xFF334155),
            Player(id = "p3", name = "Cipher", colorHex = 0xFF22D3EE)
        )
    )

    @Test
    fun `round progression and previous round restore totals`() {
        val controller = SpyNetController()
        controller.startMatch(group, targetScore = 100)

        controller.addPoints("p1", 10)
        controller.addPoints("p2", 5)
        controller.nextRound()
        assertEquals(2, controller.match.value?.round)
        assertEquals(10, controller.match.value?.scores?.get("p1"))
        assertEquals(0, controller.match.value?.roundDeltas?.get("p1"))

        controller.addPoints("p1", 3)
        controller.previousRound()
        assertEquals(1, controller.match.value?.round)
        assertEquals(10, controller.match.value?.scores?.get("p1"))
        assertEquals(10, controller.match.value?.roundDeltas?.get("p1"))
    }

    @Test
    fun `sync snapshot and remote actions are applied`() {
        val host = SpyNetController()
        val guest = SpyNetController()

        host.startMatch(group, targetScore = 150)
        host.addPoints("p1", 7)
        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))

        assertTrue(
            host.applyRemoteActionJson(
                SpyNetSyncCodec.encodeAction(
                    SpyNetRemoteAction(
                        type = SpyNetActionType.ADD_POINTS,
                        playerId = "p2",
                        points = 9
                    )
                )
            )
        )

        assertEquals(9, host.match.value?.roundDeltas?.get("p2"))
    }

    @Test
    fun `plugin descriptor version matches build config`() {
        val semVer = Regex("""^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$""")
        assertEquals(BuildConfig.TRACKER_VERSION, SpyNetPlugin.descriptor.version)
        assertTrue(semVer.matches(SpyNetPlugin.descriptor.version))
    }
}
