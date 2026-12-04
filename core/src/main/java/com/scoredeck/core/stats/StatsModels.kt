package com.scoredeck.core.stats

import com.scoredeck.core.model.Player
import java.util.UUID

/**
 * Per-round delta and optional game-specific event tags for a single round of any game.
 *
 * Games can attach arbitrary tag strings per player (e.g. "bust", "flip7", "x2")
 * while keeping the core score progression completely game-agnostic.
 */
data class MatchRoundSnapshot(
    val roundNumber: Int,
    val deltas: Map<String, Int>,
    val tags: Map<String, List<String>> = emptyMap()
)

enum class HighlightTone {
    PRIMARY,
    SECONDARY,
    TERTIARY,
    ERROR
}

/**
 * A single callout / award badge shown in a match's stat summary.
 * Generic awards (Best Round, Comeback, Thriller, etc.) are computed automatically by `:stats`;
 * individual game plugins can append game-specific awards via [CompletedMatchRecord.extraHighlights].
 */
data class GameStatHighlight(
    val id: String,
    val title: String,
    val playerName: String? = null,
    val detail: String,
    val tone: HighlightTone = HighlightTone.PRIMARY
)

/**
 * Game-agnostic record of a completed (or live-previewed) match shared across all ScoreDeck sub-apps.
 */
data class CompletedMatchRecord(
    val id: String = UUID.randomUUID().toString(),
    val gameId: String,
    val gameTitle: String,
    val groupName: String,
    val completedAtEpochMs: Long,
    val targetScore: Int? = null,
    val lowestScoreWins: Boolean = false,
    val players: List<Player>,
    val rounds: List<MatchRoundSnapshot>,
    val finalScores: Map<String, Int>,
    val winnerIds: List<String>,
    val extraHighlights: List<GameStatHighlight> = emptyList(),
    val isLive: Boolean = false
) {
    val roundCount: Int
        get() = rounds.size

    fun rankedPlayers(): List<Player> {
        val comparator = if (lowestScoreWins) {
            compareBy<Player> { finalScores[it.id] ?: 0 }
        } else {
            compareByDescending<Player> { finalScores[it.id] ?: 0 }
        }
        return players.sortedWith(comparator.thenBy { it.name.lowercase() })
    }

    fun winners(): List<Player> =
        players.filter { it.id in winnerIds }
}
