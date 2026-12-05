package com.scoredeck.games.kniffel

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KniffelControllerTest {

    private val group = PlayerGroup(
        id = "g1",
        name = "Dice Night",
        accentColorHex = 0xFF2563EB,
        players = listOf(
            Player(id = "p1", name = "Lena", colorHex = 0xFF2563EB),
            Player(id = "p2", name = "Jonas", colorHex = 0xFF059669)
        )
    )

    private val soloGroup = PlayerGroup(
        id = "g_solo",
        name = "Solo",
        accentColorHex = 0xFF2563EB,
        players = listOf(Player(id = "p1", name = "Lena", colorHex = 0xFF2563EB))
    )

    @Test
    fun `upper section bonus triggers at 63 and tracks par and reachability`() {
        var sheet = KniffelSheet()
        assertFalse(sheet.upperBonusLost)
        assertEquals(63, sheet.upperBonusMissing)

        // Exactly three of each face = 3+6+9+12+15+18 = 63
        sheet = sheet
            .withScore(KniffelCategory.ONES, 3)
            .withScore(KniffelCategory.TWOS, 6)
            .withScore(KniffelCategory.THREES, 9)
            .withScore(KniffelCategory.FOURS, 12)
            .withScore(KniffelCategory.FIVES, 15)
        assertEquals(45, sheet.upperSum)
        assertEquals(0, sheet.upperBonus)
        assertEquals(18, sheet.upperBonusMissing)
        assertEquals(0, sheet.upperParDelta)
        assertFalse(sheet.upperBonusLost)

        // 62 is still 1 short
        val short = sheet.withScore(KniffelCategory.SIXES, 12)
        assertEquals(57, short.upperSum)
        assertEquals(0, short.upperBonus)
        assertTrue(short.upperBonusLost)

        // 63 unlocks +35
        val hit = sheet.withScore(KniffelCategory.SIXES, 18)
        assertEquals(63, hit.upperSum)
        assertEquals(35, hit.upperBonus)
        assertEquals(98, hit.upperTotal)
        assertEquals(0, hit.upperBonusMissing)
        assertFalse(hit.upperBonusLost)
    }

    @Test
    fun `scoreDice matches official Kniffel rules for every category`() {
        assertEquals(3, KniffelScoring.scoreDice(KniffelCategory.ONES, listOf(1, 1, 1, 4, 6)))
        assertEquals(24, KniffelScoring.scoreDice(KniffelCategory.SIXES, listOf(6, 6, 6, 6, 2)))
        assertEquals(21, KniffelScoring.scoreDice(KniffelCategory.THREE_OF_A_KIND, listOf(5, 5, 5, 4, 2)))
        assertEquals(0, KniffelScoring.scoreDice(KniffelCategory.THREE_OF_A_KIND, listOf(5, 5, 4, 4, 2)))
        assertEquals(26, KniffelScoring.scoreDice(KniffelCategory.FOUR_OF_A_KIND, listOf(6, 6, 6, 6, 2)))
        assertEquals(0, KniffelScoring.scoreDice(KniffelCategory.FOUR_OF_A_KIND, listOf(6, 6, 6, 5, 2)))
        assertEquals(25, KniffelScoring.scoreDice(KniffelCategory.FULL_HOUSE, listOf(3, 3, 3, 2, 2)))
        assertEquals(0, KniffelScoring.scoreDice(KniffelCategory.FULL_HOUSE, listOf(3, 3, 3, 3, 3)))
        assertEquals(30, KniffelScoring.scoreDice(KniffelCategory.SMALL_STRAIGHT, listOf(1, 2, 3, 4, 4)))
        assertEquals(30, KniffelScoring.scoreDice(KniffelCategory.SMALL_STRAIGHT, listOf(6, 3, 4, 5, 6)))
        assertEquals(0, KniffelScoring.scoreDice(KniffelCategory.SMALL_STRAIGHT, listOf(1, 2, 4, 5, 6)))
        assertEquals(40, KniffelScoring.scoreDice(KniffelCategory.LARGE_STRAIGHT, listOf(2, 3, 4, 5, 6)))
        assertEquals(0, KniffelScoring.scoreDice(KniffelCategory.LARGE_STRAIGHT, listOf(1, 2, 3, 4, 6)))
        assertEquals(50, KniffelScoring.scoreDice(KniffelCategory.KNIFFEL, listOf(4, 4, 4, 4, 4)))
        assertEquals(0, KniffelScoring.scoreDice(KniffelCategory.KNIFFEL, listOf(4, 4, 4, 4, 3)))
        assertEquals(19, KniffelScoring.scoreDice(KniffelCategory.CHANCE, listOf(1, 3, 4, 5, 6)))
    }

    @Test
    fun `invalid category values are rejected`() {
        val controller = KniffelController()
        controller.startMatch(group)
        val v0 = controller.stateVersion.value

        controller.setScore("p1", KniffelCategory.FIVES, 7) // not a multiple of 5
        controller.setScore("p1", KniffelCategory.FIVES, 30) // > 5*5
        controller.setScore("p1", KniffelCategory.FULL_HOUSE, 20) // only 0 or 25
        controller.setScore("p1", KniffelCategory.THREE_OF_A_KIND, 4) // < 5
        controller.setScore("p1", KniffelCategory.CHANCE, 31) // > 30

        assertEquals(v0, controller.stateVersion.value)
        assertTrue(controller.match.value!!.sheetOf("p1").isEmpty)
    }

    @Test
    fun `extra Kniffels require a scored 50 and reset if Kniffel box is cleared or scratched`() {
        val controller = KniffelController()
        controller.startMatch(group)

        // Cannot add extra Kniffel before scoring 50
        controller.setExtraKniffels("p1", 1)
        assertEquals(0, controller.match.value!!.sheetOf("p1").extraKniffels)

        controller.setScore("p1", KniffelCategory.KNIFFEL, 50)
        controller.setExtraKniffels("p1", 2)
        val sheet = controller.match.value!!.sheetOf("p1")
        assertEquals(2, sheet.extraKniffels)
        assertEquals(150, sheet.total)

        // Scratching Kniffel resets extras to 0
        controller.setScore("p1", KniffelCategory.KNIFFEL, 0)
        assertEquals(0, controller.match.value!!.sheetOf("p1").extraKniffels)
        assertEquals(0, controller.match.value!!.sheetOf("p1").total)

        // Undo restores both 50 and 2 extra Kniffels
        controller.undo()
        assertEquals(50, controller.match.value!!.sheetOf("p1").scoreOf(KniffelCategory.KNIFFEL))
        assertEquals(2, controller.match.value!!.sheetOf("p1").extraKniffels)
    }

    @Test
    fun `turn order advances round by round and finishes when all 13 boxes are filled`() {
        val controller = KniffelController()
        controller.startMatch(group)

        assertEquals(1, controller.match.value!!.round)
        assertEquals("p1", controller.match.value!!.activePlayerId)

        controller.setScore("p1", KniffelCategory.ONES, 3)
        assertEquals(1, controller.match.value!!.round)
        assertEquals("p2", controller.match.value!!.activePlayerId)

        controller.setScore("p2", KniffelCategory.ONES, 2)
        assertEquals(2, controller.match.value!!.round)
        assertEquals("p1", controller.match.value!!.activePlayerId)

        // Fill the remaining 12 boxes for both players
        KniffelCategory.entries.drop(1).forEach { cat ->
            val pts = when {
                cat.isUpper -> cat.face * 3
                cat.fixedPoints != null -> cat.fixedPoints
                else -> 20
            }
            controller.setScore("p1", cat, pts)
            controller.setScore("p2", cat, if (cat == KniffelCategory.KNIFFEL) 0 else pts)
        }

        val finished = controller.match.value!!
        assertTrue(finished.isFinished)
        assertNull(finished.activePlayerId)
        assertEquals(13, finished.round)
        assertEquals(listOf("p1"), finished.winners().map { it.id })
        // p1: upper 63 + 35 bonus = 98; lower 20+20+25+30+40+50+20 = 205 -> 303
        assertEquals(303, finished.totalScore("p1"))
        // p2: upper 62 (no bonus) = 62; lower 20+20+25+30+40+0+20 = 155 -> 217
        assertEquals(217, finished.totalScore("p2"))
    }

    @Test
    fun `sync snapshot and remote actions round-trip faithfully`() {
        val host = KniffelController()
        val guest = KniffelController()
        host.startMatch(group)

        val action1 = KniffelSyncCodec.encodeAction(
            KniffelRemoteAction(KniffelActionType.SET_SCORE, "p1", KniffelCategory.LARGE_STRAIGHT, 40)
        )
        assertTrue(host.applyRemoteActionJson(action1))
        val action2 = KniffelSyncCodec.encodeAction(
            KniffelRemoteAction(KniffelActionType.SET_SCORE, "p1", KniffelCategory.KNIFFEL, 50)
        )
        assertTrue(host.applyRemoteActionJson(action2))
        val action3 = KniffelSyncCodec.encodeAction(
            KniffelRemoteAction(KniffelActionType.SET_EXTRA_KNIFFELS, "p1", value = 1)
        )
        assertTrue(host.applyRemoteActionJson(action3))

        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))
        assertEquals(140, guest.match.value!!.totalScore("p1"))
        assertEquals(1, guest.match.value!!.sheetOf("p1").extraKniffels)

        val undoAction = KniffelSyncCodec.encodeAction(KniffelRemoteAction(KniffelActionType.UNDO))
        assertTrue(host.applyRemoteActionJson(undoAction))
        assertEquals(90, host.match.value!!.totalScore("p1"))
    }

    @Test
    fun `solo match builds completed stats record with highlights`() {
        val controller = KniffelController()
        controller.startMatch(soloGroup)

        KniffelCategory.entries.forEach { cat ->
            val pts = when {
                cat.isUpper -> cat.face * 3
                cat.fixedPoints != null -> cat.fixedPoints
                else -> 22
            }
            controller.setScore("p1", cat, pts)
        }

        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 1_700_000_000_000L)
        assertNotNull(record)
        assertEquals(KniffelController.GAME_ID, record!!.gameId)
        assertEquals(13, record.rounds.size)
        assertEquals(309, record.finalScores["p1"])
        assertEquals(309, record.rounds.sumOf { it.deltas["p1"] ?: 0 })
        val highlightIds = record.extraHighlights.map { it.id }
        assertTrue("kniffel_king" in highlightIds)
        assertTrue("kniffel_upper_hand" in highlightIds)
        assertTrue("kniffel_clean_sheet_p1" in highlightIds)
    }
}
