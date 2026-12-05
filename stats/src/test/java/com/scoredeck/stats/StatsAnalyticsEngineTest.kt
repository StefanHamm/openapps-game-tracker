package com.scoredeck.stats

import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.GameStatHighlight
import com.scoredeck.core.stats.HighlightTone
import com.scoredeck.core.stats.MatchRoundSnapshot
import com.scoredeck.core.stats.MatchScoreKind
import com.scoredeck.stats.analytics.MatchHighlightKind
import com.scoredeck.stats.analytics.PlayerSortOption
import com.scoredeck.stats.analytics.StatsAnalyticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsAnalyticsEngineTest {

    private val alex = Player(id = "p1", name = "Alex", colorHex = 0xFF4F46E5)
    private val maya = Player(id = "p2", name = "Maya", colorHex = 0xFF059669)
    private val leo = Player(id = "p3", name = "Leo", colorHex = 0xFFD97706)

    @Test
    fun analyzeMatch_computesCumulativeSeriesLeadChangesComebackAndRocket() {
        // Round 1: Alex 40 (#1), Maya 10 (#2), Leo 5 (#3)
        // Round 2: Alex 5 (45 #1), Maya 15 (25 #2), Leo 25 (30 #2->#2) -> Actually Leo 30 (#2), Maya 25 (#3)
        // Round 3: Alex 0 (45 #2), Maya 35 (60 #1 - Rocket #3 -> #1!), Leo 5 (35 #3)
        // Round 4: Alex 30 (75 #1 - Lead change #2), Maya 10 (70 #2), Leo 10 (45 #3)
        // Round 5: Alex 0 (75 #2), Maya 10 (80 #1 - Lead change #3, Comeback from 30 behind R1, Close Call by 5!)
        val match = CompletedMatchRecord(
            id = "m-comeback",
            gameId = "flip7",
            gameTitle = "Flip 7",
            groupName = "Friday Crew",
            completedAtEpochMs = 1_000L,
            targetScore = 80,
            lowestScoreWins = false,
            players = listOf(alex, maya, leo),
            rounds = listOf(
                MatchRoundSnapshot(1, mapOf("p1" to 40, "p2" to 10, "p3" to 5)),
                MatchRoundSnapshot(2, mapOf("p1" to 5, "p2" to 15, "p3" to 25)),
                MatchRoundSnapshot(3, mapOf("p1" to 0, "p2" to 35, "p3" to 5)),
                MatchRoundSnapshot(4, mapOf("p1" to 30, "p2" to 10, "p3" to 10)),
                MatchRoundSnapshot(5, mapOf("p1" to 0, "p2" to 10, "p3" to 10))
            ),
            finalScores = mapOf("p1" to 75, "p2" to 80, "p3" to 55),
            winnerIds = listOf("p2"),
            extraHighlights = listOf(
                GameStatHighlight("custom1", "Flip 7!", "Maya", "1 round with 7 cards", HighlightTone.SECONDARY)
            )
        )

        val analysis = StatsAnalyticsEngine.analyzeMatch(match)

        // Cumulative curve check for Maya (winner, rank 1)
        val mayaSeries = analysis.series.first { it.player.id == "p2" }
        assertEquals(listOf(0, 10, 25, 60, 70, 80), mayaSeries.cumulativePoints)
        assertEquals(1, mayaSeries.finalRank)
        assertEquals(35, mayaSeries.bestRoundDelta)

        // Lead changes: Alex -> Maya (R3) -> Alex (R4) -> Maya (R5) = 3
        assertEquals(3, analysis.leadChanges)

        val kinds = analysis.highlights.map { it.kind }.toSet()
        assertTrue(MatchHighlightKind.BEST_ROUND in kinds)
        assertTrue(MatchHighlightKind.COMEBACK in kinds)
        assertTrue(MatchHighlightKind.CLOSE_CALL in kinds)
        assertTrue(MatchHighlightKind.THRILLER in kinds)
        assertTrue(MatchHighlightKind.ROCKET in kinds)
        assertTrue(MatchHighlightKind.HOT_STREAK in kinds)
        assertTrue(MatchHighlightKind.CUSTOM in kinds)

        val comeback = analysis.highlights.first { it.kind == MatchHighlightKind.COMEBACK }
        assertEquals("Maya", comeback.playerName)
        assertEquals(30, comeback.primaryValue)
        assertEquals(1, comeback.secondaryValue)

        val closeCall = analysis.highlights.first { it.kind == MatchHighlightKind.CLOSE_CALL }
        assertEquals(5, closeCall.primaryValue)
    }

    @Test
    fun analyzeMatch_detectsStartToFinishAndRespectsLowestScoreWins() {
        val match = CompletedMatchRecord(
            id = "m-low-wins",
            gameId = "skyjo",
            gameTitle = "Skyjo",
            groupName = "Family",
            completedAtEpochMs = 2_000L,
            targetScore = 100,
            lowestScoreWins = true,
            players = listOf(alex, maya),
            rounds = listOf(
                MatchRoundSnapshot(1, mapOf("p1" to 4, "p2" to 18)),
                MatchRoundSnapshot(2, mapOf("p1" to -2, "p2" to 14)),
                MatchRoundSnapshot(3, mapOf("p1" to 6, "p2" to 22))
            ),
            finalScores = mapOf("p1" to 8, "p2" to 54),
            winnerIds = listOf("p1")
        )

        val analysis = StatsAnalyticsEngine.analyzeMatch(match)
        assertEquals("p1", analysis.series.first().player.id)
        assertEquals(1, analysis.series.first().finalRank)
        assertEquals(0, analysis.leadChanges)

        val startToFinish = analysis.highlights.firstOrNull { it.kind == MatchHighlightKind.START_TO_FINISH }
        assertNotNull(startToFinish)
        assertEquals("Alex", startToFinish!!.playerName)
        assertEquals(3, startToFinish.primaryValue)

        val bestRound = analysis.highlights.first { it.kind == MatchHighlightKind.BEST_ROUND }
        assertEquals(-2, bestRound.primaryValue)
    }

    @Test
    fun crossGameAggregation_unifiesPlayersByNameAcrossGamesAndGroups() {
        val alexDifferentId = Player(id = "p-other-group", name = "  alex ", colorHex = 0xFFE11D48)

        val m1 = CompletedMatchRecord(
            id = "m1",
            gameId = "flip7",
            gameTitle = "Flip 7",
            groupName = "Group A",
            completedAtEpochMs = 1000L,
            players = listOf(alex, maya),
            rounds = listOf(MatchRoundSnapshot(1, mapOf("p1" to 210, "p2" to 180))),
            finalScores = mapOf("p1" to 210, "p2" to 180),
            winnerIds = listOf("p1")
        )
        val m2 = CompletedMatchRecord(
            id = "m2",
            gameId = "template",
            gameTitle = "Quick Score",
            groupName = "Group B",
            completedAtEpochMs = 2000L,
            players = listOf(alexDifferentId, maya),
            rounds = listOf(MatchRoundSnapshot(1, mapOf("p-other-group" to 105, "p2" to 90))),
            finalScores = mapOf("p-other-group" to 105, "p2" to 90),
            winnerIds = listOf("p-other-group")
        )

        val overview = StatsAnalyticsEngine.computeGlobalOverview(listOf(m1, m2))
        assertEquals(2, overview.totalMatches)
        assertEquals(2, overview.uniquePlayers)
        assertEquals(2, overview.gameBreakdowns.size)
        assertEquals(210, overview.highestScore?.value)
        assertEquals("Alex", overview.highestScore?.playerName)

        val players = StatsAnalyticsEngine.computePlayerSummaries(listOf(m1, m2), PlayerSortOption.MOST_WINS)
        assertEquals(2, players.size)
        val alexSummary = players.first()
        assertEquals(2, alexSummary.gamesPlayed)
        assertEquals(2, alexSummary.wins)
        assertEquals(100, alexSummary.winRatePercent)
        assertEquals(2, alexSummary.currentWinStreak)
        assertEquals(2, alexSummary.bestWinStreak)
        assertEquals(2, alexSummary.perGameStats.size)
        assertEquals(listOf(210, 105), alexSummary.recentScoreTrend)

        // Filtering by a single game isolates stats cleanly
        val flip7Only = StatsAnalyticsEngine.filterMatches(listOf(m1, m2), gameId = "flip7")
        assertEquals(1, flip7Only.size)
        assertEquals("m1", flip7Only.first().id)
    }

    @Test
    fun groupFilteringAndBreakdowns_normalizeCaseAndCombineWithGameAndPlayerFilters() {
        val m1 = CompletedMatchRecord(
            id = "m1",
            gameId = "flip7",
            gameTitle = "Flip 7",
            groupName = "Friday Crew",
            completedAtEpochMs = 3_000L,
            players = listOf(alex, maya),
            rounds = listOf(
                MatchRoundSnapshot(1, mapOf("p1" to 40, "p2" to 20)),
                MatchRoundSnapshot(2, mapOf("p1" to 30, "p2" to 25))
            ),
            finalScores = mapOf("p1" to 70, "p2" to 45),
            winnerIds = listOf("p1")
        )
        val m2 = CompletedMatchRecord(
            id = "m2",
            gameId = "wizard",
            gameTitle = "Wizard",
            groupName = "  friday crew ",
            completedAtEpochMs = 2_000L,
            players = listOf(alex, leo),
            rounds = listOf(MatchRoundSnapshot(1, mapOf("p1" to 30, "p3" to 50))),
            finalScores = mapOf("p1" to 30, "p3" to 50),
            winnerIds = listOf("p3")
        )
        val m3 = CompletedMatchRecord(
            id = "m3",
            gameId = "flip7",
            gameTitle = "Flip 7",
            groupName = "Family",
            completedAtEpochMs = 1_000L,
            players = listOf(maya, leo),
            rounds = listOf(MatchRoundSnapshot(1, mapOf("p2" to 90, "p3" to 60))),
            finalScores = mapOf("p2" to 90, "p3" to 60),
            winnerIds = listOf("p2")
        )
        val blankGroupMatch = CompletedMatchRecord(
            id = "m4",
            gameId = "flip7",
            gameTitle = "Flip 7",
            groupName = "   ",
            completedAtEpochMs = 500L,
            players = listOf(alex, maya),
            rounds = listOf(MatchRoundSnapshot(1, mapOf("p1" to 10, "p2" to 20))),
            finalScores = mapOf("p1" to 10, "p2" to 20),
            winnerIds = listOf("p2")
        )

        val allMatches = listOf(m1, m2, m3, blankGroupMatch)

        // availableGroups normalizes case/whitespace, ignores blank names, and sorts alphabetically
        val groups = StatsAnalyticsEngine.availableGroups(allMatches)
        assertEquals(listOf("family" to "Family", "friday crew" to "Friday Crew"), groups)

        // Filter by group alone
        val fridayOnly = StatsAnalyticsEngine.filterMatches(allMatches, groupKey = "friday crew")
        assertEquals(listOf("m1", "m2"), fridayOnly.map { it.id })

        // Combine group + game filters
        val fridayFlip7 = StatsAnalyticsEngine.filterMatches(
            allMatches,
            gameId = "flip7",
            groupKey = "friday crew"
        )
        assertEquals(listOf("m1"), fridayFlip7.map { it.id })

        // Combine group + player filters
        val familyMaya = StatsAnalyticsEngine.filterMatches(
            allMatches,
            playerKey = "maya",
            groupKey = "family"
        )
        assertEquals(listOf("m3"), familyMaya.map { it.id })

        // Impossible game + group combination returns empty cleanly
        val familyWizard = StatsAnalyticsEngine.filterMatches(
            allMatches,
            gameId = "wizard",
            groupKey = "family"
        )
        assertTrue(familyWizard.isEmpty())

        // Global overview computes groupBreakdowns sorted by match count desc
        val overview = StatsAnalyticsEngine.computeGlobalOverview(listOf(m1, m2, m3))
        assertEquals(2, overview.groupBreakdowns.size)
        val firstGroup = overview.groupBreakdowns[0]
        assertEquals("friday crew", firstGroup.groupKey)
        assertEquals("Friday Crew", firstGroup.groupName)
        assertEquals(2, firstGroup.matchesPlayed)
        assertEquals(3, firstGroup.totalRounds)
        assertEquals(3, firstGroup.uniquePlayers)

        val secondGroup = overview.groupBreakdowns[1]
        assertEquals("family", secondGroup.groupKey)
        assertEquals(1, secondGroup.matchesPlayed)
        assertEquals("Maya", secondGroup.topWinnerName)
        assertEquals(1, secondGroup.topWinnerWins)
    }

    @Test
    fun commanderLife_tracksChangesFromOpeningAndDoesNotRankADeadPlayerFirst() {
        val commander = CompletedMatchRecord(
            id = "cmd",
            gameId = "commander",
            gameTitle = "MTG Commander",
            groupName = "Pod",
            completedAtEpochMs = 5_000L,
            players = listOf(alex, maya),
            rounds = listOf(
                MatchRoundSnapshot(1, mapOf("p1" to -6, "p2" to 0)),
                MatchRoundSnapshot(2, mapOf("p1" to 4, "p2" to -40))
            ),
            finalScores = mapOf("p1" to 38, "p2" to 0),
            winnerIds = listOf("p1"),
            openingScores = mapOf("p1" to 40, "p2" to 40),
            scoreKind = MatchScoreKind.RUNNING_TOTAL,
            placementRanks = mapOf("p1" to 1, "p2" to 2)
        )

        val analysis = StatsAnalyticsEngine.analyzeMatch(commander)
        val alexSeries = analysis.series.first()
        assertEquals("p1", alexSeries.player.id)
        assertEquals(1, alexSeries.finalRank)
        assertEquals(listOf(40, 34, 38), alexSeries.cumulativePoints)
        assertEquals(4, alexSeries.bestRoundDelta)
        assertFalse(analysis.highlights.any { it.kind == MatchHighlightKind.CLOSE_CALL })
        val biggestGain = analysis.highlights.first { it.kind == MatchHighlightKind.BEST_ROUND }
        assertEquals(4, biggestGain.primaryValue)
        assertEquals(2, biggestGain.secondaryValue)

        val flip7 = CompletedMatchRecord(
            id = "flip",
            gameId = "flip7",
            gameTitle = "Flip 7",
            groupName = "Pod",
            completedAtEpochMs = 6_000L,
            players = listOf(alex, maya),
            rounds = listOf(MatchRoundSnapshot(1, mapOf("p1" to 210, "p2" to 180))),
            finalScores = mapOf("p1" to 210, "p2" to 180),
            winnerIds = listOf("p1")
        )

        val mixed = StatsAnalyticsEngine.computeGlobalOverview(listOf(commander, flip7))
        assertFalse(mixed.lifeStatsOnly)
        assertEquals(210, mixed.highestScore?.value)
        assertEquals(210, mixed.bestSingleRound?.value)

        val lifeOnly = StatsAnalyticsEngine.computeGlobalOverview(listOf(commander))
        assertTrue(lifeOnly.lifeStatsOnly)
        assertEquals(38, lifeOnly.highestScore?.value)
        assertEquals("Alex", lifeOnly.highestScore?.playerName)
        assertEquals(4, lifeOnly.bestSingleRound?.value)

        val mixedPlayers = StatsAnalyticsEngine.computePlayerSummaries(listOf(commander, flip7))
        val alexMixed = mixedPlayers.first { it.playerKey == "alex" }
        assertFalse(alexMixed.tracksLife)
        assertEquals(210, alexMixed.bestFinalScore)
        assertEquals(210.0, alexMixed.avgFinalScore, 0.01)
        assertEquals(listOf(210), alexMixed.recentScoreTrend)
        val commanderRow = alexMixed.perGameStats.first { it.gameId == "commander" }
        assertTrue(commanderRow.tracksLife)
        assertEquals(38, commanderRow.bestScore)

        val lifePlayers = StatsAnalyticsEngine.computePlayerSummaries(listOf(commander))
        val alexLife = lifePlayers.first { it.playerKey == "alex" }
        assertTrue(alexLife.tracksLife)
        assertEquals(38, alexLife.bestFinalScore)
        assertEquals(4, alexLife.bestSingleRound)
        assertEquals(1, alexLife.podiums)
    }
}
