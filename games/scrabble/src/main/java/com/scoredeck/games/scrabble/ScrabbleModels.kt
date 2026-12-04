package com.scoredeck.games.scrabble

import com.scoredeck.core.model.CastPlayerScore
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.GameStatHighlight
import com.scoredeck.core.stats.HighlightTone
import com.scoredeck.core.stats.MatchRoundSnapshot
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
data class ScrabblePlayer(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player): ScrabblePlayer =
            ScrabblePlayer(id = player.id, name = player.name, colorHex = player.colorHex)
    }
}

/**
 * Official regional Scrabble letter-value editions used by the built-in Word Calculator
 * and end-game rack letter-sum helper.
 */
@Serializable
enum class ScrabbleTileSet(
    val code: String,
    val totalTileCount: Int,
    val letterValues: Map<Char, Int>
) {
    ENGLISH(
        code = "EN",
        totalTileCount = 100,
        letterValues = mapOf(
            'A' to 1, 'B' to 3, 'C' to 3, 'D' to 2, 'E' to 1, 'F' to 4, 'G' to 2,
            'H' to 4, 'I' to 1, 'J' to 8, 'K' to 5, 'L' to 1, 'M' to 3, 'N' to 1,
            'O' to 1, 'P' to 3, 'Q' to 10, 'R' to 1, 'S' to 1, 'T' to 1, 'U' to 1,
            'V' to 4, 'W' to 4, 'X' to 8, 'Y' to 4, 'Z' to 10
        )
    ),
    GERMAN(
        code = "DE",
        totalTileCount = 102,
        letterValues = mapOf(
            'A' to 1, 'B' to 3, 'C' to 4, 'D' to 1, 'E' to 1, 'F' to 4, 'G' to 2,
            'H' to 2, 'I' to 1, 'J' to 6, 'K' to 4, 'L' to 2, 'M' to 3, 'N' to 1,
            'O' to 2, 'P' to 4, 'Q' to 10, 'R' to 1, 'S' to 1, 'T' to 1, 'U' to 1,
            'V' to 6, 'W' to 3, 'X' to 8, 'Y' to 10, 'Z' to 3,
            'Ä' to 6, 'Ö' to 8, 'Ü' to 6
        )
    ),
    SPANISH(
        code = "ES",
        totalTileCount = 100,
        letterValues = mapOf(
            'A' to 1, 'B' to 3, 'C' to 3, 'D' to 2, 'E' to 1, 'F' to 4, 'G' to 2,
            'H' to 4, 'I' to 1, 'J' to 8, 'K' to 8, 'L' to 1, 'M' to 3, 'N' to 1,
            'Ñ' to 8, 'O' to 1, 'P' to 3, 'Q' to 5, 'R' to 1, 'S' to 1, 'T' to 1,
            'U' to 1, 'V' to 4, 'W' to 8, 'X' to 8, 'Y' to 4, 'Z' to 10
        )
    ),
    FRENCH(
        code = "FR",
        totalTileCount = 102,
        letterValues = mapOf(
            'A' to 1, 'B' to 3, 'C' to 3, 'D' to 2, 'E' to 1, 'F' to 4, 'G' to 2,
            'H' to 4, 'I' to 1, 'J' to 8, 'K' to 10, 'L' to 1, 'M' to 2, 'N' to 1,
            'O' to 1, 'P' to 3, 'Q' to 8, 'R' to 1, 'S' to 1, 'T' to 1, 'U' to 1,
            'V' to 4, 'W' to 10, 'X' to 10, 'Y' to 10, 'Z' to 10
        )
    );

    fun letterValue(char: Char): Int {
        val upper = char.uppercaseChar()
        return letterValues[upper] ?: 0
    }

    /** Sums the face value of all recognized letters in [letters] (ignoring blanks/punctuation). */
    fun sumLetters(letters: String): Int =
        letters.sumOf { ch -> letterValue(ch) }

    companion object {
        fun fromLanguageCode(language: String?): ScrabbleTileSet = when (language?.lowercase(Locale.ROOT)) {
            "de" -> GERMAN
            "es" -> SPANISH
            "fr" -> FRENCH
            else -> ENGLISH
        }
    }
}

enum class ScrabbleLetterBonus(val multiplier: Int, val shortLabel: String) {
    NONE(1, ""),
    DOUBLE_LETTER(2, "DL"),
    TRIPLE_LETTER(3, "TL"),
    BLANK(0, "0");

    fun next(): ScrabbleLetterBonus = when (this) {
        NONE -> DOUBLE_LETTER
        DOUBLE_LETTER -> TRIPLE_LETTER
        TRIPLE_LETTER -> BLANK
        BLANK -> NONE
    }
}

data class ScrabbleWordBreakdown(
    val normalizedWord: String,
    val letterBasePoints: Int,
    val wordMultiplier: Int,
    val mainWordPoints: Int,
    val crossWordPoints: Int,
    val bingoBonus: Int,
    val totalPoints: Int
)

object ScrabbleWordCalculator {

    /** Filters raw input to uppercase letter characters (plus '?' / '*' for explicit blank tiles). */
    fun sanitizeWordInput(raw: String): String =
        raw.trim()
            .uppercase(Locale.ROOT)
            .filter { it.isLetter() || it == '?' || it == '*' }
            .take(ScrabbleController.MAX_WORD_LENGTH)

    /**
     * Parses a rack settlement input string:
     * - If digits only (e.g. "14"), returns that integer directly.
     * - Otherwise sums the Scrabble tile face values of any letters entered (e.g. "QRT" -> 12 in EN).
     */
    fun parseRackInput(raw: String, tileSet: ScrabbleTileSet): Int {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0
        trimmed.toIntOrNull()?.let { numeric ->
            return numeric.coerceIn(0, ScrabbleController.MAX_RACK_POINTS)
        }
        return tileSet.sumLetters(trimmed).coerceIn(0, ScrabbleController.MAX_RACK_POINTS)
    }

    fun calculate(
        rawWord: String,
        tileSet: ScrabbleTileSet,
        letterBonuses: List<ScrabbleLetterBonus> = emptyList(),
        doubleWordCount: Int = 0,
        tripleWordCount: Int = 0,
        crossWordPoints: Int = 0,
        isBingo: Boolean = false
    ): ScrabbleWordBreakdown {
        val word = sanitizeWordInput(rawWord)
        var letterBase = 0
        word.forEachIndexed { index, ch ->
            val bonus = letterBonuses.getOrElse(index) { ScrabbleLetterBonus.NONE }
            val faceValue = if (ch == '?' || ch == '*') 0 else tileSet.letterValue(ch)
            letterBase += faceValue * bonus.multiplier
        }

        val safeDw = doubleWordCount.coerceIn(0, 2)
        val safeTw = tripleWordCount.coerceIn(0, 2)
        var wordMultiplier = 1
        repeat(safeDw) { wordMultiplier *= 2 }
        repeat(safeTw) { wordMultiplier *= 3 }

        val mainWord = letterBase * wordMultiplier
        val safeCross = crossWordPoints.coerceIn(0, ScrabbleController.MAX_SINGLE_TURN_POINTS)
        val bingo = if (isBingo) ScrabbleController.BINGO_BONUS else 0
        val total = (mainWord + safeCross + bingo).coerceIn(0, ScrabbleController.MAX_SINGLE_TURN_POINTS)

        return ScrabbleWordBreakdown(
            normalizedWord = word,
            letterBasePoints = letterBase,
            wordMultiplier = wordMultiplier,
            mainWordPoints = mainWord,
            crossWordPoints = safeCross,
            bingoBonus = bingo,
            totalPoints = total
        )
    }
}

@Serializable
enum class ScrabbleTurnKind {
    WORD,
    PASS,
    SWAP
}

@Serializable
data class ScrabbleTurnRecord(
    val turnNumber: Int,
    val roundNumber: Int,
    val playerId: String,
    val kind: ScrabbleTurnKind,
    val word: String = "",
    val points: Int = 0,
    val isBingo: Boolean = false
)

@Serializable
enum class ScrabbleMatchPhase {
    PLAYING,
    END_GAME_RACKS,
    FINISHED
}

@Serializable
data class ScrabbleRackAdjustment(
    val wentOutPlayerId: String? = null,
    val remainingRackPoints: Map<String, Int> = emptyMap(),
    val appliedDeltas: Map<String, Int> = emptyMap()
)

@Serializable
data class ScrabbleMatch(
    val groupName: String,
    val tileSet: ScrabbleTileSet = ScrabbleTileSet.ENGLISH,
    val players: List<ScrabblePlayer>,
    val activePlayerIndex: Int = 0,
    val turns: List<ScrabbleTurnRecord> = emptyList(),
    val phase: ScrabbleMatchPhase = ScrabbleMatchPhase.PLAYING,
    val rackDraftWentOutPlayerId: String? = null,
    val rackDraftPoints: Map<String, Int> = emptyMap(),
    val finalRackAdjustment: ScrabbleRackAdjustment? = null
) {
    val isFinished: Boolean
        get() = phase == ScrabbleMatchPhase.FINISHED

    val isEndGameRacks: Boolean
        get() = phase == ScrabbleMatchPhase.END_GAME_RACKS

    val activePlayer: ScrabblePlayer?
        get() = players.getOrNull(activePlayerIndex.coerceIn(0, (players.size - 1).coerceAtLeast(0)))

    val activePlayerId: String?
        get() = activePlayer?.id

    val turnCount: Int
        get() = turns.size

    val currentRoundNumber: Int
        get() = if (players.isEmpty()) {
            1
        } else if (isFinished && turns.isNotEmpty()) {
            turns.last().roundNumber
        } else {
            (turns.size / players.size) + 1
        }

    /**
     * Players with no turn in the open round. Empty when the round has not started
     * or when every seat in the round has already been played.
     */
    fun playersMissingCurrentRound(): List<ScrabblePlayer> {
        if (players.isEmpty() || turns.isEmpty() || turns.size % players.size == 0) return emptyList()
        val played = turns.filter { it.roundNumber == currentRoundNumber }.map { it.playerId }.toSet()
        return players.filter { it.id !in played }
    }

    val canUndo: Boolean
        get() = phase != ScrabbleMatchPhase.PLAYING || turns.isNotEmpty()

    val consecutiveScorelessTurns: Int
        get() {
            var count = 0
            for (i in turns.lastIndex downTo 0) {
                val turn = turns[i]
                if (turn.kind == ScrabbleTurnKind.PASS || turn.kind == ScrabbleTurnKind.SWAP || turn.points == 0) {
                    count += 1
                } else {
                    break
                }
            }
            return count
        }

    val isStalemateReached: Boolean
        get() = !isFinished && consecutiveScorelessTurns >= ScrabbleController.STALEMATE_SCORELESS_TURNS

    fun playScore(playerId: String): Int =
        turns.asSequence().filter { it.playerId == playerId }.sumOf { it.points }

    fun rackDelta(playerId: String): Int =
        finalRackAdjustment?.appliedDeltas?.get(playerId) ?: 0

    fun totalScore(playerId: String): Int =
        playScore(playerId) + rackDelta(playerId)

    fun lastTurnOf(playerId: String): ScrabbleTurnRecord? =
        turns.lastOrNull { it.playerId == playerId }

    fun wordCount(playerId: String): Int =
        turns.count { it.playerId == playerId && it.kind == ScrabbleTurnKind.WORD }

    fun bingoCount(playerId: String): Int =
        turns.count { it.playerId == playerId && it.kind == ScrabbleTurnKind.WORD && it.isBingo }

    fun bestTurn(playerId: String): ScrabbleTurnRecord? =
        turns.filter { it.playerId == playerId && it.kind == ScrabbleTurnKind.WORD }
            .maxByOrNull { it.points }

    /**
     * Computes official Scrabble end-game rack adjustments from the current draft:
     * - If a player went out (`wentOutPlayerId != null`): each other player subtracts their
     *   remaining tile values, and the player who went out adds the sum of all opponents' tiles.
     * - If no one went out (stalemate): every player subtracts their own remaining tile values.
     */
    fun previewRackDeltas(): Map<String, Int> {
        val wentOut = rackDraftWentOutPlayerId?.takeIf { id -> players.any { it.id == id } }
        return if (wentOut != null) {
            var bonusForWinner = 0
            val map = mutableMapOf<String, Int>()
            players.forEach { player ->
                if (player.id != wentOut) {
                    val rem = (rackDraftPoints[player.id] ?: 0).coerceAtLeast(0)
                    map[player.id] = -rem
                    bonusForWinner += rem
                }
            }
            map[wentOut] = bonusForWinner
            map
        } else {
            players.associate { player ->
                val rem = (rackDraftPoints[player.id] ?: 0).coerceAtLeast(0)
                player.id to -rem
            }
        }
    }

    fun hasAnyRecordedProgress(): Boolean =
        turns.isNotEmpty() || finalRackAdjustment != null

    fun rankedPlayers(): List<ScrabblePlayer> =
        players.sortedWith(
            compareByDescending<ScrabblePlayer> { totalScore(it.id) }
                .thenByDescending { playScore(it.id) }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )

    fun rankOf(playerId: String): Int {
        val myScore = totalScore(playerId)
        return 1 + players.count { totalScore(it.id) > myScore }
    }

    fun leaderIds(): Set<String> {
        if (players.isEmpty() || !hasAnyRecordedProgress()) return emptySet()
        val maxScore = players.maxOf { totalScore(it.id) }
        return players.filter { totalScore(it.id) == maxScore }.map { it.id }.toSet()
    }

    fun winners(): List<ScrabblePlayer> {
        if (!isFinished || players.isEmpty()) return emptyList()
        val maxScore = players.maxOf { totalScore(it.id) }
        return rankedPlayers().filter { totalScore(it.id) == maxScore }
    }

    fun recentTurnsForTv(limit: Int = 8): List<ScrabbleTurnRecord> =
        turns.takeLast(limit).asReversed()

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val leaders = leaderIds()
        return CastScoreboardState(
            gameTitle = gameTitle,
            groupName = groupName,
            roundNumber = currentRoundNumber,
            targetScore = null,
            rankedScores = rankedPlayers().map { player ->
                val lastDelta = when {
                    isFinished && finalRackAdjustment != null -> rackDelta(player.id)
                    else -> lastTurnOf(player.id)?.points
                }
                CastPlayerScore(
                    player = player.toCorePlayer(),
                    score = totalScore(player.id),
                    roundDelta = lastDelta,
                    isLeader = player.id in leaders
                )
            }
        )
    }

    fun toMatchRecord(
        gameTitle: String,
        completedAtEpochMs: Long,
        isLive: Boolean
    ): CompletedMatchRecord? {
        if (players.isEmpty()) return null
        if (!isLive && !hasAnyRecordedProgress()) return null

        val turnsByRound = turns.groupBy { it.roundNumber }.toSortedMap()
        val roundSnapshots = mutableListOf<MatchRoundSnapshot>()

        if (turnsByRound.isEmpty()) {
            roundSnapshots += MatchRoundSnapshot(
                roundNumber = 1,
                deltas = players.associate { it.id to 0 },
                tags = emptyMap()
            )
        } else {
            turnsByRound.forEach { (roundNum, roundTurns) ->
                val deltas = players.associate { p ->
                    p.id to roundTurns.filter { it.playerId == p.id }.sumOf { it.points }
                }
                val tags = players.associate { p ->
                    val pTurns = roundTurns.filter { it.playerId == p.id }
                    val list = buildList {
                        if (pTurns.any { it.isBingo }) add("bingo")
                        if (pTurns.any { it.kind == ScrabbleTurnKind.PASS }) add("pass")
                        if (pTurns.any { it.kind == ScrabbleTurnKind.SWAP }) add("swap")
                    }
                    p.id to list
                }.filterValues { it.isNotEmpty() }

                roundSnapshots += MatchRoundSnapshot(
                    roundNumber = roundNum,
                    deltas = deltas,
                    tags = tags
                )
            }
        }

        val rackAdj = finalRackAdjustment
        if (rackAdj != null && rackAdj.appliedDeltas.values.any { it != 0 }) {
            val rackRoundNum = (roundSnapshots.maxOfOrNull { it.roundNumber } ?: 0) + 1
            val rackTags = players.associate { p ->
                val delta = rackAdj.appliedDeltas[p.id] ?: 0
                val list = buildList {
                    if (delta > 0) add("rack_bonus")
                    if (delta < 0) add("rack_penalty")
                }
                p.id to list
            }.filterValues { it.isNotEmpty() }

            roundSnapshots += MatchRoundSnapshot(
                roundNumber = rackRoundNum,
                deltas = players.associate { it.id to (rackAdj.appliedDeltas[it.id] ?: 0) },
                tags = rackTags
            )
        }

        val finalScores = players.associate { it.id to totalScore(it.id) }
        val winnerIds = if (hasAnyRecordedProgress()) {
            val maxScore = finalScores.values.maxOrNull() ?: 0
            players.filter { (finalScores[it.id] ?: 0) == maxScore }.map { it.id }
        } else {
            emptyList()
        }

        return CompletedMatchRecord(
            gameId = ScrabbleController.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = null,
            lowestScoreWins = false,
            players = players.map { it.toCorePlayer() },
            rounds = roundSnapshots,
            finalScores = finalScores,
            winnerIds = winnerIds,
            extraHighlights = computeScrabbleHighlights(),
            isLive = isLive
        )
    }

    private fun computeScrabbleHighlights(): List<GameStatHighlight> {
        val wordTurns = turns.filter { it.kind == ScrabbleTurnKind.WORD && it.points > 0 }
        if (wordTurns.isEmpty() && finalRackAdjustment == null) return emptyList()

        val highlights = mutableListOf<GameStatHighlight>()
        val playerById = players.associateBy { it.id }

        // 1. Best Word — highest scoring single play
        val topPlay = wordTurns.maxByOrNull { it.points }
        if (topPlay != null) {
            val pName = playerById[topPlay.playerId]?.name
            val detail = if (topPlay.word.isNotBlank()) {
                "\"${topPlay.word}\" for +${topPlay.points} pts"
            } else {
                "+${topPlay.points} pts on turn ${topPlay.turnNumber}"
            }
            highlights += GameStatHighlight(
                id = "scrabble_best_word",
                title = "Best Play",
                playerName = pName,
                detail = detail,
                tone = HighlightTone.PRIMARY
            )
        }

        // 2. Bingo Master — most 7-tile Bingos (>= 1)
        val bingoCounts = players.associateWith { p -> bingoCount(p.id) }
        val topBingo = bingoCounts.maxByOrNull { it.value }
        if (topBingo != null && topBingo.value >= 1) {
            val bonusTotal = topBingo.value * ScrabbleController.BINGO_BONUS
            val noun = if (topBingo.value == 1) "bingo" else "bingos"
            highlights += GameStatHighlight(
                id = "scrabble_bingo_master",
                title = "Bingo Master",
                playerName = topBingo.key.name,
                detail = "${topBingo.value} $noun (+$bonusTotal bonus)",
                tone = HighlightTone.TERTIARY
            )
        }

        // 3. Wordsmith — longest recorded word (>= 5 letters)
        val longestTurn = wordTurns
            .filter { it.word.length >= 5 }
            .maxWithOrNull(compareBy<ScrabbleTurnRecord> { it.word.length }.thenBy { it.points })
        if (longestTurn != null) {
            highlights += GameStatHighlight(
                id = "scrabble_longest_word",
                title = "Wordsmith",
                playerName = playerById[longestTurn.playerId]?.name,
                detail = "\"${longestTurn.word}\" (${longestTurn.word.length} letters)",
                tone = HighlightTone.SECONDARY
            )
        }

        // 4. Sharpest Average — highest avg points per word (>= 3 word plays)
        val avgStats = players.mapNotNull { p ->
            val pWords = wordTurns.filter { it.playerId == p.id }
            if (pWords.size < 3) return@mapNotNull null
            val avg = pWords.sumOf { it.points }.toDouble() / pWords.size.toDouble()
            Triple(p, avg, pWords.size)
        }
        val topAvg = avgStats.maxByOrNull { it.second }
        if (topAvg != null) {
            val rounded = (topAvg.second * 10.0).roundToInt() / 10.0
            highlights += GameStatHighlight(
                id = "scrabble_highest_avg",
                title = "Sharpest Average",
                playerName = topAvg.first.name,
                detail = "$rounded pts/word (${topAvg.third} plays)",
                tone = HighlightTone.SECONDARY
            )
        }

        // 5. Clean Sweep — went out and collected opponents' rack points
        val rackAdj = finalRackAdjustment
        if (rackAdj?.wentOutPlayerId != null) {
            val bonus = rackAdj.appliedDeltas[rackAdj.wentOutPlayerId] ?: 0
            val pName = playerById[rackAdj.wentOutPlayerId]?.name
            if (pName != null && bonus > 0) {
                highlights += GameStatHighlight(
                    id = "scrabble_went_out",
                    title = "Clean Sweep",
                    playerName = pName,
                    detail = "Went out (+$bonus rack bonus)",
                    tone = HighlightTone.TERTIARY
                )
            }
        }

        return highlights
    }
}

@Serializable
enum class ScrabbleActionType {
    RECORD_PLAY,
    PASS_TURN,
    SWAP_TILES,
    SELECT_ACTIVE_PLAYER,
    UNDO_LAST_TURN,
    OPEN_END_GAME,
    CANCEL_END_GAME,
    SET_WENT_OUT_PLAYER,
    SET_REMAINING_RACK,
    FINALIZE_GAME,
    REMATCH
}

@Serializable
data class ScrabbleRemoteAction(
    val type: ScrabbleActionType,
    val playerId: String? = null,
    val points: Int? = null,
    val word: String? = null,
    val isBingo: Boolean = false
)

object ScrabbleSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: ScrabbleMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): ScrabbleMatch? =
        runCatching { json.decodeFromString<ScrabbleMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: ScrabbleRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): ScrabbleRemoteAction? =
        runCatching { json.decodeFromString<ScrabbleRemoteAction>(actionJson) }.getOrNull()
}
