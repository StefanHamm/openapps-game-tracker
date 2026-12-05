package com.scoredeck.stats.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.GameStatHighlight
import com.scoredeck.core.stats.HighlightTone
import com.scoredeck.core.stats.MatchRoundSnapshot
import com.scoredeck.core.stats.MatchScoreKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

val Context.scoreDeckStatsDataStore: DataStore<Preferences> by preferencesDataStore(name = "scoredeck_stats_prefs")

@Serializable
private data class PlayerDto(
    val id: String,
    val name: String,
    val colorHex: Long
)

@Serializable
private data class RoundDto(
    val roundNumber: Int,
    val deltas: Map<String, Int>,
    val tags: Map<String, List<String>> = emptyMap()
)

@Serializable
private data class HighlightDto(
    val id: String,
    val title: String,
    val playerName: String? = null,
    val detail: String,
    val tone: String = HighlightTone.PRIMARY.name
)

@Serializable
private data class CompletedMatchDto(
    val id: String,
    val gameId: String,
    val gameTitle: String,
    val groupName: String,
    val completedAtEpochMs: Long,
    val targetScore: Int? = null,
    val lowestScoreWins: Boolean = false,
    val players: List<PlayerDto>,
    val rounds: List<RoundDto>,
    val finalScores: Map<String, Int>,
    val winnerIds: List<String>,
    val extraHighlights: List<HighlightDto> = emptyList(),
    val openingScores: Map<String, Int> = emptyMap(),
    val scoreKind: String = MatchScoreKind.POINTS.name,
    val placementRanks: Map<String, Int> = emptyMap()
)

object StatsMatchCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatches(matches: List<CompletedMatchRecord>): String {
        val dtos = matches.map { match ->
            CompletedMatchDto(
                id = match.id,
                gameId = match.gameId,
                gameTitle = match.gameTitle,
                groupName = match.groupName,
                completedAtEpochMs = match.completedAtEpochMs,
                targetScore = match.targetScore,
                lowestScoreWins = match.lowestScoreWins,
                players = match.players.map { PlayerDto(it.id, it.name, it.colorHex) },
                rounds = match.rounds.map { RoundDto(it.roundNumber, it.deltas, it.tags) },
                finalScores = match.finalScores,
                winnerIds = match.winnerIds,
                openingScores = match.openingScores,
                scoreKind = match.scoreKind.name,
                placementRanks = match.placementRanks,
                extraHighlights = match.extraHighlights.map {
                    HighlightDto(
                        id = it.id,
                        title = it.title,
                        playerName = it.playerName,
                        detail = it.detail,
                        tone = it.tone.name
                    )
                }
            )
        }
        return json.encodeToString(dtos)
    }

    fun decodeMatches(rawJson: String): List<CompletedMatchRecord> {
        val dtos = runCatching { json.decodeFromString<List<CompletedMatchDto>>(rawJson) }
            .getOrElse { return emptyList() }
        return dtos.map { dto ->
            val normalized = normalizeLegacyCommander(dto)
            CompletedMatchRecord(
                id = normalized.id,
                gameId = normalized.gameId,
                gameTitle = normalized.gameTitle,
                groupName = normalized.groupName,
                completedAtEpochMs = normalized.completedAtEpochMs,
                targetScore = normalized.targetScore,
                lowestScoreWins = normalized.lowestScoreWins,
                players = normalized.players.map { Player(it.id, it.name, it.colorHex) },
                rounds = normalized.rounds.map { MatchRoundSnapshot(it.roundNumber, it.deltas, it.tags) },
                finalScores = normalized.finalScores,
                winnerIds = normalized.winnerIds,
                extraHighlights = normalized.extraHighlights.map { h ->
                    GameStatHighlight(
                        id = h.id,
                        title = h.title,
                        playerName = h.playerName,
                        detail = h.detail,
                        tone = runCatching { HighlightTone.valueOf(h.tone) }
                            .getOrDefault(HighlightTone.PRIMARY)
                    )
                },
                isLive = false,
                openingScores = normalized.openingScores,
                scoreKind = runCatching { MatchScoreKind.valueOf(normalized.scoreKind) }
                    .getOrDefault(MatchScoreKind.POINTS),
                placementRanks = normalized.placementRanks
            )
        }
    }

    /**
     * Older Commander records stored the first snapshot as an absolute life total, so sitting
     * down at 40 life looked like a +40 scoring round. Split that snapshot into the opening life
     * and keep later snapshots as real turn-to-turn changes.
     */
    private fun normalizeLegacyCommander(dto: CompletedMatchDto): CompletedMatchDto {
        if (dto.gameId != "commander") return dto
        if (dto.scoreKind != MatchScoreKind.POINTS.name) return dto
        if (dto.openingScores.isNotEmpty() || dto.rounds.isEmpty()) return dto
        val opening = dto.rounds.first().deltas
        val turns = dto.rounds.drop(1)
        return dto.copy(
            rounds = turns,
            openingScores = opening,
            scoreKind = MatchScoreKind.RUNNING_TOTAL.name,
            placementRanks = legacyCommanderPlacement(dto)
        )
    }

    private fun legacyCommanderPlacement(dto: CompletedMatchDto): Map<String, Int> {
        val winners = dto.players.filter { it.id in dto.winnerIds }
        val rest = dto.players
            .filter { it.id !in dto.winnerIds }
            .sortedWith(
                compareByDescending<PlayerDto> { dto.finalScores[it.id] ?: 0 }
                    .thenBy { it.name.lowercase() }
            )
        if (winners.isEmpty()) {
            return rest.mapIndexed { index, player -> player.id to (index + 1) }.toMap()
        }
        val ranks = mutableMapOf<String, Int>()
        winners.forEach { ranks[it.id] = 1 }
        rest.forEachIndexed { index, player ->
            ranks[player.id] = winners.size + index + 1
        }
        return ranks
    }
}

class StatsRepository(private val context: Context) {

    private object Keys {
        val COMPLETED_MATCHES_JSON = stringPreferencesKey("completed_matches_json")
    }

    val matchesFlow: Flow<List<CompletedMatchRecord>> =
        context.scoreDeckStatsDataStore.data.map { prefs ->
            val raw = prefs[Keys.COMPLETED_MATCHES_JSON] ?: return@map emptyList()
            StatsMatchCodec.decodeMatches(raw)
                .sortedByDescending { it.completedAtEpochMs }
        }

    suspend fun saveMatches(matches: List<CompletedMatchRecord>) {
        val trimmed = matches
            .sortedByDescending { it.completedAtEpochMs }
            .take(MAX_STORED_MATCHES)
        context.scoreDeckStatsDataStore.edit { prefs ->
            prefs[Keys.COMPLETED_MATCHES_JSON] = StatsMatchCodec.encodeMatches(trimmed)
        }
    }

    companion object {
        const val MAX_STORED_MATCHES = 500
    }
}
