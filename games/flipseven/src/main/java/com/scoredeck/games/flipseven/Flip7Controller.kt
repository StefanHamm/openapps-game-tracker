package com.scoredeck.games.flipseven

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure Kotlin state controller for Flip 7 (Classic, With a Vengeance, Combined & Brutal Mode)
 * using authentic card-based round tracking.
 * Implements [GameController] so it plugs directly into both `:apps:flipseven` and `:apps:hub`,
 * and syncs seamlessly over Bluetooth/WLAN via `:sync`.
 */
class Flip7Controller(
    private val gameTitle: String = "Flip 7"
) : GameController {

    companion object {
        const val GAME_ID = "flip7"
        const val DEFAULT_TARGET_SCORE = 200
        /** Official box is 3 or more; one deck is meant for up to 18 players. */
        const val MIN_PLAYERS = 3
        const val MAX_PLAYERS = 18
        const val FLIP_SEVEN_BONUS = 15
        const val FLIP_SEVEN_CARD_COUNT = 7
        const val LUCKY_13_VALUE = 13
        const val UNLUCKY_7_VALUE = 7
        val NUMBER_CARD_VALUES: List<Int> = (0..12).toList()
        val VENGEANCE_NUMBER_CARD_VALUES: List<Int> = (0..13).toList()
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<Flip7Match?>(null)
    val match: StateFlow<Flip7Match?> = _match.asStateFlow()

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

    override fun startMatch(group: PlayerGroup) {
        startMatch(
            group = group,
            targetScore = DEFAULT_TARGET_SCORE,
            deckMode = Flip7DeckMode.CLASSIC,
            brutalMode = false
        )
    }

    fun startMatch(
        group: PlayerGroup,
        targetScore: Int? = DEFAULT_TARGET_SCORE,
        deckMode: Flip7DeckMode = Flip7DeckMode.CLASSIC,
        brutalMode: Boolean = false
    ) {
        val players = group.players.map(Flip7Player::fromCore)
        updateMatch {
            Flip7Match(
                groupName = group.name,
                targetScore = targetScore,
                deckMode = deckMode,
                brutalMode = brutalMode && deckMode.hasVengeanceRules,
                players = players,
                previousScores = players.associate { it.id to 0 },
                currentHands = players.associate { it.id to Flip7PlayerHand() },
                round = 1
            )
        }
    }

    fun toggleNumberCard(playerId: String, cardValue: Int) {
        mutatePlayerHand(playerId) { match, hand ->
            if (cardValue !in 0..match.deckMode.maxNumberCard) return@mutatePlayerHand null
            val currentNumbers = hand.numberCards
            val nextNumbers = if (cardValue in currentNumbers) {
                currentNumbers - cardValue
            } else {
                if (hand.numberCardCount(match.deckMode) >= FLIP_SEVEN_CARD_COUNT) {
                    return@mutatePlayerHand null
                }
                (currentNumbers + cardValue).sorted()
            }
            val nextHand = hand.copy(
                numberCards = nextNumbers,
                busted = false
            )
            if (nextHand.hasFlip7Bonus(match.deckMode)) {
                nextHand
            } else {
                nextHand.copy(flip7AttackTargetId = null)
            }
        }
    }

    fun toggleLucky13(playerId: String) {
        mutatePlayerHand(playerId) { match, hand ->
            if (!match.deckMode.hasVengeanceRules) return@mutatePlayerHand null
            val nextLucky13 = !hand.hasLucky13
            if (nextLucky13 && hand.numberCardCount(match.deckMode) >= FLIP_SEVEN_CARD_COUNT) {
                return@mutatePlayerHand null
            }
            val nextHand = hand.copy(
                hasLucky13 = nextLucky13,
                busted = false
            )
            if (nextHand.hasFlip7Bonus(match.deckMode)) {
                nextHand
            } else {
                nextHand.copy(flip7AttackTargetId = null)
            }
        }
    }

    /**
     * Vengeance / Combined: drawing Unlucky 7 discards all other number and modifier cards,
     * leaving only the 7 in front of the player (cannot cause a bust).
     */
    fun applyUnlucky7(playerId: String) {
        mutatePlayerHand(playerId) { match, hand ->
            if (!match.deckMode.hasVengeanceRules) return@mutatePlayerHand null
            val targetHand = Flip7PlayerHand(numberCards = listOf(UNLUCKY_7_VALUE))
            if (hand == targetHand) return@mutatePlayerHand null
            targetHand
        }
    }

    fun toggleModifierCard(playerId: String, modifier: Flip7ModifierCard) {
        mutatePlayerHand(playerId) { match, hand ->
            if (!match.deckMode.allowsModifier(modifier)) return@mutatePlayerHand null
            val nextModifiers = if (modifier in hand.modifiers) {
                hand.modifiers - modifier
            } else {
                (hand.modifiers + modifier).sortedBy { it.ordinal }
            }
            // In Brutal Mode, negative modifiers can be placed onto busted players without un-busting them.
            val keepBusted = match.isBrutalActive && hand.busted && modifier.isVengeance
            hand.copy(
                modifiers = nextModifiers,
                busted = keepBusted
            )
        }
    }

    fun setFlip7AttackTarget(playerId: String, targetPlayerId: String?) {
        mutatePlayerHand(playerId) { match, hand ->
            if (!match.isBrutalActive) return@mutatePlayerHand null
            if (!hand.hasFlip7Bonus(match.deckMode)) return@mutatePlayerHand null
            if (targetPlayerId != null) {
                if (targetPlayerId == playerId) return@mutatePlayerHand null
                if (match.players.none { it.id == targetPlayerId }) return@mutatePlayerHand null
            }
            hand.copy(flip7AttackTargetId = targetPlayerId)
        }
    }

    fun toggleBust(playerId: String) {
        mutatePlayerHand(playerId) { _, hand ->
            val nextBusted = !hand.busted
            hand.copy(
                busted = nextBusted,
                flip7AttackTargetId = if (nextBusted) null else hand.flip7AttackTargetId
            )
        }
    }

    fun clearHand(playerId: String) {
        mutatePlayerHand(playerId) { _, hand ->
            if (hand.isEmpty) return@mutatePlayerHand null
            Flip7PlayerHand()
        }
    }

    fun previousRound() {
        val current = _match.value ?: return
        val lastRecord = current.history.firstOrNull() ?: return
        val restoredPreviousScores = current.players.associate { player ->
            val currentPrev = current.previousScores[player.id] ?: 0
            val lastDelta = lastRecord.deltas[player.id] ?: 0
            player.id to (currentPrev - lastDelta)
        }
        val restoredHands = current.players.associate { player ->
            player.id to (lastRecord.hands[player.id] ?: Flip7PlayerHand())
        }
        updateMatch {
            current.copy(
                round = lastRecord.roundNumber,
                previousScores = restoredPreviousScores,
                currentHands = restoredHands,
                history = current.history.drop(1)
            )
        }
    }

    fun nextRound() {
        updateMatch { current ->
            current ?: return@updateMatch null
            val bookedHands = current.players.associate { it.id to current.handOf(it.id) }
            val roundDeltas = current.players.associate { it.id to current.roundScore(it.id) }
            val nextPreviousScores = current.players.associate { it.id to current.totalScore(it.id) }
            val record = Flip7RoundRecord(
                roundNumber = current.round,
                deltas = roundDeltas,
                hands = bookedHands
            )
            current.copy(
                round = current.round + 1,
                previousScores = nextPreviousScores,
                currentHands = current.players.associate { it.id to Flip7PlayerHand() },
                history = listOf(record) + current.history
            )
        }
    }

    fun rematch() {
        updateMatch { current ->
            current ?: return@updateMatch null
            current.copy(
                previousScores = current.players.associate { it.id to 0 },
                currentHands = current.players.associate { it.id to Flip7PlayerHand() },
                round = 1,
                history = emptyList()
            )
        }
    }

    override fun endMatch() {
        updateMatch { null }
    }

    override fun buildCompletedMatchRecord(completedAtEpochMs: Long): CompletedMatchRecord? =
        _match.value?.toMatchRecord(
            gameTitle = gameTitle,
            completedAtEpochMs = completedAtEpochMs,
            isLive = false
        )

    override fun buildLiveMatchSnapshot(): CompletedMatchRecord? =
        _match.value?.toMatchRecord(
            gameTitle = gameTitle,
            completedAtEpochMs = System.currentTimeMillis(),
            isLive = true
        )

    override fun exportSyncSnapshotJson(): String? =
        _match.value?.let(Flip7SyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = Flip7SyncCodec.decodeMatch(snapshotJson) ?: return false
        setMatch(decoded, bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = Flip7SyncCodec.decodeAction(actionJson) ?: return false
        when (action.type) {
            Flip7ActionType.TOGGLE_NUMBER_CARD -> {
                val pid = action.playerId ?: return false
                val card = action.cardValue ?: return false
                toggleNumberCard(pid, card)
            }

            Flip7ActionType.TOGGLE_LUCKY_13 -> {
                val pid = action.playerId ?: return false
                toggleLucky13(pid)
            }

            Flip7ActionType.APPLY_UNLUCKY_7 -> {
                val pid = action.playerId ?: return false
                applyUnlucky7(pid)
            }

            Flip7ActionType.TOGGLE_MODIFIER_CARD -> {
                val pid = action.playerId ?: return false
                val mod = action.modifier ?: return false
                toggleModifierCard(pid, mod)
            }

            Flip7ActionType.SET_FLIP7_ATTACK_TARGET -> {
                val pid = action.playerId ?: return false
                setFlip7AttackTarget(pid, action.targetPlayerId)
            }

            Flip7ActionType.TOGGLE_BUST -> {
                val pid = action.playerId ?: return false
                toggleBust(pid)
            }

            Flip7ActionType.CLEAR_HAND -> {
                val pid = action.playerId ?: return false
                clearHand(pid)
            }

            Flip7ActionType.PREVIOUS_ROUND -> previousRound()
            Flip7ActionType.NEXT_ROUND -> nextRound()
            Flip7ActionType.REMATCH -> rematch()
        }
        return true
    }

    private fun mutatePlayerHand(
        playerId: String,
        transform: (Flip7Match, Flip7PlayerHand) -> Flip7PlayerHand?
    ) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.players.none { it.id == playerId }) return@updateMatch current
            val oldHand = current.handOf(playerId)
            val newHand = transform(current, oldHand) ?: return@updateMatch current
            if (newHand == oldHand) return@updateMatch current
            current.copy(
                currentHands = current.currentHands + (playerId to newHand)
            )
        }
    }

    private fun updateMatch(transform: (Flip7Match?) -> Flip7Match?) {
        val next = transform(_match.value)
        setMatch(next, bumpVersion = true)
    }

    private fun setMatch(next: Flip7Match?, bumpVersion: Boolean) {
        _match.value = next
        _hasActiveMatch.value = next != null
        _currentRound.value = next?.round
        _activeGroupName.value = next?.groupName
        _castScoreboard.value = next?.toCastScoreboard(gameTitle)
        if (bumpVersion) {
            _stateVersion.update { it + 1L }
        }
    }
}
