package com.scoredeck.games.scrabble

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrabbleControllerTest {

    private val twoPlayerGroup = PlayerGroup(
        id = "g2",
        name = "Wordsmiths",
        accentColorHex = 0xFFD97706,
        players = listOf(
            Player(id = "p1", name = "Alex", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Maya", colorHex = 0xFF059669)
        )
    )

    private val threePlayerGroup = PlayerGroup(
        id = "g3",
        name = "Scrabble Night",
        accentColorHex = 0xFFD97706,
        players = listOf(
            Player(id = "p1", name = "Alex", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Maya", colorHex = 0xFF059669),
            Player(id = "p3", name = "Liam", colorHex = 0xFFD97706)
        )
    )

    @Test
    fun `regional tile sets expose official Scrabble letter values`() {
        // English: Q=10, Z=10, J=8, X=8, K=5
        assertEquals(22, ScrabbleTileSet.ENGLISH.sumLetters("QUIZ"))
        assertEquals(100, ScrabbleTileSet.ENGLISH.totalTileCount)

        // German: Ä=6, Ö=8, Ü=6, Y=10, Z=3
        assertEquals(6, ScrabbleTileSet.GERMAN.letterValue('ä'))
        assertEquals(8, ScrabbleTileSet.GERMAN.letterValue('Ö'))
        assertEquals(3, ScrabbleTileSet.GERMAN.letterValue('Z'))
        assertEquals(102, ScrabbleTileSet.GERMAN.totalTileCount)

        // Spanish: Ñ=8, Q=5, Z=10
        assertEquals(8, ScrabbleTileSet.SPANISH.letterValue('ñ'))
        assertEquals(5, ScrabbleTileSet.SPANISH.letterValue('Q'))

        // French: K=10, W=10, Q=8, M=2
        assertEquals(10, ScrabbleTileSet.FRENCH.letterValue('K'))
        assertEquals(8, ScrabbleTileSet.FRENCH.letterValue('Q'))
        assertEquals(2, ScrabbleTileSet.FRENCH.letterValue('M'))
    }

    @Test
    fun `word calculator handles letter multipliers blanks word multipliers cross words and bingos`() {
        // QUIZ in EN: Q(10*2 DL) + U(1) + I(1) + Z(10*0 Blank) = 22
        // With 1x DW (x2) = 44, + 8 cross word = 52, + 50 Bingo = 102
        val breakdown = ScrabbleWordCalculator.calculate(
            rawWord = "quiz!",
            tileSet = ScrabbleTileSet.ENGLISH,
            letterBonuses = listOf(
                ScrabbleLetterBonus.DOUBLE_LETTER,
                ScrabbleLetterBonus.NONE,
                ScrabbleLetterBonus.NONE,
                ScrabbleLetterBonus.BLANK
            ),
            doubleWordCount = 1,
            tripleWordCount = 0,
            crossWordPoints = 8,
            isBingo = true
        )
        assertEquals("QUIZ", breakdown.normalizedWord)
        assertEquals(22, breakdown.letterBasePoints)
        assertEquals(2, breakdown.wordMultiplier)
        assertEquals(44, breakdown.mainWordPoints)
        assertEquals(8, breakdown.crossWordPoints)
        assertEquals(50, breakdown.bingoBonus)
        assertEquals(102, breakdown.totalPoints)

        // Stacked 2x TW = x9 multiplier on "CAT" (3+1+1 = 5 -> 45)
        val doubleTriple = ScrabbleWordCalculator.calculate(
            rawWord = "cat",
            tileSet = ScrabbleTileSet.ENGLISH,
            tripleWordCount = 2
        )
        assertEquals(9, doubleTriple.wordMultiplier)
        assertEquals(45, doubleTriple.totalPoints)

        // Rack input parser supports numeric points AND letter strings
        assertEquals(14, ScrabbleWordCalculator.parseRackInput("14", ScrabbleTileSet.ENGLISH))
        assertEquals(12, ScrabbleWordCalculator.parseRackInput("qrt", ScrabbleTileSet.ENGLISH)) // Q10+R1+T1
        assertEquals(0, ScrabbleWordCalculator.parseRackInput("", ScrabbleTileSet.ENGLISH))
    }

    @Test
    fun `turn rotation passes swaps stalemate detection and undo work cleanly`() {
        val controller = ScrabbleController()
        controller.startMatch(twoPlayerGroup, tileSet = ScrabbleTileSet.ENGLISH)

        val initial = controller.match.value!!
        assertEquals("p1", initial.activePlayerId)
        assertEquals(1, initial.currentRoundNumber)
        assertFalse(initial.canUndo)

        // p1 plays QUIZ for 44
        controller.recordPlay("p1", points = 44, word = "quiz", isBingo = false)
        val afterTurn1 = controller.match.value!!
        assertEquals("p2", afterTurn1.activePlayerId)
        assertEquals(44, afterTurn1.totalScore("p1"))
        assertEquals("QUIZ", afterTurn1.turns.first().word)
        assertTrue(afterTurn1.canUndo)

        // 6 consecutive passes/swaps trigger stalemate warning
        controller.passTurn("p2")
        controller.swapTiles("p1")
        controller.passTurn("p2")
        controller.passTurn("p1")
        controller.swapTiles("p2")
        assertFalse(controller.match.value!!.isStalemateReached)
        controller.passTurn("p1")
        assertEquals(6, controller.match.value!!.consecutiveScorelessTurns)
        assertTrue(controller.match.value!!.isStalemateReached)

        // Undoing pops the last turn and restores that player as active
        controller.undoLastTurn()
        assertEquals(5, controller.match.value!!.consecutiveScorelessTurns)
        assertEquals("p1", controller.match.value!!.activePlayerId)
        assertFalse(controller.match.value!!.isStalemateReached)
    }

    @Test
    fun `official end-game rack settlement handles going out stalemate ties and undo finish`() {
        val controller = ScrabbleController()
        controller.startMatch(threePlayerGroup, tileSet = ScrabbleTileSet.ENGLISH)

        controller.recordPlay("p1", points = 30, word = "STONE")
        controller.recordPlay("p2", points = 50, word = "QUARTZ")
        controller.recordPlay("p3", points = 20, word = "CAT")

        // Open end-game racks -> defaults went-out player to last word scorer (p3)
        controller.openEndGameRacks()
        val endDraft = controller.match.value!!
        assertEquals(ScrabbleMatchPhase.END_GAME_RACKS, endDraft.phase)
        assertEquals("p3", endDraft.rackDraftWentOutPlayerId)

        // Suppose p1 actually went out, p2 has 12 pts left, p3 has 8 pts left
        controller.setWentOutPlayer("p1")
        controller.setRemainingRackPoints("p2", 12)
        controller.setRemainingRackPoints("p3", 8)

        val preview = controller.match.value!!.previewRackDeltas()
        assertEquals(20, preview["p1"])  // +12 + 8
        assertEquals(-12, preview["p2"]) // -12
        assertEquals(-8, preview["p3"])  // -8

        controller.finalizeMatch()
        val finished = controller.match.value!!
        assertTrue(finished.isFinished)
        assertEquals(50, finished.totalScore("p1")) // 30 + 20
        assertEquals(38, finished.totalScore("p2")) // 50 - 12
        assertEquals(12, finished.totalScore("p3")) // 20 - 8
        assertEquals(listOf("p1"), finished.winners().map { it.id })

        // Undo from FINISHED reopens END_GAME_RACKS for editing -> switch to stalemate
        controller.undoLastTurn()
        assertEquals(ScrabbleMatchPhase.END_GAME_RACKS, controller.match.value!!.phase)
        controller.setWentOutPlayer(null)
        controller.setRemainingRackPoints("p1", 10)
        controller.setRemainingRackPoints("p2", 30)
        controller.setRemainingRackPoints("p3", 0)
        controller.finalizeMatch()

        val stalemateFinished = controller.match.value!!
        // p1: 30 - 10 = 20, p2: 50 - 30 = 20, p3: 20 - 0 = 20 => 3-way tie!
        assertEquals(20, stalemateFinished.totalScore("p1"))
        assertEquals(20, stalemateFinished.totalScore("p2"))
        assertEquals(20, stalemateFinished.totalScore("p3"))
        assertEquals(setOf("p1", "p2", "p3"), stalemateFinished.winners().map { it.id }.toSet())
    }

    @Test
    fun `sync snapshot and remote guest actions round-trip across controllers`() {
        val host = ScrabbleController()
        val guest = ScrabbleController()

        host.startMatch(twoPlayerGroup, tileSet = ScrabbleTileSet.GERMAN)
        host.recordPlay("p1", points = 26, word = "QUARZ")

        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))
        assertEquals(ScrabbleTileSet.GERMAN, guest.match.value?.tileSet)
        assertEquals(26, guest.match.value?.totalScore("p1"))
        assertEquals("p2", guest.match.value?.activePlayerId)

        // Guest sends remote word play, opens racks, sets rack, finalizes
        assertTrue(
            host.applyRemoteActionJson(
                ScrabbleSyncCodec.encodeAction(
                    ScrabbleRemoteAction(
                        type = ScrabbleActionType.RECORD_PLAY,
                        playerId = "p2",
                        points = 72,
                        word = "SPIELEN",
                        isBingo = true
                    )
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                ScrabbleSyncCodec.encodeAction(ScrabbleRemoteAction(type = ScrabbleActionType.OPEN_END_GAME))
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                ScrabbleSyncCodec.encodeAction(
                    ScrabbleRemoteAction(
                        type = ScrabbleActionType.SET_REMAINING_RACK,
                        playerId = "p1",
                        points = 9
                    )
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                ScrabbleSyncCodec.encodeAction(ScrabbleRemoteAction(type = ScrabbleActionType.FINALIZE_GAME))
            )
        )

        assertTrue(guest.applySyncSnapshotJson(host.exportSyncSnapshotJson()!!))
        val synced = guest.match.value!!
        assertTrue(synced.isFinished)
        assertEquals(17, synced.totalScore("p1")) // 26 - 9
        assertEquals(81, synced.totalScore("p2")) // 72 + 9
        assertEquals(1, synced.bingoCount("p2"))
    }

    @Test
    fun `match record exports rounds matching finalScores and all scrabble highlights`() {
        val controller = ScrabbleController()
        controller.startMatch(twoPlayerGroup, tileSet = ScrabbleTileSet.ENGLISH)

        // Fresh match has no completed record yet, but live snapshot is available
        assertNull(controller.buildCompletedMatchRecord(completedAtEpochMs = 1000L))
        assertNotNull(controller.buildLiveMatchSnapshot())

        // 3 word plays each so Sharpest Average qualifies, plus a Bingo & 7-letter word & rack bonus
        controller.recordPlay("p1", points = 78, word = "QUARTZS", isBingo = true)
        controller.recordPlay("p2", points = 24, word = "TABLE")
        controller.recordPlay("p1", points = 32, word = "JAZZ")
        controller.recordPlay("p2", points = 18, word = "WORD")
        controller.recordPlay("p1", points = 25, word = "PLAYS")
        controller.recordPlay("p2", points = 20, word = "GAME")

        controller.openEndGameRacks()
        controller.setWentOutPlayer("p1")
        controller.setRemainingRackPoints("p2", 14)
        controller.finalizeMatch()

        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 5000L)
        assertNotNull(record)
        record!!
        assertEquals("scrabble", record.gameId)
        assertEquals(listOf("p1"), record.winnerIds)
        assertEquals(149, record.finalScores["p1"]) // 78+32+25+14
        assertEquals(48, record.finalScores["p2"])  // 24+18+20-14

        // Sum of round deltas equals finalScores for every player
        record.players.forEach { player ->
            val roundSum = record.rounds.sumOf { it.deltas[player.id] ?: 0 }
            assertEquals(record.finalScores[player.id], roundSum)
        }

        val highlightIds = record.extraHighlights.map { it.id }.toSet()
        assertTrue("scrabble_best_word" in highlightIds)
        assertTrue("scrabble_bingo_master" in highlightIds)
        assertTrue("scrabble_longest_word" in highlightIds)
        assertTrue("scrabble_highest_avg" in highlightIds)
        assertTrue("scrabble_went_out" in highlightIds)
    }

    @Test
    fun `a partial round names the players who have not taken a turn`() {
        val controller = ScrabbleController()
        controller.startMatch(threePlayerGroup)
        assertTrue(controller.match.value!!.playersMissingCurrentRound().isEmpty())

        controller.recordPlay("p1", 12, "CAT")
        assertEquals(
            listOf("Maya", "Liam"),
            controller.match.value!!.playersMissingCurrentRound().map { it.name }
        )

        controller.recordPlay("p2", 8, "DOG")
        controller.recordPlay("p3", 10, "HAT")
        assertTrue(controller.match.value!!.playersMissingCurrentRound().isEmpty())
    }

    @Test
    fun `plugin descriptor exposes tracked BuildConfig version`() {
        val semVer = Regex("""^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$""")
        assertEquals(BuildConfig.TRACKER_VERSION, ScrabblePlugin.descriptor.version)
        assertTrue(semVer.matches(ScrabblePlugin.descriptor.version))
    }
}
