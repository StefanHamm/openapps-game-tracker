package com.scoredeck.games.skullking

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure Kotlin state controller for the pirate trick-taking card game Skull King.
 * Implements [GameController] so it plugs directly into `:apps:hub` and `:apps:skullking`
 * and syncs seamlessly over Bluetooth/WLAN via `:sync`.
 */
class SkullKingController(
    private val gameTitle: String = "Skull King"
) : GameController {

    companion object {
        const val GAME_ID = "skullking"
        const val MIN_PLAYERS = 2
        const val MAX_PLAYERS = 8
        const val MIN_CUSTOM_ROUNDS = 1
        const val MAX_CUSTOM_ROUNDS = 15
        const val DEFAULT_STANDARD_ROUNDS = 10

        // Classic Skull King scoring constants
        const val ZERO_BID_POINTS_PER_CARD = 10
        const val EXACT_BID_POINTS_PER_TRICK = 20
        const val MISS_PENALTY_PER_TRICK = 10

        // Rascal's Scoring constants
        const val RASCAL_DIRECT_PER_CARD = 10
        const val RASCAL_GLANCING_PER_CARD = 5
        const val RASCAL_CANNONBALL_PER_CARD = 15

        // Official 2021 Skull King bonus point values
        const val BONUS_COLOR_14 = 10
        const val BONUS_BLACK_14 = 20
        const val BONUS_PIRATE_CAPTURES_MERMAID = 20
        const val BONUS_SKULL_KING_CAPTURES_PIRATE = 30
        const val BONUS_MERMAID_CAPTURES_SKULL_KING = 40
        const val BONUS_LOOT_ALLIANCE = 20

        // Max per-round counts for itemized bonuses
        const val MAX_COLOR_14 = 3
        const val MAX_BLACK_14 = 1
        const val MAX_MERMAID_CAPTURES = 2
        const val MAX_PIRATE_CAPTURES = 6
        const val MAX_SKULL_KING_CAPTURES = 1
        const val MAX_LOOT_ALLIANCES = 2
        const val MAX_TOTAL_BONUS = 500
        const val MIN_CUSTOM_BONUS = -200
        const val MAX_CUSTOM_BONUS = 300

        val VALID_WAGERS: Set<Int> = setOf(0, 10, 20)

        val STANDARD_SCHEDULE: List<Int> = (1..10).toList()
        val EVEN_KEEL_SCHEDULE: List<Int> = listOf(2, 4, 6, 8, 10)
        val HIGH_SEAS_SCHEDULE: List<Int> = listOf(6, 7, 8, 9, 10)
        val BARRAGE_SCHEDULE: List<Int> = listOf(10, 10, 10, 10, 10)

        fun cardsForSchedule(
            schedule: SkullKingRoundSchedule,
            customStandardRounds: Int = DEFAULT_STANDARD_ROUNDS
        ): List<Int> = when (schedule) {
            SkullKingRoundSchedule.STANDARD -> {
                val safe = customStandardRounds.coerceIn(MIN_CUSTOM_ROUNDS, MAX_CUSTOM_ROUNDS)
                (1..safe).toList()
            }

            SkullKingRoundSchedule.EVEN_KEEL -> EVEN_KEEL_SCHEDULE
            SkullKingRoundSchedule.HIGH_SEAS -> HIGH_SEAS_SCHEDULE
            SkullKingRoundSchedule.BARRAGE -> BARRAGE_SCHEDULE
        }
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<SkullKingMatch?>(null)
    val match: StateFlow<SkullKingMatch?> = _match.asStateFlow()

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
            scoringMode = SkullKingScoringMode.CLASSIC,
            schedule = SkullKingRoundSchedule.STANDARD,
            customStandardRounds = DEFAULT_STANDARD_ROUNDS
        )
    }

    fun startMatch(
        group: PlayerGroup,
        scoringMode: SkullKingScoringMode = SkullKingScoringMode.CLASSIC,
        schedule: SkullKingRoundSchedule = SkullKingRoundSchedule.STANDARD,
        customStandardRounds: Int = DEFAULT_STANDARD_ROUNDS
    ) {
        val players = group.players.map(SkullKingPlayer::fromCore)
        val cardsSchedule = cardsForSchedule(schedule, customStandardRounds)
        updateMatch {
            SkullKingMatch(
                groupName = group.name,
                scoringMode = scoringMode,
                schedule = schedule,
                cardsPerRound = cardsSchedule,
                players = players,
                previousScores = players.associate { it.id to 0 },
                currentEntries = players.associate { it.id to SkullKingPlayerEntry() },
                round = 1,
                phase = SkullKingRoundPhase.BIDDING,
                voidedTricks = 0,
                isFinished = false,
                history = emptyList()
            )
        }
    }

    fun setBid(playerId: String, bid: Int?) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current
            if (bid != null && bid !in 0..current.cardsDealt) return@updateMatch current

            val oldEntry = current.entryOf(playerId)
            if (oldEntry.bid == bid) return@updateMatch current

            val newEntry = oldEntry.copy(bid = bid)
            current.copy(currentEntries = current.currentEntries + (playerId to newEntry))
        }
    }

    fun setTricks(playerId: String, tricks: Int?) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current
            if (tricks != null && tricks !in 0..current.effectiveRoundTricks) return@updateMatch current

            val oldEntry = current.entryOf(playerId)
            if (oldEntry.tricks == tricks) return@updateMatch current

            val newEntry = oldEntry.copy(tricks = tricks)
            current.copy(currentEntries = current.currentEntries + (playerId to newEntry))
        }
    }

    fun setPhase(phase: SkullKingRoundPhase) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            if (current.phase == phase) return@updateMatch current
            if (phase == SkullKingRoundPhase.TRICKS && !current.canProceedToTricks) {
                return@updateMatch current
            }
            current.copy(phase = phase)
        }
    }

    fun setRascalBet(playerId: String, bet: SkullKingRascalBet) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished || !current.isRascalMode) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current
            val oldEntry = current.entryOf(playerId)
            if (oldEntry.rascalBet == bet) return@updateMatch current
            current.copy(
                currentEntries = current.currentEntries + (playerId to oldEntry.copy(rascalBet = bet))
            )
        }
    }

    fun setBonusDetails(
        playerId: String,
        colorFourteens: Int,
        blackFourteens: Int,
        mermaidCaptures: Int,
        pirateCaptures: Int,
        skullKingCaptures: Int,
        lootAlliances: Int,
        customBonus: Int,
        wager: Int
    ) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current

            val c14 = colorFourteens.coerceIn(0, MAX_COLOR_14)
            val b14 = blackFourteens.coerceIn(0, MAX_BLACK_14)
            val mer = mermaidCaptures.coerceIn(0, MAX_MERMAID_CAPTURES)
            val pir = pirateCaptures.coerceIn(0, MAX_PIRATE_CAPTURES)
            val sk = skullKingCaptures.coerceIn(0, MAX_SKULL_KING_CAPTURES)
            val loot = lootAlliances.coerceIn(0, MAX_LOOT_ALLIANCES)
            val itemized = (c14 * BONUS_COLOR_14) +
                (b14 * BONUS_BLACK_14) +
                (mer * BONUS_PIRATE_CAPTURES_MERMAID) +
                (pir * BONUS_SKULL_KING_CAPTURES_PIRATE) +
                (sk * BONUS_MERMAID_CAPTURES_SKULL_KING) +
                (loot * BONUS_LOOT_ALLIANCE)
            val minCustom = maxOf(MIN_CUSTOM_BONUS, -itemized)
            val maxCustom = minOf(MAX_CUSTOM_BONUS, MAX_TOTAL_BONUS - itemized)
            val safeCustom = customBonus.coerceIn(minCustom, maxCustom)
            val safeWager = if (wager in VALID_WAGERS) wager else 0

            val oldEntry = current.entryOf(playerId)
            val newEntry = oldEntry.copy(
                colorFourteens = c14,
                blackFourteens = b14,
                mermaidCaptures = mer,
                pirateCaptures = pir,
                skullKingCaptures = sk,
                lootAlliances = loot,
                customBonus = safeCustom,
                wager = safeWager
            )
            if (newEntry == oldEntry) return@updateMatch current
            current.copy(currentEntries = current.currentEntries + (playerId to newEntry))
        }
    }

    fun adjustCustomBonus(playerId: String, delta: Int) {
        if (delta == 0) return
        val current = _match.value ?: return
        val entry = current.entryOf(playerId)
        setBonusDetails(
            playerId = playerId,
            colorFourteens = entry.colorFourteens,
            blackFourteens = entry.blackFourteens,
            mermaidCaptures = entry.mermaidCaptures,
            pirateCaptures = entry.pirateCaptures,
            skullKingCaptures = entry.skullKingCaptures,
            lootAlliances = entry.lootAlliances,
            customBonus = entry.customBonus + delta,
            wager = entry.wager
        )
    }

    /**
     * Kraken / White Whale / all-Escapes: sets how many tricks in the current round were voided
     * (won by no player). Any player's entered tricks exceeding the reduced round total are clamped.
     */
    fun setVoidedTricks(voidedCount: Int) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            val clamped = voidedCount.coerceIn(0, current.cardsDealt)
            if (clamped == current.voidedTricks) return@updateMatch current
            val newMaxTricks = (current.cardsDealt - clamped).coerceAtLeast(0)
            val adjustedEntries = current.currentEntries.mapValues { (_, entry) ->
                val t = entry.tricks
                if (t != null && t > newMaxTricks) entry.copy(tricks = newMaxTricks) else entry
            }
            current.copy(
                voidedTricks = clamped,
                currentEntries = adjustedEntries
            )
        }
    }

    fun nextRound() {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (!current.canCommitRound) return@updateMatch current

            val bookedEntries = current.players.associate { it.id to current.entryOf(it.id) }
            val roundDeltas = current.players.associate { it.id to (current.roundScore(it.id) ?: 0) }
            val nextPreviousScores = current.players.associate { it.id to current.totalScore(it.id) }
            val record = SkullKingRoundRecord(
                roundNumber = current.round,
                cardsDealt = current.cardsDealt,
                dealerId = current.dealerId,
                voidedTricks = current.voidedTricks,
                entries = bookedEntries,
                deltas = roundDeltas
            )
            val updatedHistory = listOf(record) + current.history
            val emptyEntries = current.players.associate { it.id to SkullKingPlayerEntry() }

            if (current.isFinalRound) {
                current.copy(
                    previousScores = nextPreviousScores,
                    currentEntries = emptyEntries,
                    voidedTricks = 0,
                    isFinished = true,
                    history = updatedHistory
                )
            } else {
                current.copy(
                    round = current.round + 1,
                    phase = SkullKingRoundPhase.BIDDING,
                    previousScores = nextPreviousScores,
                    currentEntries = emptyEntries,
                    voidedTricks = 0,
                    isFinished = false,
                    history = updatedHistory
                )
            }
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
        val restoredEntries = current.players.associate { player ->
            player.id to (lastRecord.entries[player.id] ?: SkullKingPlayerEntry())
        }
        updateMatch {
            current.copy(
                round = lastRecord.roundNumber,
                phase = SkullKingRoundPhase.TRICKS,
                voidedTricks = lastRecord.voidedTricks,
                isFinished = false,
                previousScores = restoredPreviousScores,
                currentEntries = restoredEntries,
                history = current.history.drop(1)
            )
        }
    }

    fun rematch() {
        updateMatch { current ->
            current ?: return@updateMatch null
            current.copy(
                previousScores = current.players.associate { it.id to 0 },
                currentEntries = current.players.associate { it.id to SkullKingPlayerEntry() },
                round = 1,
                phase = SkullKingRoundPhase.BIDDING,
                voidedTricks = 0,
                isFinished = false,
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
        _match.value?.let(SkullKingSyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = SkullKingSyncCodec.decodeMatch(snapshotJson) ?: return false
        setMatch(decoded, bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = SkullKingSyncCodec.decodeAction(actionJson) ?: return false
        when (action.type) {
            SkullKingActionType.SET_BID -> {
                val pid = action.playerId ?: return false
                setBid(pid, action.value)
            }

            SkullKingActionType.SET_TRICKS -> {
                val pid = action.playerId ?: return false
                setTricks(pid, action.value)
            }

            SkullKingActionType.SET_PHASE -> {
                val phase = action.phase ?: return false
                setPhase(phase)
            }

            SkullKingActionType.SET_RASCAL_BET -> {
                val pid = action.playerId ?: return false
                val bet = action.rascalBet ?: return false
                setRascalBet(pid, bet)
            }

            SkullKingActionType.SET_BONUS -> {
                val pid = action.playerId ?: return false
                val current = _match.value?.entryOf(pid) ?: SkullKingPlayerEntry()
                setBonusDetails(
                    playerId = pid,
                    colorFourteens = action.colorFourteens ?: current.colorFourteens,
                    blackFourteens = action.blackFourteens ?: current.blackFourteens,
                    mermaidCaptures = action.mermaidCaptures ?: current.mermaidCaptures,
                    pirateCaptures = action.pirateCaptures ?: current.pirateCaptures,
                    skullKingCaptures = action.skullKingCaptures ?: current.skullKingCaptures,
                    lootAlliances = action.lootAlliances ?: current.lootAlliances,
                    customBonus = action.customBonus ?: current.customBonus,
                    wager = action.wager ?: current.wager
                )
            }

            SkullKingActionType.ADJUST_CUSTOM_BONUS -> {
                val pid = action.playerId ?: return false
                val delta = action.value ?: return false
                adjustCustomBonus(pid, delta)
            }

            SkullKingActionType.SET_VOIDED_TRICKS -> {
                val count = action.value ?: return false
                setVoidedTricks(count)
            }

            SkullKingActionType.NEXT_ROUND -> nextRound()
            SkullKingActionType.PREVIOUS_ROUND -> previousRound()
            SkullKingActionType.REMATCH -> rematch()
        }
        return true
    }

    private fun updateMatch(transform: (SkullKingMatch?) -> SkullKingMatch?) {
        val prev = _match.value
        val next = transform(prev)
        if (next === prev) return
        setMatch(next, bumpVersion = true)
    }

    private fun setMatch(next: SkullKingMatch?, bumpVersion: Boolean) {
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
