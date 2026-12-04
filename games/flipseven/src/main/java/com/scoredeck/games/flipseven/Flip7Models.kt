package com.scoredeck.games.flipseven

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
import kotlin.math.max

@Serializable
data class Flip7Player(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player): Flip7Player =
            Flip7Player(id = player.id, name = player.name, colorHex = player.colorHex)
    }
}

@Serializable
enum class Flip7DeckMode {
    /** Original Flip 7: numbers 0..12, positive modifiers (×2, +2..+10), 0 is a normal 0-pt card. */
    CLASSIC,

    /** Flip 7: With a Vengeance: numbers 0..13 + Lucky 13, Zero penalty, negative modifiers (÷2, -2..-10). */
    VENGEANCE,

    /** Combined deck: numbers 0..13 + Lucky 13, Zero penalty, and both positive & negative modifiers. */
    COMBINED;

    val hasVengeanceRules: Boolean
        get() = this != CLASSIC

    val hasPositiveModifiers: Boolean
        get() = this != VENGEANCE

    val hasNegativeModifiers: Boolean
        get() = this != CLASSIC

    val maxNumberCard: Int
        get() = if (hasVengeanceRules) 13 else 12

    fun allowsModifier(modifier: Flip7ModifierCard): Boolean =
        (modifier.isPositive && hasPositiveModifiers) || (modifier.isVengeance && hasNegativeModifiers)
}

@Serializable
enum class Flip7ModifierCard(
    val label: String,
    val flatPoints: Int,
    val isMultiplier: Boolean = false,
    val isDivider: Boolean = false,
    val isVengeance: Boolean = false
) {
    DOUBLE("×2", 0, isMultiplier = true),
    PLUS_2("+2", 2),
    PLUS_4("+4", 4),
    PLUS_6("+6", 6),
    PLUS_8("+8", 8),
    PLUS_10("+10", 10),
    HALF("÷2", 0, isDivider = true, isVengeance = true),
    MINUS_2("-2", -2, isVengeance = true),
    MINUS_4("-4", -4, isVengeance = true),
    MINUS_6("-6", -6, isVengeance = true),
    MINUS_8("-8", -8, isVengeance = true),
    MINUS_10("-10", -10, isVengeance = true);

    val isPositive: Boolean
        get() = !isVengeance

    val isScaling: Boolean
        get() = isMultiplier || isDivider

    companion object {
        val positiveCards: List<Flip7ModifierCard> = entries.filter { it.isPositive }
        val negativeCards: List<Flip7ModifierCard> = entries.filter { it.isVengeance }
    }
}

@Serializable
data class Flip7PlayerHand(
    val numberCards: List<Int> = emptyList(),
    val modifiers: List<Flip7ModifierCard> = emptyList(),
    val busted: Boolean = false,
    /** Vengeance / Combined: holding the special Lucky 13 card (allows a second 13 without busting). */
    val hasLucky13: Boolean = false,
    /**
     * Brutal Mode only: when this player completes a Flip 7, optional opponent playerId to hit
     * with -15 instead of taking +15 for themselves.
     */
    val flip7AttackTargetId: String? = null
) {
    val hasDouble: Boolean
        get() = Flip7ModifierCard.DOUBLE in modifiers

    val hasHalf: Boolean
        get() = Flip7ModifierCard.HALF in modifiers

    val hasFlip7Bonus: Boolean
        get() = hasFlip7Bonus(Flip7DeckMode.CLASSIC)

    val isEmpty: Boolean
        get() = numberCards.isEmpty() && !hasLucky13 && modifiers.isEmpty() && !busted

    fun numberCardCount(deckMode: Flip7DeckMode = Flip7DeckMode.CLASSIC): Int =
        numberCards.size + if (deckMode.hasVengeanceRules && hasLucky13) 1 else 0

    fun hasFlip7Bonus(deckMode: Flip7DeckMode): Boolean =
        !busted && numberCardCount(deckMode) >= Flip7Controller.FLIP_SEVEN_CARD_COUNT

    fun hasZeroPenalty(deckMode: Flip7DeckMode): Boolean =
        deckMode.hasVengeanceRules && !busted && (0 in numberCards) && !hasFlip7Bonus(deckMode)

    fun numberSum(deckMode: Flip7DeckMode = Flip7DeckMode.CLASSIC): Int =
        numberCards.sum() + if (deckMode.hasVengeanceRules && hasLucky13) Flip7Controller.LUCKY_13_VALUE else 0

    fun flatModifierSum(): Int = modifiers.sumOf { it.flatPoints }

    fun negativeFlatModifierSum(): Int =
        modifiers.filter { it.flatPoints < 0 }.sumOf { it.flatPoints }

    fun isAttackingOpponent(deckMode: Flip7DeckMode, brutalMode: Boolean): Boolean =
        brutalMode && hasFlip7Bonus(deckMode) && flip7AttackTargetId != null

    /**
     * Official Flip 7 + With a Vengeance scoring order:
     * 1. Bust = 0 in standard mode; in Brutal mode, negative modifiers and incoming -15 still apply.
     * 2. Zero card penalty (Vengeance / Combined): holding 0 without Flip 7 zeroes out your hand score
     *    (in Brutal mode, negative modifiers and incoming -15 still apply below zero).
     * 3. Sum number cards (including Lucky 13 as a second 13 in Vengeance / Combined).
     * 4. Apply ×2 and/or ÷2 (rounded down) to the number card sum only.
     * 5. Apply flat modifier cards (+2..+10 and/or -2..-10).
     * 6. Floor at 0 unless Brutal mode is enabled.
     * 7. Add +15 Flip 7 bonus (unless redirected as a -15 attack in Brutal mode).
     * 8. Subtract any incoming Brutal -15 Flip 7 attacks from opponents.
     */
    fun calculateRoundScore(
        deckMode: Flip7DeckMode = Flip7DeckMode.CLASSIC,
        brutalMode: Boolean = false,
        incomingFlip7Penalty: Int = 0
    ): Int {
        val effectiveBrutal = brutalMode && deckMode.hasVengeanceRules
        val penalty = if (effectiveBrutal) incomingFlip7Penalty else 0

        if (busted) {
            return if (effectiveBrutal) {
                negativeFlatModifierSum() - penalty
            } else {
                0
            }
        }

        if (hasZeroPenalty(deckMode)) {
            return if (effectiveBrutal) {
                negativeFlatModifierSum() - penalty
            } else {
                0
            }
        }

        val baseSum = numberSum(deckMode)
        val scaled = when {
            hasDouble && hasHalf -> baseSum
            hasDouble -> baseSum * 2
            hasHalf -> baseSum / 2
            else -> baseSum
        }
        val afterFlat = scaled + flatModifierSum()
        val floored = if (effectiveBrutal) afterFlat else max(0, afterFlat)
        val selfFlip7Bonus = if (hasFlip7Bonus(deckMode) && !(effectiveBrutal && flip7AttackTargetId != null)) {
            Flip7Controller.FLIP_SEVEN_BONUS
        } else {
            0
        }
        return floored + selfFlip7Bonus - penalty
    }

    /** Compact single-line breakdown shown when modifiers, special rules, or bonuses apply. */
    fun breakdownText(
        deckMode: Flip7DeckMode = Flip7DeckMode.CLASSIC,
        brutalMode: Boolean = false,
        incomingFlip7Penalty: Int = 0
    ): String? {
        val effectiveBrutal = brutalMode && deckMode.hasVengeanceRules
        val penalty = if (effectiveBrutal) incomingFlip7Penalty else 0
        val finalScore = calculateRoundScore(deckMode, brutalMode, incomingFlip7Penalty)

        if (busted) {
            if (!effectiveBrutal) return null
            val negFlat = negativeFlatModifierSum()
            if (negFlat == 0 && penalty == 0) return null
            val parts = mutableListOf("0")
            if (negFlat < 0) parts += "$negFlat"
            if (penalty > 0) parts += "-$penalty"
            return "${parts.joinToString(" ")} = $finalScore"
        }

        if (isEmpty && penalty == 0) return null

        if (hasZeroPenalty(deckMode)) {
            val negFlat = if (effectiveBrutal) negativeFlatModifierSum() else 0
            val parts = mutableListOf("0!")
            if (negFlat < 0) parts += "$negFlat"
            if (penalty > 0) parts += "-$penalty"
            return "${parts.joinToString(" ")} = $finalScore"
        }

        val baseSum = numberSum(deckMode)
        val flatSum = flatModifierSum()
        val flip7 = hasFlip7Bonus(deckMode)
        val redirecting = effectiveBrutal && flip7 && flip7AttackTargetId != null
        val hasScaling = hasDouble || hasHalf

        if (!hasScaling && flatSum == 0 && !flip7 && penalty == 0) return null

        val parts = mutableListOf<String>()
        if (baseSum > 0 || hasScaling) {
            parts += when {
                hasDouble && hasHalf -> "$baseSum×2÷2"
                hasDouble -> "$baseSum×2"
                hasHalf -> "$baseSum÷2"
                else -> "$baseSum"
            }
        }
        if (flatSum > 0) {
            parts += "+$flatSum"
        } else if (flatSum < 0) {
            parts += "$flatSum"
        }
        if (flip7 && !redirecting) {
            parts += "+${Flip7Controller.FLIP_SEVEN_BONUS}"
        }
        if (penalty > 0) {
            parts += "-$penalty"
        }
        if (parts.isEmpty()) return null
        return "${parts.joinToString(" ")} = $finalScore"
    }
}

@Serializable
data class Flip7RoundRecord(
    val roundNumber: Int,
    val deltas: Map<String, Int>,
    val hands: Map<String, Flip7PlayerHand> = emptyMap()
)

/** The round a TV should show: the live hand, or the last booked round once the next one is empty. */
data class Flip7TvRound(
    val roundNumber: Int,
    val hands: Map<String, Flip7PlayerHand>,
    val roundPoints: Map<String, Int>,
    val totals: Map<String, Int>
)

@Serializable
data class Flip7Match(
    val groupName: String,
    val targetScore: Int? = Flip7Controller.DEFAULT_TARGET_SCORE,
    val deckMode: Flip7DeckMode = Flip7DeckMode.CLASSIC,
    val brutalMode: Boolean = false,
    val players: List<Flip7Player>,
    val previousScores: Map<String, Int>,
    val currentHands: Map<String, Flip7PlayerHand>,
    val round: Int = 1,
    val history: List<Flip7RoundRecord> = emptyList()
) {
    val isBrutalActive: Boolean
        get() = brutalMode && deckMode.hasVengeanceRules

    val canGoToPreviousRound: Boolean
        get() = history.isNotEmpty()

    val hasInProgressEntries: Boolean
        get() = currentHands.values.any { !it.isEmpty }

    /** Players whose hand is still blank. A bust counts as entered. */
    fun playersMissingRoundEntry(): List<Flip7Player> =
        players.filter { handOf(it.id).isEmpty }

    fun handOf(playerId: String): Flip7PlayerHand =
        currentHands[playerId] ?: Flip7PlayerHand()

    fun incomingFlip7Penalty(playerId: String): Int {
        if (!isBrutalActive) return 0
        val attackCount = players.count { attacker ->
            attacker.id != playerId &&
                handOf(attacker.id).let { hand ->
                    hand.hasFlip7Bonus(deckMode) && hand.flip7AttackTargetId == playerId
                }
        }
        return attackCount * Flip7Controller.FLIP_SEVEN_BONUS
    }

    fun roundScore(playerId: String): Int =
        handOf(playerId).calculateRoundScore(
            deckMode = deckMode,
            brutalMode = isBrutalActive,
            incomingFlip7Penalty = incomingFlip7Penalty(playerId)
        )

    fun totalScore(playerId: String): Int =
        (previousScores[playerId] ?: 0) + roundScore(playerId)

    fun rankedPlayers(): List<Flip7Player> =
        players.sortedWith(
            compareByDescending<Flip7Player> { totalScore(it.id) }
                .thenBy { it.name.lowercase() }
        )

    /** Stable ordering during a round (based on committed scores before current round edits). */
    fun displayOrderedPlayers(): List<Flip7Player> =
        players.sortedWith(
            compareByDescending<Flip7Player> { previousScores[it.id] ?: 0 }
                .thenBy { players.indexOf(it) }
        )

    fun rankOf(playerId: String): Int {
        val myScore = totalScore(playerId)
        return 1 + players.count { totalScore(it.id) > myScore }
    }

    fun leaderId(): String? {
        if (players.isEmpty() || players.none { totalScore(it.id) > 0 }) return null
        return rankedPlayers().firstOrNull()?.id
    }

    fun winner(): Flip7Player? {
        val target = targetScore ?: return null
        if (players.none { totalScore(it.id) >= target }) return null
        return rankedPlayers().firstOrNull()
    }

    fun hasAnyRecordedProgress(): Boolean =
        history.isNotEmpty() || currentHands.values.any { !it.isEmpty } || previousScores.values.any { it != 0 }

    fun toMatchRecord(
        gameTitle: String,
        completedAtEpochMs: Long,
        isLive: Boolean
    ): CompletedMatchRecord? {
        if (players.isEmpty()) return null
        if (!isLive && !hasAnyRecordedProgress()) return null

        val completedRounds = history.sortedBy { it.roundNumber }
        val includeCurrentRound = currentHands.values.any { !it.isEmpty } || completedRounds.isEmpty()

        val allRecords = buildList {
            addAll(completedRounds)
            if (includeCurrentRound) {
                add(
                    Flip7RoundRecord(
                        roundNumber = round,
                        deltas = players.associate { it.id to roundScore(it.id) },
                        hands = players.associate { it.id to handOf(it.id) }
                    )
                )
            }
        }

        val finalScores = players.associate { it.id to totalScore(it.id) }
        val maxScore = finalScores.values.maxOrNull() ?: 0
        val winnerIds = if (maxScore > 0 || finalScores.values.any { it != 0 }) {
            players.filter { (finalScores[it.id] ?: 0) == maxScore }.map { it.id }
        } else {
            emptyList()
        }

        val roundSnapshots = allRecords.map { rec ->
            val tags = players.associate { p ->
                val hand = rec.hands[p.id]
                val list = buildList {
                    if (hand != null) {
                        if (hand.busted) add("bust")
                        if (hand.hasFlip7Bonus(deckMode)) add("flip7")
                        if (!hand.busted && hand.hasDouble) add("x2")
                        if (!hand.busted && hand.hasHalf) add("÷2")
                    }
                }
                p.id to list
            }.filterValues { it.isNotEmpty() }

            MatchRoundSnapshot(
                roundNumber = rec.roundNumber,
                deltas = rec.deltas,
                tags = tags
            )
        }

        return CompletedMatchRecord(
            gameId = Flip7Controller.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = targetScore,
            lowestScoreWins = false,
            players = players.map { it.toCorePlayer() },
            rounds = roundSnapshots,
            finalScores = finalScores,
            winnerIds = winnerIds,
            extraHighlights = computeFlip7Highlights(allRecords),
            isLive = isLive
        )
    }

    private fun computeFlip7Highlights(records: List<Flip7RoundRecord>): List<GameStatHighlight> {
        if (records.isEmpty()) return emptyList()
        val highlights = mutableListOf<GameStatHighlight>()

        // 1. Seven Cards (+15 Flip 7 bonus rounds)
        val flip7Counts = players.associateWith { p ->
            records.count { it.hands[p.id]?.hasFlip7Bonus(deckMode) == true }
        }
        val topFlip7 = flip7Counts.maxByOrNull { it.value }
        if (topFlip7 != null && topFlip7.value > 0) {
            val plural = if (topFlip7.value == 1) "round" else "rounds"
            highlights += GameStatHighlight(
                id = "flip7_seven_cards",
                title = "Flip 7!",
                playerName = topFlip7.key.name,
                detail = "${topFlip7.value} $plural with 7 cards (+15)",
                tone = HighlightTone.SECONDARY
            )
        }

        // 2. Most Busts
        val bustCounts = players.associateWith { p ->
            records.count { it.hands[p.id]?.busted == true }
        }
        val topBust = bustCounts.maxByOrNull { it.value }
        if (topBust != null && topBust.value >= 2) {
            highlights += GameStatHighlight(
                id = "flip7_most_busts",
                title = "Most Busts",
                playerName = topBust.key.name,
                detail = "${topBust.value} busted rounds",
                tone = HighlightTone.ERROR
            )
        }

        // 3. Cool Head (0 busts across 3+ rounds when someone busted)
        if (records.size >= 3) {
            val zeroBustPlayer = rankedPlayers().firstOrNull { p -> (bustCounts[p] ?: 0) == 0 }
            if (zeroBustPlayer != null && bustCounts.values.any { it > 0 }) {
                highlights += GameStatHighlight(
                    id = "flip7_cool_head",
                    title = "Cool Head",
                    playerName = zeroBustPlayer.name,
                    detail = "No busts in ${records.size} rounds",
                    tone = HighlightTone.SECONDARY
                )
            }
        }

        // 4. Double Trouble (most ×2 rounds)
        val doubleCounts = players.associateWith { p ->
            records.count { rec ->
                val h = rec.hands[p.id]
                h != null && !h.busted && h.hasDouble
            }
        }
        val topDouble = doubleCounts.maxByOrNull { it.value }
        if (topDouble != null && topDouble.value >= 2) {
            highlights += GameStatHighlight(
                id = "flip7_double_trouble",
                title = "Double Trouble",
                playerName = topDouble.key.name,
                detail = "×2 in ${topDouble.value} rounds",
                tone = HighlightTone.PRIMARY
            )
        }

        // 5. Halved (Vengeance / Combined ÷2 rounds)
        val halfCounts = players.associateWith { p ->
            records.count { rec ->
                val h = rec.hands[p.id]
                h != null && !h.busted && h.hasHalf
            }
        }
        val topHalf = halfCounts.maxByOrNull { it.value }
        if (topHalf != null && topHalf.value >= 2) {
            highlights += GameStatHighlight(
                id = "flip7_halved",
                title = "Halved",
                playerName = topHalf.key.name,
                detail = "÷2 in ${topHalf.value} rounds",
                tone = HighlightTone.ERROR
            )
        }

        // 6. Modifier Magnet (most positive flat modifier points)
        val modTotals = players.associateWith { p ->
            records.sumOf { rec ->
                val h = rec.hands[p.id]
                if (h != null && !h.busted) h.flatModifierSum().coerceAtLeast(0) else 0
            }
        }
        val topMod = modTotals.maxByOrNull { it.value }
        if (topMod != null && topMod.value >= 10) {
            highlights += GameStatHighlight(
                id = "flip7_modifier_magnet",
                title = "Modifier Magnet",
                playerName = topMod.key.name,
                detail = "+${topMod.value} from modifiers",
                tone = HighlightTone.TERTIARY
            )
        }

        return highlights
    }

    fun tvRound(): Flip7TvRound {
        val hasLiveCards = currentHands.values.any { !it.isEmpty }
        if (hasLiveCards || history.isEmpty()) {
            return Flip7TvRound(
                roundNumber = round,
                hands = players.associate { it.id to handOf(it.id) },
                roundPoints = players.associate { it.id to roundScore(it.id) },
                totals = players.associate { it.id to totalScore(it.id) }
            )
        }
        val last = history.first()
        return Flip7TvRound(
            roundNumber = last.roundNumber,
            hands = last.hands,
            roundPoints = players.associate { it.id to (last.deltas[it.id] ?: 0) },
            totals = players.associate { it.id to (previousScores[it.id] ?: 0) }
        )
    }

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val leader = leaderId()
        return CastScoreboardState(
            gameTitle = gameTitle,
            groupName = groupName,
            roundNumber = round,
            targetScore = targetScore,
            rankedScores = rankedPlayers().map { player ->
                CastPlayerScore(
                    player = player.toCorePlayer(),
                    score = totalScore(player.id),
                    roundDelta = roundScore(player.id),
                    isLeader = player.id == leader
                )
            }
        )
    }
}

@Serializable
enum class Flip7ActionType {
    TOGGLE_NUMBER_CARD,
    TOGGLE_LUCKY_13,
    APPLY_UNLUCKY_7,
    TOGGLE_MODIFIER_CARD,
    SET_FLIP7_ATTACK_TARGET,
    TOGGLE_BUST,
    CLEAR_HAND,
    PREVIOUS_ROUND,
    NEXT_ROUND,
    REMATCH
}

@Serializable
data class Flip7RemoteAction(
    val type: Flip7ActionType,
    val playerId: String? = null,
    val targetPlayerId: String? = null,
    val cardValue: Int? = null,
    val modifier: Flip7ModifierCard? = null
)

object Flip7SyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: Flip7Match): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): Flip7Match? =
        runCatching { json.decodeFromString<Flip7Match>(snapshotJson) }.getOrNull()

    fun encodeAction(action: Flip7RemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): Flip7RemoteAction? =
        runCatching { json.decodeFromString<Flip7RemoteAction>(actionJson) }.getOrNull()
}
