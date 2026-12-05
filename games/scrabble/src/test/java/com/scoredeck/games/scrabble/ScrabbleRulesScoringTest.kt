package com.scoredeck.games.scrabble

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies Scrabble counting logic against the official rules:
 * - Complete regional letter-value tables (English, German, Spanish, French)
 * - Word calculation order: letter multipliers (DL/TL) -> word multipliers (DW/TW) -> cross words -> +50 Bingo
 * - Blank tiles worth 0 even on premium letter squares, while still triggering word multipliers
 * - 6 consecutive scoreless turns stalemate rule
 * - End-game rack adjustments (player goes out vs stalemate) and tie handling
 */
class ScrabbleRulesScoringTest {

    private val threePlayerGroup = PlayerGroup(
        id = "g3",
        name = "Scrabble Club",
        accentColorHex = 0xFFD97706,
        players = listOf(
            Player(id = "p1", name = "Alice", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Bob", colorHex = 0xFF059669),
            Player(id = "p3", name = "Cara", colorHex = 0xFFD97706)
        )
    )

    @Test
    fun `english tile set matches every official 100-tile letter point value`() {
        assertEquals(100, ScrabbleTileSet.ENGLISH.totalTileCount)
        val expected = mapOf(
            'A' to 1, 'B' to 3, 'C' to 3, 'D' to 2, 'E' to 1, 'F' to 4, 'G' to 2,
            'H' to 4, 'I' to 1, 'J' to 8, 'K' to 5, 'L' to 1, 'M' to 3, 'N' to 1,
            'O' to 1, 'P' to 3, 'Q' to 10, 'R' to 1, 'S' to 1, 'T' to 1, 'U' to 1,
            'V' to 4, 'W' to 4, 'X' to 8, 'Y' to 4, 'Z' to 10
        )
        expected.forEach { (letter, value) ->
            assertEquals("English $letter", value, ScrabbleTileSet.ENGLISH.letterValue(letter))
            assertEquals("English lowercase $letter", value, ScrabbleTileSet.ENGLISH.letterValue(letter.lowercaseChar()))
        }
        assertEquals(0, ScrabbleTileSet.ENGLISH.letterValue('?'))
        assertEquals(0, ScrabbleTileSet.ENGLISH.letterValue('*'))
    }

    @Test
    fun `german tile set matches every official 102-tile letter point value including umlauts`() {
        assertEquals(102, ScrabbleTileSet.GERMAN.totalTileCount)
        val expected = mapOf(
            'A' to 1, 'B' to 3, 'C' to 4, 'D' to 1, 'E' to 1, 'F' to 4, 'G' to 2,
            'H' to 2, 'I' to 1, 'J' to 6, 'K' to 4, 'L' to 2, 'M' to 3, 'N' to 1,
            'O' to 2, 'P' to 4, 'Q' to 10, 'R' to 1, 'S' to 1, 'T' to 1, 'U' to 1,
            'V' to 6, 'W' to 3, 'X' to 8, 'Y' to 10, 'Z' to 3,
            'Ä' to 6, 'Ö' to 8, 'Ü' to 6
        )
        expected.forEach { (letter, value) ->
            assertEquals("German $letter", value, ScrabbleTileSet.GERMAN.letterValue(letter))
        }
    }

    @Test
    fun `french and spanish tile sets match official point values`() {
        assertEquals(102, ScrabbleTileSet.FRENCH.totalTileCount)
        val frenchExpected = mapOf(
            'A' to 1, 'B' to 3, 'C' to 3, 'D' to 2, 'E' to 1, 'F' to 4, 'G' to 2,
            'H' to 4, 'I' to 1, 'J' to 8, 'K' to 10, 'L' to 1, 'M' to 2, 'N' to 1,
            'O' to 1, 'P' to 3, 'Q' to 8, 'R' to 1, 'S' to 1, 'T' to 1, 'U' to 1,
            'V' to 4, 'W' to 10, 'X' to 10, 'Y' to 10, 'Z' to 10
        )
        frenchExpected.forEach { (letter, value) ->
            assertEquals("French $letter", value, ScrabbleTileSet.FRENCH.letterValue(letter))
        }

        assertEquals(100, ScrabbleTileSet.SPANISH.totalTileCount)
        val spanishExpected = mapOf(
            'A' to 1, 'B' to 3, 'C' to 3, 'D' to 2, 'E' to 1, 'F' to 4, 'G' to 2,
            'H' to 4, 'I' to 1, 'J' to 8, 'K' to 8, 'L' to 1, 'M' to 3, 'N' to 1,
            'Ñ' to 8, 'O' to 1, 'P' to 3, 'Q' to 5, 'R' to 1, 'S' to 1, 'T' to 1,
            'U' to 1, 'V' to 4, 'W' to 8, 'X' to 8, 'Y' to 4, 'Z' to 10
        )
        spanishExpected.forEach { (letter, value) ->
            assertEquals("Spanish $letter", value, ScrabbleTileSet.SPANISH.letterValue(letter))
        }
    }

    @Test
    fun `word calculator applies letter multipliers before word multipliers and never multiplies cross words or bingo`() {
        // "QUARTZ" in EN: Q(10) + U(1) + A(1) + R(1) + T(1) + Z(10*3 TL = 30) = 44
        // 1x TW (x3) => mainWord = 132
        // Cross-word = 15 (not tripled)
        // Bingo = +50 (not tripled)
        // Total = 132 + 15 + 50 = 197
        val result = ScrabbleWordCalculator.calculate(
            rawWord = "quartz",
            tileSet = ScrabbleTileSet.ENGLISH,
            letterBonuses = listOf(
                ScrabbleLetterBonus.NONE,
                ScrabbleLetterBonus.NONE,
                ScrabbleLetterBonus.NONE,
                ScrabbleLetterBonus.NONE,
                ScrabbleLetterBonus.NONE,
                ScrabbleLetterBonus.TRIPLE_LETTER
            ),
            tripleWordCount = 1,
            crossWordPoints = 15,
            isBingo = true
        )
        assertEquals(44, result.letterBasePoints)
        assertEquals(3, result.wordMultiplier)
        assertEquals(132, result.mainWordPoints)
        assertEquals(15, result.crossWordPoints)
        assertEquals(50, result.bingoBonus)
        assertEquals(197, result.totalPoints)
    }

    @Test
    fun `blank tiles score zero even on triple letter squares but word multipliers still apply to the word`() {
        // "?AZ" where '?' is on TL (still 0) + A(1) + Z(10) = 11, with 2x DW (x4) = 44
        val withWildcardChar = ScrabbleWordCalculator.calculate(
            rawWord = "?AZ",
            tileSet = ScrabbleTileSet.ENGLISH,
            letterBonuses = listOf(
                ScrabbleLetterBonus.TRIPLE_LETTER,
                ScrabbleLetterBonus.NONE,
                ScrabbleLetterBonus.NONE
            ),
            doubleWordCount = 2
        )
        assertEquals(11, withWildcardChar.letterBasePoints)
        assertEquals(4, withWildcardChar.wordMultiplier)
        assertEquals(44, withWildcardChar.totalPoints)

        // Same word typed with the represented letter 'J' marked as BLANK bonus
        val withBlankBonus = ScrabbleWordCalculator.calculate(
            rawWord = "JAZ",
            tileSet = ScrabbleTileSet.ENGLISH,
            letterBonuses = listOf(
                ScrabbleLetterBonus.BLANK,
                ScrabbleLetterBonus.NONE,
                ScrabbleLetterBonus.NONE
            ),
            doubleWordCount = 2
        )
        assertEquals(11, withBlankBonus.letterBasePoints)
        assertEquals(44, withBlankBonus.totalPoints)

        // Double Triple Word (x9) + Double Double Word (x4) stack multiplicatively
        val dwPlusTw = ScrabbleWordCalculator.calculate(
            rawWord = "AT", // 1 + 1 = 2
            tileSet = ScrabbleTileSet.ENGLISH,
            doubleWordCount = 1,
            tripleWordCount = 1
        )
        assertEquals(6, dwPlusTw.wordMultiplier)
        assertEquals(12, dwPlusTw.totalPoints)
    }

    @Test
    fun `rack input parser sums language specific tiles and clamps numeric inputs`() {
        // "ÄÖÜ" in German: 6 + 8 + 6 = 20
        assertEquals(20, ScrabbleWordCalculator.parseRackInput("äöü", ScrabbleTileSet.GERMAN))
        // "QÑZ" in Spanish: 5 + 8 + 10 = 23
        assertEquals(23, ScrabbleWordCalculator.parseRackInput("qñz", ScrabbleTileSet.SPANISH))
        // "KWX" in French: 10 + 10 + 10 = 30
        assertEquals(30, ScrabbleWordCalculator.parseRackInput("kwx", ScrabbleTileSet.FRENCH))
        // Negative numeric input clamps to 0; oversized clamps to MAX_RACK_POINTS (100)
        assertEquals(0, ScrabbleWordCalculator.parseRackInput("-12", ScrabbleTileSet.ENGLISH))
        assertEquals(ScrabbleController.MAX_RACK_POINTS, ScrabbleWordCalculator.parseRackInput("250", ScrabbleTileSet.ENGLISH))
    }

    @Test
    fun `six consecutive scoreless turns trigger stalemate and any scoring word resets the streak`() {
        val controller = ScrabbleController()
        controller.startMatch(threePlayerGroup)

        // 5 scoreless turns (passes, swaps, and a 0-point all-blank word play) -> not stalemate yet
        controller.passTurn("p1")
        controller.swapTiles("p2")
        controller.recordPlay("p3", points = 0, word = "??")
        controller.passTurn("p1")
        controller.swapTiles("p2")
        assertEquals(5, controller.match.value!!.consecutiveScorelessTurns)
        assertFalse(controller.match.value!!.isStalemateReached)

        // Scoring play resets consecutive scoreless turns back to 0
        controller.recordPlay("p3", points = 8, word = "DOG")
        assertEquals(0, controller.match.value!!.consecutiveScorelessTurns)
        assertFalse(controller.match.value!!.isStalemateReached)

        // Six new consecutive scoreless turns trigger stalemate and default wentOutPlayer to null
        repeat(2) {
            controller.passTurn("p1")
            controller.swapTiles("p2")
            controller.passTurn("p3")
        }
        assertEquals(6, controller.match.value!!.consecutiveScorelessTurns)
        assertTrue(controller.match.value!!.isStalemateReached)

        controller.openEndGameRacks()
        assertEquals(null, controller.match.value!!.rackDraftWentOutPlayerId)
    }

    @Test
    fun `end game rack settlement is zero sum when someone goes out and can overturn the lead`() {
        val controller = ScrabbleController()
        controller.startMatch(threePlayerGroup)

        // Before racks: p2 leads with 105, p1 has 95, p3 has 90
        controller.recordPlay("p1", points = 95, word = "ZEPHYR")
        controller.recordPlay("p2", points = 105, word = "QUARTZ")
        controller.recordPlay("p3", points = 90, word = "JAZZ")

        controller.openEndGameRacks()
        controller.setWentOutPlayer("p1")
        // Attempt to set remaining rack points on the player who went out is ignored
        controller.setRemainingRackPoints("p1", 10)
        controller.setRemainingRackPoints("p2", 18)
        controller.setRemainingRackPoints("p3", 7)

        val preview = controller.match.value!!.previewRackDeltas()
        assertEquals(25, preview["p1"])  // +(18 + 7)
        assertEquals(-18, preview["p2"]) // -18
        assertEquals(-7, preview["p3"])  // -7
        assertEquals(0, preview.values.sum())

        controller.finalizeMatch()
        val finished = controller.match.value!!
        // Final totals: p1 = 120, p2 = 87, p3 = 83 -> p1 overtakes p2 to win!
        assertEquals(120, finished.totalScore("p1"))
        assertEquals(87, finished.totalScore("p2"))
        assertEquals(83, finished.totalScore("p3"))
        assertEquals(listOf("p1"), finished.winners().map { it.id })
        assertEquals(1, finished.rankOf("p1"))
        assertEquals(2, finished.rankOf("p2"))
        assertEquals(3, finished.rankOf("p3"))
    }

    @Test
    fun `stalemate rack settlement subtracts every players own unplayed tiles and allows negative totals`() {
        val controller = ScrabbleController()
        controller.startMatch(threePlayerGroup)

        controller.recordPlay("p1", points = 10, word = "QI")
        controller.recordPlay("p2", points = 4, word = "AT")
        controller.recordPlay("p3", points = 6, word = "ON")

        controller.openEndGameRacks()
        controller.setWentOutPlayer(null) // stalemate
        controller.setRemainingRackPoints("p1", 15) // 10 - 15 = -5
        controller.setRemainingRackPoints("p2", 9)  // 4 - 9 = -5
        controller.setRemainingRackPoints("p3", 20) // 6 - 20 = -14
        controller.finalizeMatch()

        val finished = controller.match.value!!
        assertEquals(-5, finished.totalScore("p1"))
        assertEquals(-5, finished.totalScore("p2"))
        assertEquals(-14, finished.totalScore("p3"))
        assertEquals(setOf("p1", "p2"), finished.winners().map { it.id }.toSet())

        // Completed match record sums all rounds + rack adjustment round to exact finalScores
        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 2000L)!!
        assertEquals(setOf("p1", "p2"), record.winnerIds.toSet())
        record.players.forEach { player ->
            val sumOfRounds = record.rounds.sumOf { it.deltas[player.id] ?: 0 }
            assertEquals(record.finalScores[player.id], sumOfRounds)
        }
    }
}
