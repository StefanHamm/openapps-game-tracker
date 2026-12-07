package com.scoredeck.games.commander

import com.scoredeck.core.model.CastPlayerScore
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.GameStatHighlight
import com.scoredeck.core.stats.HighlightTone
import com.scoredeck.core.stats.MatchRoundSnapshot
import com.scoredeck.core.stats.MatchScoreKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object CommanderRules {
    const val MIN_PLAYERS = 2
    const val MAX_PLAYERS = 6
    const val DEFAULT_STARTING_LIFE = 40
    val STARTING_LIFE_PRESETS: List<Int> = listOf(40, 30, 20)
    const val LETHAL_COMMANDER_DAMAGE = 21
    const val LETHAL_POISON_COUNTERS = 10
    const val COMMANDER_TAX_STEP = 2
    const val MAX_UNDO_STEPS = 40
}

@Serializable
enum class CommanderTableLayout {
    /** 4-player pods face left/right edges (90° / -90°); ideal for phones laid flat vertically. */
    SIDE_BY_SIDE,

    /** 4-player pods face top/bottom edges (180° / 0°). */
    FACE_TO_FACE
}

internal data class CommanderSeatCellSpec(
    val seatIndex: Int,
    val rotationDegrees: Int
)

internal data class CommanderSeatRowSpec(
    val cells: List<CommanderSeatCellSpec>,
    val heightWeight: Float = 1f
)

/**
 * Builds the physical tabletop grid for [playerCount] seats where [CommanderSeatCellSpec.seatIndex]
 * progresses clockwise around the perimeter of the portrait phone screen:
 *   0 -> 1 -> 2 -> ... -> (N - 1) -> 0
 */
internal fun buildCommanderSeatGrid(
    playerCount: Int,
    tableLayout: CommanderTableLayout
): List<CommanderSeatRowSpec> = when (playerCount) {
    2 -> listOf(
        CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(0, 180))),
        CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(1, 0)))
    )
    3 -> listOf(
        CommanderSeatRowSpec(
            listOf(CommanderSeatCellSpec(0, 90), CommanderSeatCellSpec(1, -90)),
            heightWeight = 1.25f
        ),
        CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(2, 0)), heightWeight = 0.75f)
    )
    4 -> if (tableLayout == CommanderTableLayout.FACE_TO_FACE) {
        listOf(
            CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(0, 180), CommanderSeatCellSpec(1, 180))),
            CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(3, 0), CommanderSeatCellSpec(2, 0)))
        )
    } else {
        listOf(
            CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(0, 90), CommanderSeatCellSpec(1, -90))),
            CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(3, 90), CommanderSeatCellSpec(2, -90)))
        )
    }
    5 -> listOf(
        CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(0, 90), CommanderSeatCellSpec(1, -90)), heightWeight = 1f),
        CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(4, 90), CommanderSeatCellSpec(2, -90)), heightWeight = 1f),
        CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(3, 0)), heightWeight = 0.78f)
    )
    else -> listOf(
        CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(0, 90), CommanderSeatCellSpec(1, -90))),
        CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(5, 90), CommanderSeatCellSpec(2, -90))),
        CommanderSeatRowSpec(listOf(CommanderSeatCellSpec(4, 90), CommanderSeatCellSpec(3, -90)))
    )
}

/**
 * Maps a clockwise [playerSequence] onto physical seat slots `0 until playerSequence.size`
 * so Player 1 (`playerSequence[0]`) sits at [anchorSeatIndex] and the rest follow clockwise.
 */
internal fun <T> mapPlayersClockwiseFromAnchor(
    playerSequence: List<T>,
    anchorSeatIndex: Int
): List<T> {
    val count = playerSequence.size
    if (count == 0) return emptyList()
    val normalizedAnchor = ((anchorSeatIndex % count) + count) % count
    return List(count) { seatIndex ->
        val orderIndex = (seatIndex - normalizedAnchor + count) % count
        playerSequence[orderIndex]
    }
}

/**
 * Returns the 0-based turn-order index (`0` = Player 1) occupying physical [seatIndex]
 * when Player 1 is seated at [anchorSeatIndex].
 */
internal fun clockwiseOrderIndexForSeat(
    seatIndex: Int,
    anchorSeatIndex: Int,
    playerCount: Int
): Int {
    if (playerCount <= 0) return 0
    val normalizedAnchor = ((anchorSeatIndex % playerCount) + playerCount) % playerCount
    val normalizedSeat = ((seatIndex % playerCount) + playerCount) % playerCount
    return (normalizedSeat - normalizedAnchor + playerCount) % playerCount
}

@Serializable
enum class CommanderEliminationReason {
    LIFE,
    POISON,
    COMMANDER_DAMAGE,
    CONCEDED
}

@Serializable
data class CommanderSeat(
    val id: String,
    val name: String,
    val colorHex: Long,
    val life: Int,
    val poison: Int = 0,
    val commanderCasts: Int = 0,
    val commanderDamage: Map<String, Int> = emptyMap(),
    val conceded: Boolean = false
) {
    val commanderTaxMana: Int
        get() = commanderCasts * CommanderRules.COMMANDER_TAX_STEP

    val maxCommanderDamageTaken: Int
        get() = commanderDamage.values.maxOrNull() ?: 0

    val lethalCommanderSourceId: String?
        get() = commanderDamage.entries
            .firstOrNull { it.value >= CommanderRules.LETHAL_COMMANDER_DAMAGE }
            ?.key

    val eliminationReason: CommanderEliminationReason?
        get() = when {
            conceded -> CommanderEliminationReason.CONCEDED
            maxCommanderDamageTaken >= CommanderRules.LETHAL_COMMANDER_DAMAGE ->
                CommanderEliminationReason.COMMANDER_DAMAGE
            poison >= CommanderRules.LETHAL_POISON_COUNTERS ->
                CommanderEliminationReason.POISON
            life <= 0 -> CommanderEliminationReason.LIFE
            else -> null
        }

    val isEliminated: Boolean
        get() = eliminationReason != null

    fun commanderDamageFrom(attackerId: String): Int = commanderDamage[attackerId] ?: 0

    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player, startingLife: Int): CommanderSeat = CommanderSeat(
            id = player.id,
            name = player.name,
            colorHex = player.colorHex,
            life = startingLife
        )
    }
}

@Serializable
data class CommanderLifeSnapshot(
    val turn: Int,
    val lifeTotals: Map<String, Int>
)

@Serializable
data class CommanderMatch(
    val groupName: String,
    val startingLife: Int = CommanderRules.DEFAULT_STARTING_LIFE,
    val players: List<CommanderSeat>,
    val monarchPlayerId: String? = null,
    val initiativePlayerId: String? = null,
    val firstPlayerId: String? = null,
    val tableLayout: CommanderTableLayout = CommanderTableLayout.SIDE_BY_SIDE,
    val linkCommanderDamageToLife: Boolean = true,
    val turn: Int = 1,
    val history: List<CommanderLifeSnapshot> = emptyList(),
    val hasRecordedChanges: Boolean = false
) {
    fun seat(playerId: String): CommanderSeat? = players.firstOrNull { it.id == playerId }

    fun standingPlayers(): List<CommanderSeat> = players.filter { !it.isEliminated }

    fun eliminatedPlayers(): List<CommanderSeat> = players.filter { it.isEliminated }

    fun soleWinner(): CommanderSeat? {
        if (players.size < CommanderRules.MIN_PLAYERS) return null
        val alive = standingPlayers()
        return if (alive.size == 1) alive.first() else null
    }

    fun isFinished(): Boolean = soleWinner() != null || (players.isNotEmpty() && standingPlayers().isEmpty())

    fun totalCommanderDamageDealtBy(attackerId: String): Int =
        players.filter { it.id != attackerId }
            .sumOf { it.commanderDamageFrom(attackerId) }

    fun rankedPlayers(): List<CommanderSeat> = players.sortedWith(
        compareBy<CommanderSeat> { it.isEliminated }
            .thenByDescending { it.life }
            .thenBy { it.poison }
            .thenBy { it.maxCommanderDamageTaken }
            .thenBy { it.name.lowercase() }
    )

    fun leaderIds(): Set<String> {
        if (players.isEmpty()) return emptySet()
        soleWinner()?.let { return setOf(it.id) }
        if (!hasRecordedChanges) return emptySet()
        val alive = standingPlayers()
        val pool = alive.ifEmpty { players }
        val topLife = pool.maxOf { it.life }
        return pool.filter { it.life == topLife }.map { it.id }.toSet()
    }

    fun withLifeDelta(playerId: String, delta: Int): CommanderMatch? {
        if (delta == 0 || seat(playerId) == null) return null
        return copy(
            players = players.map { p ->
                if (p.id == playerId) p.copy(life = p.life + delta) else p
            },
            hasRecordedChanges = true
        )
    }

    fun withCommanderDamageDelta(
        targetPlayerId: String,
        attackerPlayerId: String,
        delta: Int
    ): CommanderMatch? {
        if (delta == 0 || targetPlayerId == attackerPlayerId) return null
        val target = seat(targetPlayerId) ?: return null
        if (seat(attackerPlayerId) == null) return null

        val currentDamage = target.commanderDamageFrom(attackerPlayerId)
        val nextDamage = (currentDamage + delta).coerceAtLeast(0)
        val actualDelta = nextDamage - currentDamage
        if (actualDelta == 0) return null

        val nextDamageMap = target.commanderDamage.toMutableMap().apply {
            if (nextDamage == 0) remove(attackerPlayerId) else put(attackerPlayerId, nextDamage)
        }
        val nextLife = if (linkCommanderDamageToLife) {
            target.life - actualDelta
        } else {
            target.life
        }

        return copy(
            players = players.map { p ->
                if (p.id == targetPlayerId) {
                    p.copy(life = nextLife, commanderDamage = nextDamageMap)
                } else {
                    p
                }
            },
            hasRecordedChanges = true
        )
    }

    fun withPoisonDelta(playerId: String, delta: Int): CommanderMatch? {
        if (delta == 0) return null
        val target = seat(playerId) ?: return null
        val nextPoison = (target.poison + delta).coerceAtLeast(0)
        if (nextPoison == target.poison) return null
        return copy(
            players = players.map { p ->
                if (p.id == playerId) p.copy(poison = nextPoison) else p
            },
            hasRecordedChanges = true
        )
    }

    fun withCommanderCastsDelta(playerId: String, delta: Int): CommanderMatch? {
        if (delta == 0) return null
        val target = seat(playerId) ?: return null
        val nextCasts = (target.commanderCasts + delta).coerceAtLeast(0)
        if (nextCasts == target.commanderCasts) return null
        return copy(
            players = players.map { p ->
                if (p.id == playerId) p.copy(commanderCasts = nextCasts) else p
            },
            hasRecordedChanges = true
        )
    }

    fun withMonarchToggled(playerId: String): CommanderMatch? {
        if (seat(playerId) == null) return null
        val nextMonarch = if (monarchPlayerId == playerId) null else playerId
        return copy(monarchPlayerId = nextMonarch, hasRecordedChanges = true)
    }

    fun withInitiativeToggled(playerId: String): CommanderMatch? {
        if (seat(playerId) == null) return null
        val nextInitiative = if (initiativePlayerId == playerId) null else playerId
        return copy(initiativePlayerId = nextInitiative, hasRecordedChanges = true)
    }

    fun withConcededToggled(playerId: String): CommanderMatch? {
        if (seat(playerId) == null) return null
        return copy(
            players = players.map { p ->
                if (p.id == playerId) p.copy(conceded = !p.conceded) else p
            },
            hasRecordedChanges = true
        )
    }

    fun withSwappedSeats(firstId: String, secondId: String): CommanderMatch? {
        if (firstId == secondId) return null
        val idxA = players.indexOfFirst { it.id == firstId }
        val idxB = players.indexOfFirst { it.id == secondId }
        if (idxA == -1 || idxB == -1) return null
        val mutable = players.toMutableList()
        val temp = mutable[idxA]
        mutable[idxA] = mutable[idxB]
        mutable[idxB] = temp
        return copy(players = mutable)
    }

    fun withFirstPlayer(playerId: String?): CommanderMatch {
        val valid = playerId?.takeIf { seat(it) != null }
        return copy(firstPlayerId = valid)
    }

    fun withTableLayout(layout: CommanderTableLayout): CommanderMatch =
        copy(tableLayout = layout)

    fun withLinkCommanderDamageToLife(linked: Boolean): CommanderMatch =
        copy(linkCommanderDamageToLife = linked)

    fun withNextTurn(): CommanderMatch {
        val snapshot = CommanderLifeSnapshot(
            turn = turn,
            lifeTotals = players.associate { it.id to it.life }
        )
        return copy(
            turn = turn + 1,
            history = history + snapshot,
            hasRecordedChanges = true
        )
    }

    fun resetMatch(): CommanderMatch = copy(
        players = players.map { seat ->
            seat.copy(
                life = startingLife,
                poison = 0,
                commanderCasts = 0,
                commanderDamage = emptyMap(),
                conceded = false
            )
        },
        monarchPlayerId = null,
        initiativePlayerId = null,
        firstPlayerId = null,
        turn = 1,
        history = emptyList(),
        hasRecordedChanges = false
    )

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val leaders = leaderIds()
        return CastScoreboardState(
            gameTitle = gameTitle,
            groupName = groupName,
            roundNumber = turn,
            targetScore = null,
            rankedScores = rankedPlayers().map { seat ->
                CastPlayerScore(
                    player = seat.toCorePlayer(),
                    score = seat.life,
                    roundDelta = (seat.life - startingLife).takeIf { it != 0 },
                    isLeader = seat.id in leaders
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
        if (!isLive && !hasRecordedChanges) return null

        val snapshots = buildList {
            addAll(history)
            val currentTotals = players.associate { it.id to it.life }
            val last = history.lastOrNull()
            if (last == null || last.turn != turn || last.lifeTotals != currentTotals) {
                add(CommanderLifeSnapshot(turn = turn, lifeTotals = currentTotals))
            }
        }

        val openingScores = players.associate { it.id to startingLife }
        // Older matches stored a turn-1 snapshot of starting life so the first delta could be
        // the absolute total. That row is the baseline now, not a turn.
        val lifeSnapshots = snapshots.dropWhile { snap ->
            players.all { seat -> (snap.lifeTotals[seat.id] ?: startingLife) == startingLife }
        }.ifEmpty { snapshots.takeLast(1) }
        val rounds = mutableListOf<MatchRoundSnapshot>()
        var previousTotals: Map<String, Int> = openingScores
        lifeSnapshots.forEachIndexed { idx, snap ->
            val deltas = players.associate { seat ->
                val curr = snap.lifeTotals[seat.id] ?: seat.life
                val delta = curr - (previousTotals[seat.id] ?: startingLife)
                seat.id to delta
            }
            val tags = if (idx == lifeSnapshots.lastIndex) {
                players.associate { seat ->
                    val list = buildList {
                        if (seat.id == monarchPlayerId) add("monarch")
                        if (seat.id == initiativePlayerId) add("initiative")
                        if (seat.poison >= CommanderRules.LETHAL_POISON_COUNTERS) add("poison_ko")
                        if (seat.maxCommanderDamageTaken >= CommanderRules.LETHAL_COMMANDER_DAMAGE) add("commander_ko")
                        if (seat.isEliminated) add("ko")
                    }
                    seat.id to list
                }.filterValues { it.isNotEmpty() }
            } else {
                emptyMap()
            }
            rounds += MatchRoundSnapshot(
                roundNumber = snap.turn,
                deltas = deltas,
                tags = tags
            )
            previousTotals = snap.lifeTotals
        }

        val finalScores = players.associate { it.id to it.life }
        val winners = soleWinner()?.let { listOf(it.id) } ?: leaderIds().toList()

        return CompletedMatchRecord(
            gameId = CommanderController.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = null,
            lowestScoreWins = false,
            players = players.map { it.toCorePlayer() },
            rounds = rounds,
            finalScores = finalScores,
            winnerIds = winners,
            extraHighlights = computeHighlights(),
            isLive = isLive,
            openingScores = openingScores,
            scoreKind = MatchScoreKind.RUNNING_TOTAL,
            placementRanks = finishRanks()
        )
    }

    /**
     * Last player standing is 1st. Eliminated seats follow, ordered the same way as the table
     * (remaining life, then poison, then commander damage) so a poison knockout at 40 life
     * cannot outrank the winner.
     */
    private fun finishRanks(): Map<String, Int> {
        val ordered = rankedPlayers()
        val ranks = mutableMapOf<String, Int>()
        ordered.forEachIndexed { index, seat ->
            val previous = ordered.getOrNull(index - 1)
            val tied = previous != null &&
                previous.isEliminated == seat.isEliminated &&
                previous.life == seat.life &&
                previous.poison == seat.poison &&
                previous.maxCommanderDamageTaken == seat.maxCommanderDamageTaken
            ranks[seat.id] = if (tied) ranks.getValue(previous.id) else index + 1
        }
        return ranks
    }

    private fun computeHighlights(): List<GameStatHighlight> {
        val highlights = mutableListOf<GameStatHighlight>()

        // 1. Commander Slayer — most total commander damage dealt across opponents (>= 10)
        val dealtByPlayer = players.associateWith { totalCommanderDamageDealtBy(it.id) }
        val topSlayer = dealtByPlayer.maxByOrNull { it.value }
        if (topSlayer != null && topSlayer.value >= 10) {
            highlights += GameStatHighlight(
                id = "commander_slayer",
                title = "Commander Slayer",
                playerName = topSlayer.key.name,
                detail = "${topSlayer.value} total commander damage dealt",
                tone = HighlightTone.PRIMARY
            )
        }

        // 2. Heavy Caster — highest commander tax paid (>= 4 extra mana / 2+ casts)
        val topTax = players.maxByOrNull { it.commanderCasts }
        if (topTax != null && topTax.commanderCasts >= 2) {
            highlights += GameStatHighlight(
                id = "commander_heavy_caster",
                title = "Heavy Caster",
                playerName = topTax.name,
                detail = "+${topTax.commanderTaxMana} commander tax (${topTax.commanderCasts} casts)",
                tone = HighlightTone.TERTIARY
            )
        }

        // 3. Toxic Threat — highest poison counters taken (>= 5)
        val topPoison = players.maxByOrNull { it.poison }
        if (topPoison != null && topPoison.poison >= 5) {
            highlights += GameStatHighlight(
                id = "commander_toxic",
                title = "Toxic Target",
                playerName = topPoison.name,
                detail = "${topPoison.poison} poison counters",
                tone = HighlightTone.ERROR
            )
        }

        // 4. Crown Holder — finished as the Monarch
        monarchPlayerId?.let { id ->
            seat(id)?.let { monarch ->
                highlights += GameStatHighlight(
                    id = "commander_monarch",
                    title = "The Monarch",
                    playerName = monarch.name,
                    detail = "Held the crown at end of match",
                    tone = HighlightTone.SECONDARY
                )
            }
        }

        return highlights
    }
}

@Serializable
enum class CommanderActionType {
    ADJUST_LIFE,
    ADJUST_COMMANDER_DAMAGE,
    ADJUST_POISON,
    ADJUST_COMMANDER_CASTS,
    TOGGLE_MONARCH,
    TOGGLE_INITIATIVE,
    TOGGLE_CONCEDED,
    SWAP_SEATS,
    SET_FIRST_PLAYER,
    SET_TABLE_LAYOUT,
    SET_LINK_COMMANDER_LIFE,
    NEXT_TURN,
    UNDO,
    REMATCH
}

@Serializable
data class CommanderRemoteAction(
    val type: CommanderActionType,
    val playerId: String? = null,
    val sourcePlayerId: String? = null,
    val delta: Int? = null,
    val flag: Boolean? = null,
    val tableLayout: CommanderTableLayout? = null
)

object CommanderSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: CommanderMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): CommanderMatch? =
        runCatching { json.decodeFromString<CommanderMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: CommanderRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): CommanderRemoteAction? =
        runCatching { json.decodeFromString<CommanderRemoteAction>(actionJson) }.getOrNull()
}
