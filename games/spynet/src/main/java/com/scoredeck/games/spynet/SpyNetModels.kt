package com.scoredeck.games.spynet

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

/**
 * SpyNet (Richard Garfield) is scored once, when every mission is revealed.
 * Each star on a mission is one point. Conditional missions score only if their
 * end condition is met. With four players the two partners share one total.
 * Funding cards never add points; the side with more of them wins a star tie.
 */
object SpyNetRules {
    const val MIN_PLAYERS = 2
    const val MAX_PLAYERS = 4
    const val TEAM_PLAYERS = 4
    const val FUNDING_CARDS = 10
    const val MIN_STARS = 1
    const val MAX_STARS = 3
    const val MAX_MISSIONS = 32
    const val TEAM_A = "a"
    const val TEAM_B = "b"
}

@Serializable
enum class SpyNetMode {
    SOLO,
    TEAMS
}

@Serializable
data class SpyNetMission(
    val id: String,
    val stars: Int,
    val conditional: Boolean = false,
    val conditionMet: Boolean = false
) {
    val counts: Boolean
        get() = !conditional || conditionMet
}

@Serializable
data class SpyNetPlayer(
    val id: String,
    val name: String,
    val colorHex: Long,
    val teamId: String? = null,
    val missions: List<SpyNetMission> = emptyList(),
    val funding: Int = 0
) {
    fun countingStars(): Int = missions.filter { it.counts }.sumOf { it.stars }

    fun pendingStars(): Int = missions.filter { it.conditional && !it.conditionMet }.sumOf { it.stars }

    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)
}

data class SpyNetSide(
    val id: String,
    val playerIds: List<String>,
    val stars: Int,
    val funding: Int
)

@Serializable
data class SpyNetMatch(
    val groupName: String,
    val mode: SpyNetMode,
    val players: List<SpyNetPlayer>
) {
    val fundingInPlay: Int
        get() = players.sumOf { it.funding }

    fun hasAnyRecordedProgress(): Boolean =
        players.any { it.missions.isNotEmpty() || it.funding > 0 }

    fun playersMissingEntry(): List<SpyNetPlayer> =
        players.filter { it.missions.isEmpty() && it.funding == 0 }

    fun hasDecisiveProgress(): Boolean =
        players.any { it.countingStars() > 0 || it.funding > 0 }

    fun player(id: String): SpyNetPlayer? = players.firstOrNull { it.id == id }

    fun sides(): List<SpyNetSide> {
        if (mode == SpyNetMode.TEAMS) {
            return players
                .groupBy { it.teamId ?: SpyNetRules.TEAM_A }
                .map { (teamId, members) ->
                    SpyNetSide(
                        id = teamId,
                        playerIds = members.map { it.id },
                        stars = members.sumOf { it.countingStars() },
                        funding = members.sumOf { it.funding }
                    )
                }
        }
        return players.map { player ->
            SpyNetSide(
                id = player.id,
                playerIds = listOf(player.id),
                stars = player.countingStars(),
                funding = player.funding
            )
        }
    }

    fun sideOf(playerId: String): SpyNetSide? =
        sides().firstOrNull { playerId in it.playerIds }

    fun rankedSides(): List<SpyNetSide> =
        sides().sortedWith(
            compareByDescending<SpyNetSide> { it.stars }
                .thenByDescending { it.funding }
                .thenBy { side ->
                    side.playerIds.joinToString { id ->
                        player(id)?.name?.lowercase().orEmpty()
                    }
                }
        )

    fun winningSides(): List<SpyNetSide> {
        if (!hasDecisiveProgress()) return emptyList()
        val all = sides()
        val bestStars = all.maxOf { it.stars }
        val tied = all.filter { it.stars == bestStars }
        val bestFunding = tied.maxOf { it.funding }
        return tied.filter { it.funding == bestFunding }
    }

    fun winningPlayerIds(): List<String> = winningSides().flatMap { it.playerIds }

    fun decidedByFunding(): Boolean {
        val winners = winningSides()
        if (winners.size != 1) return false
        val bestStars = winners.first().stars
        return sides().count { it.stars == bestStars } > 1
    }

    fun isSharedLead(): Boolean = winningSides().size > 1

    fun withMission(playerId: String, mission: SpyNetMission): SpyNetMatch? {
        val owner = player(playerId) ?: return null
        if (mission.stars !in SpyNetRules.MIN_STARS..SpyNetRules.MAX_STARS) return null
        if (owner.missions.size >= SpyNetRules.MAX_MISSIONS) return null
        val stored = mission.copy(conditionMet = mission.conditional && mission.conditionMet)
        return copy(
            players = players.map { player ->
                if (player.id == playerId) player.copy(missions = player.missions + stored) else player
            }
        )
    }

    fun withoutMission(playerId: String, missionId: String): SpyNetMatch? {
        val owner = player(playerId) ?: return null
        if (owner.missions.none { it.id == missionId }) return null
        return copy(
            players = players.map { player ->
                if (player.id == playerId) {
                    player.copy(missions = player.missions.filterNot { it.id == missionId })
                } else {
                    player
                }
            }
        )
    }

    fun withConditionToggled(playerId: String, missionId: String): SpyNetMatch? {
        val owner = player(playerId) ?: return null
        val mission = owner.missions.firstOrNull { it.id == missionId } ?: return null
        if (!mission.conditional) return null
        return copy(
            players = players.map { player ->
                if (player.id != playerId) {
                    player
                } else {
                    player.copy(
                        missions = player.missions.map { entry ->
                            if (entry.id == missionId) entry.copy(conditionMet = !entry.conditionMet) else entry
                        }
                    )
                }
            }
        )
    }

    fun withFunding(playerId: String, delta: Int): SpyNetMatch? {
        if (delta == 0) return null
        val owner = player(playerId) ?: return null
        val next = owner.funding + delta
        if (next < 0) return null
        val total = fundingInPlay - owner.funding + next
        if (total > SpyNetRules.FUNDING_CARDS) return null
        return copy(
            players = players.map { player ->
                if (player.id == playerId) player.copy(funding = next) else player
            }
        )
    }

    fun resetScores(): SpyNetMatch =
        copy(players = players.map { it.copy(missions = emptyList(), funding = 0) })

    fun rankedPlayers(): List<SpyNetPlayer> {
        val order = rankedSides().flatMap { it.playerIds }.withIndex().associate { it.value to it.index }
        return players.sortedWith(
            compareBy<SpyNetPlayer> { order[it.id] ?: Int.MAX_VALUE }.thenBy { it.name.lowercase() }
        )
    }

    fun toMatchRecord(
        gameTitle: String,
        completedAtEpochMs: Long,
        isLive: Boolean
    ): CompletedMatchRecord? {
        if (players.isEmpty()) return null
        if (!isLive && !hasAnyRecordedProgress()) return null

        val finalScores = players.associate { it.id to (sideOf(it.id)?.stars ?: 0) }
        val tags = players.associate { player ->
            player.id to buildList {
                add("stars:${player.countingStars()}")
                add("funding:${player.funding}")
                val pending = player.pendingStars()
                if (pending > 0) add("pending:$pending")
                when (player.teamId) {
                    SpyNetRules.TEAM_A -> add("team_a")
                    SpyNetRules.TEAM_B -> add("team_b")
                    else -> add("solo")
                }
            }
        }

        return CompletedMatchRecord(
            gameId = SpyNetController.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = null,
            lowestScoreWins = false,
            players = players.map { it.toCorePlayer() },
            rounds = listOf(
                MatchRoundSnapshot(
                    roundNumber = 1,
                    deltas = finalScores,
                    tags = tags
                )
            ),
            finalScores = finalScores,
            winnerIds = winningPlayerIds(),
            extraHighlights = highlights(),
            isLive = isLive
        )
    }

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val winners = winningPlayerIds().toSet()
        return CastScoreboardState(
            gameTitle = gameTitle,
            groupName = groupName,
            roundNumber = 1,
            targetScore = null,
            rankedScores = rankedPlayers().map { player ->
                CastPlayerScore(
                    player = player.toCorePlayer(),
                    score = sideOf(player.id)?.stars ?: 0,
                    roundDelta = player.countingStars(),
                    isLeader = player.id in winners
                )
            }
        )
    }

    private fun highlights(): List<GameStatHighlight> {
        val notes = mutableListOf<GameStatHighlight>()
        val topStars = players.maxOfOrNull { it.countingStars() } ?: 0
        if (topStars > 0) {
            val leaders = players.filter { it.countingStars() == topStars }
            notes += GameStatHighlight(
                id = "spynet_most_stars",
                title = "Most mission stars",
                playerName = leaders.joinToString(" & ") { it.name },
                detail = "$topStars stars",
                tone = HighlightTone.PRIMARY
            )
        }
        val winners = winningSides()
        if (decidedByFunding() && winners.size == 1) {
            val side = winners.first()
            val names = side.playerIds.mapNotNull { player(it)?.name }.joinToString(" & ")
            notes += GameStatHighlight(
                id = "spynet_funding_tiebreak",
                title = "Funding tiebreak",
                playerName = names,
                detail = "${side.stars} stars, ${side.funding} funding cards",
                tone = HighlightTone.TERTIARY
            )
        }
        if (isSharedLead()) {
            notes += GameStatHighlight(
                id = "spynet_shared_win",
                title = "Shared victory",
                detail = "Tied on stars and funding",
                tone = HighlightTone.SECONDARY
            )
        }
        return notes
    }
}

@Serializable
enum class SpyNetActionType {
    ADD_MISSION,
    REMOVE_MISSION,
    TOGGLE_CONDITION,
    ADD_FUNDING,
    REMATCH
}

@Serializable
data class SpyNetRemoteAction(
    val type: SpyNetActionType,
    val playerId: String? = null,
    val missionId: String? = null,
    val stars: Int? = null,
    val conditional: Boolean? = null,
    val fundingDelta: Int? = null
)

object SpyNetSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: SpyNetMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): SpyNetMatch? =
        runCatching { json.decodeFromString<SpyNetMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: SpyNetRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): SpyNetRemoteAction? =
        runCatching { json.decodeFromString<SpyNetRemoteAction>(actionJson) }.getOrNull()
}
