package com.scoredeck.games.spynet

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpyNetControllerTest {

    private fun group(vararg names: String) = PlayerGroup(
        id = "g1",
        name = "Agents",
        accentColorHex = 0xFF0EA5E9,
        players = names.mapIndexed { index, name ->
            Player(id = "p${index + 1}", name = name, colorHex = 0xFF38BDF8 + index)
        }
    )

    private val solo = group("Nova", "Ghost", "Cipher")
    private val teams = group("Nova", "Ghost", "Cipher", "Vale")

    @Test
    fun `only two to four players can start and four players form teams`() {
        val controller = SpyNetController()
        controller.startMatch(group("Solo"))
        assertNull(controller.match.value)
        controller.startMatch(group("A", "B", "C", "D", "E"))
        assertNull(controller.match.value)

        controller.startMatch(solo)
        assertEquals(SpyNetMode.SOLO, controller.match.value?.mode)
        assertNull(controller.currentRound.value)
        assertTrue(controller.match.value?.players?.all { it.teamId == null } == true)

        controller.startMatch(teams, partnerId = "p3")
        val match = controller.match.value
        assertEquals(SpyNetMode.TEAMS, match?.mode)
        assertEquals(SpyNetRules.TEAM_A, match?.player("p1")?.teamId)
        assertEquals(SpyNetRules.TEAM_A, match?.player("p3")?.teamId)
        assertEquals(SpyNetRules.TEAM_B, match?.player("p2")?.teamId)
        assertEquals(SpyNetRules.TEAM_B, match?.player("p4")?.teamId)
    }

    @Test
    fun `conditional missions score only when the condition is met and funding is not points`() {
        val controller = SpyNetController()
        controller.startMatch(solo)

        assertTrue(controller.addMission("p1", 2, conditional = false))
        assertTrue(controller.addMission("p1", 3, conditional = true))
        assertTrue(controller.addFunding("p1", 2))
        assertFalse(controller.addMission("p1", 4, conditional = false))

        assertEquals(2, controller.match.value?.player("p1")?.countingStars())
        assertEquals(3, controller.match.value?.player("p1")?.pendingStars())
        assertEquals(2, controller.match.value?.sideOf("p1")?.stars)

        val pending = controller.match.value?.player("p1")?.missions?.first { it.conditional }
        assertNotNull(pending)
        assertTrue(controller.toggleCondition("p1", pending!!.id))
        assertEquals(5, controller.match.value?.sideOf("p1")?.stars)
        assertTrue(controller.toggleCondition("p1", pending.id))
        assertEquals(2, controller.match.value?.sideOf("p1")?.stars)

        assertTrue(controller.removeMission("p1", controller.match.value!!.player("p1")!!.missions.first().id))
        assertEquals(0, controller.match.value?.sideOf("p1")?.stars)
        assertEquals(2, controller.match.value?.player("p1")?.funding)
    }

    @Test
    fun `highest stars win and funding breaks a tie without changing the score`() {
        val controller = SpyNetController()
        controller.startMatch(solo)
        controller.addMission("p1", 2, conditional = false)
        controller.addMission("p2", 1, conditional = false)
        controller.addFunding("p2", 3)

        var record = controller.buildCompletedMatchRecord(1L)
        assertEquals(listOf("p1"), record?.winnerIds)
        assertEquals(2, record?.finalScores?.get("p1"))
        assertFalse(record?.extraHighlights?.any { it.id == "spynet_funding_tiebreak" } == true)

        controller.addMission("p2", 1, conditional = false)
        record = controller.buildCompletedMatchRecord(2L)
        assertEquals(listOf("p2"), record?.winnerIds)
        assertEquals(2, record?.finalScores?.get("p1"))
        assertEquals(2, record?.finalScores?.get("p2"))
        assertTrue(record?.extraHighlights?.any { it.id == "spynet_funding_tiebreak" } == true)

        controller.addFunding("p1", 3)
        record = controller.buildCompletedMatchRecord(3L)
        assertEquals(setOf("p1", "p2"), record?.winnerIds?.toSet())
        assertTrue(record?.extraHighlights?.any { it.id == "spynet_shared_win" } == true)
    }

    @Test
    fun `partners share one star total and both are winners`() {
        val controller = SpyNetController()
        controller.startMatch(teams, partnerId = "p3")
        controller.addMission("p1", 2, conditional = false)
        controller.addMission("p3", 3, conditional = true)
        controller.addMission("p2", 3, conditional = false)
        controller.addMission("p2", 1, conditional = false)
        controller.addFunding("p4", 1)

        assertEquals(2, controller.match.value?.sideOf("p1")?.stars)
        assertEquals(4, controller.match.value?.sideOf("p2")?.stars)
        assertEquals(listOf("p2", "p4"), controller.buildCompletedMatchRecord(1L)?.winnerIds)

        val pending = controller.match.value?.player("p3")?.missions?.single()
        assertTrue(controller.toggleCondition("p3", pending!!.id))
        assertEquals(5, controller.match.value?.sideOf("p1")?.stars)
        assertEquals(5, controller.match.value?.sideOf("p3")?.stars)

        val record = controller.buildCompletedMatchRecord(2L)
        assertEquals(setOf("p1", "p3"), record?.winnerIds?.toSet())
        assertEquals(5, record?.finalScores?.get("p1"))
        assertEquals(5, record?.finalScores?.get("p3"))
        assertEquals(4, record?.finalScores?.get("p2"))
        assertEquals(5, record?.rounds?.single()?.deltas?.get("p1"))

        val board = controller.castScoreboard.value
        assertEquals(5, board?.rankedScores?.first { it.player.id == "p1" }?.score)
        assertEquals(2, board?.rankedScores?.first { it.player.id == "p1" }?.roundDelta)
        assertEquals(3, board?.rankedScores?.first { it.player.id == "p3" }?.roundDelta)
        assertTrue(board?.rankedScores?.first { it.player.id == "p1" }?.isLeader == true)
        assertFalse(board?.rankedScores?.first { it.player.id == "p2" }?.isLeader == true)
    }

    @Test
    fun `funding cards stop at the ten card supply`() {
        val controller = SpyNetController()
        controller.startMatch(solo)
        repeat(6) { assertTrue(controller.addFunding("p1", 1)) }
        repeat(4) { assertTrue(controller.addFunding("p2", 1)) }
        assertFalse(controller.addFunding("p3", 1))
        assertTrue(controller.addFunding("p1", -1))
        assertTrue(controller.addFunding("p3", 1))
        assertEquals(10, controller.match.value?.fundingInPlay)
    }

    @Test
    fun `rematch clears missions and funding but keeps teams`() {
        val controller = SpyNetController()
        controller.startMatch(teams, partnerId = "p4")
        controller.addMission("p1", 2, conditional = false)
        controller.addFunding("p2", 1)
        assertTrue(controller.rematch())
        val match = controller.match.value
        assertEquals(SpyNetRules.TEAM_A, match?.player("p1")?.teamId)
        assertEquals(SpyNetRules.TEAM_A, match?.player("p4")?.teamId)
        assertTrue(match?.players?.all { it.missions.isEmpty() && it.funding == 0 } == true)
        assertNull(controller.buildCompletedMatchRecord(1L))
    }

    @Test
    fun `sync snapshot and remote mission actions are applied`() {
        val host = SpyNetController()
        val guest = SpyNetController()
        host.startMatch(solo)
        host.addMission("p1", 2, conditional = true)
        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))
        assertEquals(host.match.value, guest.match.value)

        assertTrue(
            host.applyRemoteActionJson(
                SpyNetSyncCodec.encodeAction(
                    SpyNetRemoteAction(
                        type = SpyNetActionType.ADD_FUNDING,
                        playerId = "p2",
                        fundingDelta = 1
                    )
                )
            )
        )
        assertEquals(1, host.match.value?.player("p2")?.funding)
        assertFalse(
            host.applyRemoteActionJson(
                SpyNetSyncCodec.encodeAction(
                    SpyNetRemoteAction(type = SpyNetActionType.ADD_MISSION, playerId = "p1", stars = 9)
                )
            )
        )
    }

    @Test
    fun `players with no missions and no funding are unscored`() {
        val controller = SpyNetController()
        controller.startMatch(solo)
        assertEquals(
            listOf("Nova", "Ghost", "Cipher"),
            controller.match.value!!.playersMissingEntry().map { it.name }
        )

        assertTrue(controller.addMission("p1", 2, false))
        assertEquals(
            listOf("Ghost", "Cipher"),
            controller.match.value!!.playersMissingEntry().map { it.name }
        )

        assertTrue(controller.addFunding("p2", 1))
        assertEquals(listOf("Cipher"), controller.match.value!!.playersMissingEntry().map { it.name })
    }

    @Test
    fun `plugin descriptor version matches build config`() {
        val semVer = Regex("""^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$""")
        assertEquals(BuildConfig.TRACKER_VERSION, SpyNetPlugin.descriptor.version)
        assertTrue(semVer.matches(SpyNetPlugin.descriptor.version))
        assertEquals(2, SpyNetPlugin.descriptor.minPlayers)
        assertEquals(4, SpyNetPlugin.descriptor.maxPlayers)
        assertNull(SpyNetPlugin.descriptor.defaultTargetScore)
    }
}
