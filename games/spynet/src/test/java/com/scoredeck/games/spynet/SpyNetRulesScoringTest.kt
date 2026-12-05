package com.scoredeck.games.spynet

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies SpyNet (Richard Garfield) counting logic against the official rules:
 * - Mission stars (1..3 stars per mission); conditional missions count only when their end condition is met
 * - Funding cards never add star points and are bounded by the 10-card supply
 * - Tiebreak hierarchy: most mission stars -> most funding cards -> shared victory
 * - 4-player team rules: partners combine both mission stars and funding cards
 */
class SpyNetRulesScoringTest {

    private fun group(vararg names: String) = PlayerGroup(
        id = "g1",
        name = "Agency",
        accentColorHex = 0xFF0EA5E9,
        players = names.mapIndexed { index, name ->
            Player(id = "p${index + 1}", name = name, colorHex = 0xFF38BDF8 + index)
        }
    )

    @Test
    fun `mission star bounds and conditional toggling follow official rules`() {
        val controller = SpyNetController()
        controller.startMatch(group("Alice", "Bob"))

        // Only 1..3 stars per mission are legal
        assertFalse(controller.addMission("p1", stars = 0, conditional = false))
        assertFalse(controller.addMission("p1", stars = -1, conditional = false))
        assertFalse(controller.addMission("p1", stars = 4, conditional = false))
        assertTrue(controller.addMission("p1", stars = 1, conditional = false))
        assertTrue(controller.addMission("p1", stars = 2, conditional = false))
        assertTrue(controller.addMission("p1", stars = 3, conditional = false))
        assertEquals(6, controller.match.value!!.player("p1")!!.countingStars())
        assertEquals(0, controller.match.value!!.player("p1")!!.pendingStars())

        // Toggling condition on a non-conditional mission is rejected
        val standardMissionId = controller.match.value!!.player("p1")!!.missions.first().id
        assertFalse(controller.toggleCondition("p1", standardMissionId))

        // Conditional mission starts unmet (0 counting stars, 3 pending stars) until toggled
        assertTrue(controller.addMission("p1", stars = 3, conditional = true))
        assertEquals(6, controller.match.value!!.player("p1")!!.countingStars())
        assertEquals(3, controller.match.value!!.player("p1")!!.pendingStars())

        val conditionalId = controller.match.value!!.player("p1")!!.missions.last().id
        assertTrue(controller.toggleCondition("p1", conditionalId))
        assertEquals(9, controller.match.value!!.player("p1")!!.countingStars())
        assertEquals(0, controller.match.value!!.player("p1")!!.pendingStars())

        // Unmet conditional missions alone do not declare a winner
        val pendingOnly = SpyNetController()
        pendingOnly.startMatch(group("Alice", "Bob"))
        pendingOnly.addMission("p1", stars = 3, conditional = true)
        assertFalse(pendingOnly.match.value!!.hasDecisiveProgress())
        assertTrue(pendingOnly.match.value!!.winningSides().isEmpty())
    }

    @Test
    fun `funding cards never add points and obey zero floor and ten card total supply`() {
        val controller = SpyNetController()
        controller.startMatch(group("Alice", "Bob", "Cara"))

        assertFalse(controller.addFunding("p1", 0))
        assertFalse(controller.addFunding("p1", -1))

        assertTrue(controller.addFunding("p1", 5))
        assertTrue(controller.addFunding("p2", 5))
        // Supply of 10 is exhausted
        assertFalse(controller.addFunding("p3", 1))
        assertEquals(10, controller.match.value!!.fundingInPlay)

        // Funding alone never increases star count
        assertEquals(0, controller.match.value!!.sideOf("p1")!!.stars)
        assertEquals(0, controller.match.value!!.sideOf("p2")!!.stars)

        // Even with 10 funding cards, a player with fewer stars still loses
        controller.addMission("p3", stars = 1, conditional = false)
        assertEquals(listOf("p3"), controller.match.value!!.winningPlayerIds())
        assertFalse(controller.match.value!!.decidedByFunding())
    }

    @Test
    fun `solo tiebreaker hierarchy handles funding win shared win and three player partial ties`() {
        val controller = SpyNetController()
        controller.startMatch(group("Alice", "Bob", "Cara"))

        // All three tied at 5 stars: p1 has 4 funding, p2 has 4 funding, p3 has 2 funding
        controller.addMission("p1", 3, false); controller.addMission("p1", 2, false)
        controller.addMission("p2", 3, false); controller.addMission("p2", 2, false)
        controller.addMission("p3", 3, false); controller.addMission("p3", 2, false)
        controller.addFunding("p1", 4)
        controller.addFunding("p2", 4)
        controller.addFunding("p3", 2)

        // p1 and p2 eliminate p3 via funding, and share the victory with each other
        val shared = controller.match.value!!
        assertEquals(setOf("p1", "p2"), shared.winningPlayerIds().toSet())
        assertTrue(shared.isSharedLead())
        assertFalse(shared.decidedByFunding())

        // Removing 1 funding from p2 makes p1 the sole funding-tiebreak winner
        controller.addFunding("p2", -1)
        val tiebreakWin = controller.match.value!!
        assertEquals(listOf("p1"), tiebreakWin.winningPlayerIds())
        assertTrue(tiebreakWin.decidedByFunding())
        assertFalse(tiebreakWin.isSharedLead())
    }

    @Test
    fun `zero star tie is still broken by funding cards`() {
        val controller = SpyNetController()
        controller.startMatch(group("Alice", "Bob"))
        controller.addFunding("p2", 2)

        val match = controller.match.value!!
        assertTrue(match.hasDecisiveProgress())
        assertEquals(listOf("p2"), match.winningPlayerIds())
        assertTrue(match.decidedByFunding())
    }

    @Test
    fun `four player teams combine both mission stars and funding cards across partners`() {
        val controller = SpyNetController()
        // Team A = (p1, p3), Team B = (p2, p4)
        controller.startMatch(group("Alice", "Bob", "Cara", "Dan"), partnerId = "p3")

        // Team A stars: p1 (3) + p3 (2) = 5; Team B stars: p2 (4) + p4 (1) = 5 (tied on stars!)
        controller.addMission("p1", 3, false)
        controller.addMission("p3", 2, false)
        controller.addMission("p2", 2, false)
        controller.addMission("p2", 2, false)
        controller.addMission("p4", 1, false)

        // Team A funding: p1 (2) + p3 (2) = 4; Team B funding: p2 (3) + p4 (0) = 3
        // Even though p2 individually holds the most funding (3), Team A's combined funding (4) wins!
        controller.addFunding("p1", 2)
        controller.addFunding("p3", 2)
        controller.addFunding("p2", 3)

        val match = controller.match.value!!
        assertEquals(5, match.sideOf("p1")!!.stars)
        assertEquals(4, match.sideOf("p1")!!.funding)
        assertEquals(5, match.sideOf("p2")!!.stars)
        assertEquals(3, match.sideOf("p2")!!.funding)
        assertTrue(match.decidedByFunding())
        assertFalse(match.isSharedLead())
        assertEquals(setOf("p1", "p3"), match.winningPlayerIds().toSet())

        // Give p4 one funding card -> both teams now tied at 5 stars and 4 funding -> 4-player shared win
        controller.addFunding("p4", 1)
        val tiedTeams = controller.match.value!!
        assertFalse(tiedTeams.decidedByFunding())
        assertTrue(tiedTeams.isSharedLead())
        assertEquals(setOf("p1", "p2", "p3", "p4"), tiedTeams.winningPlayerIds().toSet())
    }

    @Test
    fun `max missions per player caps at thirty two`() {
        val controller = SpyNetController()
        controller.startMatch(group("Alice", "Bob"))
        repeat(SpyNetRules.MAX_MISSIONS) {
            assertTrue(controller.addMission("p1", 1, false))
        }
        assertFalse(controller.addMission("p1", 1, false))
        assertEquals(SpyNetRules.MAX_MISSIONS, controller.match.value!!.sideOf("p1")!!.stars)
    }
}
