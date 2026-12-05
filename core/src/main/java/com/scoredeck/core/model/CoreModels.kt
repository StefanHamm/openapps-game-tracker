package com.scoredeck.core.model

import com.scoredeck.core.R
import java.util.UUID

enum class AppTab {
    GROUPS,
    GAME,
    STATS,
    SETTINGS
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AppLanguage(val tag: String, val labelRes: Int) {
    SYSTEM("", R.string.lang_system),
    ENGLISH("en", R.string.lang_en),
    GERMAN("de", R.string.lang_de),
    SPANISH("es", R.string.lang_es),
    FRENCH("fr", R.string.lang_fr);

    companion object {
        fun fromTag(tag: String): AppLanguage =
            entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: SYSTEM
    }
}

data class Player(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val colorHex: Long
)

data class PlayerGroup(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val accentColorHex: Long,
    val players: List<Player>
)

data class CoreSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val keepScreenOn: Boolean = true
)

/**
 * Game-agnostic scoreboard snapshot that any specialized game app can provide
 * to the shared Cast / Big Screen presentation mode.
 */
data class CastPlayerScore(
    val player: Player,
    val score: Int,
    val roundDelta: Int? = null,
    val isLeader: Boolean = false
)

data class CastScoreboardState(
    val gameTitle: String,
    val groupName: String,
    val roundNumber: Int,
    val targetScore: Int? = null,
    val rankedScores: List<CastPlayerScore>
)

/**
 * Snapshot of an already-running match that would be replaced if the user taps
 * Play on a group in the Groups screen.
 */
data class ActiveGroupPlayMatch(
    val gameTitle: String? = null,
    val activeGroupName: String? = null,
    val canSaveProgress: Boolean = false,
    val isSyncedGuest: Boolean = false
)
