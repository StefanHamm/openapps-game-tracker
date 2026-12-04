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
    val extraHighlights: List<HighlightDto> = emptyList()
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
            CompletedMatchRecord(
                id = dto.id,
                gameId = dto.gameId,
                gameTitle = dto.gameTitle,
                groupName = dto.groupName,
                completedAtEpochMs = dto.completedAtEpochMs,
                targetScore = dto.targetScore,
                lowestScoreWins = dto.lowestScoreWins,
                players = dto.players.map { Player(it.id, it.name, it.colorHex) },
                rounds = dto.rounds.map { MatchRoundSnapshot(it.roundNumber, it.deltas, it.tags) },
                finalScores = dto.finalScores,
                winnerIds = dto.winnerIds,
                extraHighlights = dto.extraHighlights.map { h ->
                    GameStatHighlight(
                        id = h.id,
                        title = h.title,
                        playerName = h.playerName,
                        detail = h.detail,
                        tone = runCatching { HighlightTone.valueOf(h.tone) }
                            .getOrDefault(HighlightTone.PRIMARY)
                    )
                },
                isLive = false
            )
        }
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
