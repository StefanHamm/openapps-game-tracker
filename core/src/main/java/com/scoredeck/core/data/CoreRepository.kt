package com.scoredeck.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.scoredeck.core.model.AppLanguage
import com.scoredeck.core.model.CoreSettings
import com.scoredeck.core.model.DEFAULT_NAV_BAR_AUTO_HIDE_SECONDS
import com.scoredeck.core.model.NavBarPosition
import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.model.ThemeMode
import com.scoredeck.core.model.sanitizeNavBarAutoHideSeconds
import com.scoredeck.core.ui.theme.GroupAccentPalette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

val Context.scoreDeckDataStore: DataStore<Preferences> by preferencesDataStore(name = "scoredeck_prefs")

data class PersistedCoreData(
    val settings: CoreSettings,
    val groups: List<PlayerGroup>,
    val deletedGroups: List<PlayerGroup> = emptyList()
)

class CoreRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val LANGUAGE = stringPreferencesKey("language")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val COLLAPSE_NAV_BAR_WHEN_IDLE = booleanPreferencesKey("collapse_nav_bar_when_idle")
        val NAV_BAR_POSITION = stringPreferencesKey("nav_bar_position")
        val NAV_BAR_AUTO_HIDE_SECONDS = intPreferencesKey("nav_bar_auto_hide_seconds")
        val SWIPE_TABS_BETWEEN_SCREENS = booleanPreferencesKey("swipe_tabs_between_screens")
        val SWIPE_NAV_BUBBLE = booleanPreferencesKey("swipe_nav_bubble")
        val GROUPS_JSON = stringPreferencesKey("groups_json")
        val DELETED_GROUPS_JSON = stringPreferencesKey("deleted_groups_json")
    }

    val coreDataFlow: Flow<PersistedCoreData> = context.scoreDeckDataStore.data.map { prefs ->
        val settings = CoreSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            language = prefs[Keys.LANGUAGE]?.let { AppLanguage.fromTag(it) } ?: AppLanguage.SYSTEM,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            collapseNavBarWhenIdle = prefs[Keys.COLLAPSE_NAV_BAR_WHEN_IDLE] ?: true,
            navBarPosition = prefs[Keys.NAV_BAR_POSITION]
                ?.let { runCatching { NavBarPosition.valueOf(it) }.getOrNull() }
                ?: NavBarPosition.CENTER,
            navBarAutoHideSeconds = prefs[Keys.NAV_BAR_AUTO_HIDE_SECONDS]
                ?.let(::sanitizeNavBarAutoHideSeconds)
                ?: DEFAULT_NAV_BAR_AUTO_HIDE_SECONDS,
            swipeTabsBetweenScreens = prefs[Keys.SWIPE_TABS_BETWEEN_SCREENS] ?: true,
            swipeNavBubble = prefs[Keys.SWIPE_NAV_BUBBLE] ?: true
        )

        val groupsJson = prefs[Keys.GROUPS_JSON]
        val groups = if (groupsJson == null) {
            defaultStarterGroups()
        } else {
            runCatching { decodeGroups(groupsJson) }.getOrElse { emptyList() }
        }
        val deletedGroups = prefs[Keys.DELETED_GROUPS_JSON]?.let { json ->
            runCatching { decodeGroups(json) }.getOrElse { emptyList() }
        }.orEmpty()

        PersistedCoreData(
            settings = settings,
            groups = groups,
            deletedGroups = DeletedGroupList.sanitize(groups, deletedGroups)
        )
    }

    suspend fun saveSettings(settings: CoreSettings) {
        context.scoreDeckDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = settings.dynamicColor
            prefs[Keys.LANGUAGE] = settings.language.tag
            prefs[Keys.KEEP_SCREEN_ON] = settings.keepScreenOn
            prefs[Keys.COLLAPSE_NAV_BAR_WHEN_IDLE] = settings.collapseNavBarWhenIdle
            prefs[Keys.NAV_BAR_POSITION] = settings.navBarPosition.name
            prefs[Keys.NAV_BAR_AUTO_HIDE_SECONDS] = sanitizeNavBarAutoHideSeconds(settings.navBarAutoHideSeconds)
            prefs[Keys.SWIPE_TABS_BETWEEN_SCREENS] = settings.swipeTabsBetweenScreens
            prefs[Keys.SWIPE_NAV_BUBBLE] = settings.swipeNavBubble
        }
    }

    suspend fun saveGroups(groups: List<PlayerGroup>) {
        context.scoreDeckDataStore.edit { prefs ->
            prefs[Keys.GROUPS_JSON] = encodeGroups(groups)
        }
    }

    suspend fun saveGroupLists(groups: List<PlayerGroup>, deletedGroups: List<PlayerGroup>) {
        context.scoreDeckDataStore.edit { prefs ->
            prefs[Keys.GROUPS_JSON] = encodeGroups(groups)
            prefs[Keys.DELETED_GROUPS_JSON] = encodeGroups(deletedGroups)
        }
    }

    companion object {
        fun defaultStarterGroups(): List<PlayerGroup> = listOf(
            PlayerGroup(
                id = "starter-friday-crew",
                name = "Friday Card Crew",
                accentColorHex = GroupAccentPalette[0],
                players = listOf(
                    Player(id = "p-alex", name = "Alex", colorHex = GroupAccentPalette[0]),
                    Player(id = "p-maya", name = "Maya", colorHex = GroupAccentPalette[1]),
                    Player(id = "p-leo", name = "Leo", colorHex = GroupAccentPalette[2]),
                    Player(id = "p-nina", name = "Nina", colorHex = GroupAccentPalette[3])
                )
            ),
            PlayerGroup(
                id = "starter-family-table",
                name = "Family Table",
                accentColorHex = GroupAccentPalette[1],
                players = listOf(
                    Player(id = "p-sam", name = "Sam", colorHex = GroupAccentPalette[4]),
                    Player(id = "p-clara", name = "Clara", colorHex = GroupAccentPalette[5]),
                    Player(id = "p-ben", name = "Ben", colorHex = GroupAccentPalette[6])
                )
            )
        )

        fun encodePlayers(players: List<Player>): JSONArray {
            val playersArr = JSONArray()
            players.forEach { player ->
                playersArr.put(
                    JSONObject().apply {
                        put("id", player.id)
                        put("name", player.name)
                        put("colorHex", player.colorHex)
                    }
                )
            }
            return playersArr
        }

        fun decodePlayers(playersArr: JSONArray): List<Player> = buildList {
            for (i in 0 until playersArr.length()) {
                val pObj = playersArr.getJSONObject(i)
                add(
                    Player(
                        id = pObj.getString("id"),
                        name = pObj.getString("name"),
                        colorHex = pObj.getLong("colorHex")
                    )
                )
            }
        }

        fun encodeGroups(groups: List<PlayerGroup>): String {
            val array = JSONArray()
            groups.forEach { group ->
                val obj = JSONObject().apply {
                    put("id", group.id)
                    put("name", group.name)
                    put("accentColorHex", group.accentColorHex)
                    put("players", encodePlayers(group.players))
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeGroups(json: String): List<PlayerGroup> {
            val array = JSONArray(json)
            return buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        PlayerGroup(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            accentColorHex = obj.getLong("accentColorHex"),
                            players = decodePlayers(obj.getJSONArray("players"))
                        )
                    )
                }
            }
        }
    }
}
