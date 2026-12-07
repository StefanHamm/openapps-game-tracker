package com.scoredeck.core

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.model.ActiveGroupPlayMatch
import com.scoredeck.core.model.AppLanguage
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.ComponentKind
import com.scoredeck.core.model.ComponentVersion
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.model.ScoreDeckCoreVersion
import com.scoredeck.core.model.ThemeMode
import com.scoredeck.core.ui.ScoreDeckShell
import com.scoredeck.core.ui.components.RankedScoreboardTv
import com.scoredeck.core.ui.theme.DefaultDarkColorScheme
import com.scoredeck.core.ui.theme.DefaultLightColorScheme
import com.scoredeck.core.ui.theme.ScoreDeckTheme
import com.scoredeck.core.viewmodel.CoreAppViewModel
import com.scoredeck.core.viewmodel.CoreUiState

/**
 * Base Activity for any ScoreDeck sub-app.
 *
 * Sub-apps simply extend this class and supply their own brand metadata + center Game screen,
 * while automatically inheriting:
 * - Material 3 Expressive Light & Dark Theme + Material You dynamic color support
 * - Multi-language runtime switching (en, de, es, fr)
 * - Persistent Player Groups CRUD
 * - Floating pill dock & top bar slots for optional `:cast`, `:sync`, and `:stats` modules
 * - Edge-to-edge system bars & Keep Screen Awake behavior
 */
abstract class BaseScoreDeckActivity : AppCompatActivity() {

    protected val coreViewModel: CoreAppViewModel by viewModels()

    /** Resource id for the app's own title (used in top bar, About, and feedback). */
    @StringRes
    open val appTitleRes: Int? = null

    /** Optional resource id for the top-bar subtitle (leave null for single-game apps). */
    @StringRes
    open val appSubtitleRes: Int? = null

    /** Optional in-app artwork drawable used at the top left when no game plugin supplies one. */
    @DrawableRes
    open val brandIconRes: Int? = null

    /** App version name (e.g. `BuildConfig.VERSION_NAME`), formatted automatically into [versionLabel]. */
    open val appVersionName: String? = null

    /** App version code (e.g. `BuildConfig.VERSION_CODE`), formatted automatically into [versionLabel]. */
    open val appVersionCode: Int? = null

    open val appTitle: String
        get() = appTitleRes?.let(::getString).orEmpty()

    open val appSubtitle: String
        get() = appSubtitleRes?.let(::getString).orEmpty()

    open val versionLabel: String
        get() {
            val name = appVersionName
            val code = appVersionCode
            return if (name != null && code != null) {
                getString(R.string.settings_version_format, appTitle, name, code)
            } else {
                ""
            }
        }

    open val brandIcon: ImageVector = Icons.Rounded.Style
    open val lightColorScheme: ColorScheme = DefaultLightColorScheme
    open val darkColorScheme: ColorScheme = DefaultDarkColorScheme

    open val supportsLocalSync: Boolean = false

    open val supportsCast: Boolean = false

    /** Recipient email for Settings -> Give Feedback (override per app or via `feedback_email` string). */
    open val feedbackEmail: String
        get() = getString(R.string.feedback_email)

    @Composable
    open fun rememberAppTitle(): String = appTitleRes?.let { stringResource(it) } ?: appTitle

    @Composable
    open fun rememberAppSubtitle(): String = appSubtitleRes?.let { stringResource(it) } ?: appSubtitle

    @Composable
    open fun rememberVersionLabel(): String {
        val name = appVersionName
        val code = appVersionCode
        return if (name != null && code != null) {
            val title = appTitleRes?.let { stringResource(it) } ?: appTitle
            stringResource(R.string.settings_version_format, title, name, code)
        } else {
            versionLabel
        }
    }

    @Composable
    open fun rememberBrandIcon(): ImageVector = brandIcon

    /** In-app icon artwork shown at the top left, without the launcher background. */
    @Composable
    open fun rememberBrandLauncherForegroundRes(): Int? = brandIconRes

    @Composable
    open fun rememberLightColorScheme(): ColorScheme = lightColorScheme

    @Composable
    open fun rememberDarkColorScheme(): ColorScheme = darkColorScheme

    @Composable
    open fun rememberComponentVersions(): List<ComponentVersion> = listOf(
        ComponentVersion(
            id = "core",
            displayName = stringResource(R.string.settings_module_core),
            versionName = ScoreDeckCoreVersion.VERSION_NAME,
            kind = ComponentKind.MODULE
        )
    )

    @Composable
    open fun isLocalSyncActive(): Boolean = false

    @Composable
    open fun localSyncPeerCount(): Int = 0

    open fun onOpenLocalSync() = Unit

    @Composable
    open fun LocalSyncOverlay() = Unit

    @Composable
    open fun isCastActive(): Boolean = false

    open fun onOpenCast() = Unit

    @Composable
    open fun CastOverlay() = Unit

    open val hasStatsTab: Boolean = false

    @Composable
    open fun StatsTabContent() = Unit

    @Composable
    open fun StatsOverlay() = Unit

    @Composable
    abstract fun rememberCastScoreboard(): CastScoreboardState?

    @Composable
    abstract fun isGameRunning(): Boolean

    @Composable
    open fun currentGameRound(): Int? = rememberCastScoreboard()?.roundNumber

    @Composable
    open fun currentGameGroupName(): String? =
        rememberCastScoreboard()?.groupName?.takeIf { it.isNotBlank() }

    abstract fun onPlayWithGroup(group: PlayerGroup)

    /**
     * Replaces an already-running match with [group], optionally archiving the running
     * match to stats first when [savePrevious] is true.
     */
    open fun onReplaceGameWithGroup(group: PlayerGroup, savePrevious: Boolean) {
        onPlayWithGroup(group)
    }

    /** Opens the target game's already-running match without resetting it. */
    open fun onResumeGroupPlayGame() = Unit

    /** Games the Groups screen can start from Select game. One entry hides that button. */
    @Composable
    open fun rememberPlayableGames(): List<GameDescriptor> = emptyList()

    /** Running matches keyed by game id, so Select game can warn before replacing one. */
    @Composable
    open fun rememberActiveMatchesByGame(): Map<String, ActiveGroupPlayMatch> = emptyMap()

    /** Starts [group] in [game], including when that game is not the current Play target. */
    open fun onPlayGroupWithGame(group: PlayerGroup, game: GameDescriptor) {
        onPlayWithGroup(group)
    }

    /** Replaces [game]'s running match with [group]. */
    open fun onReplaceGroupWithGame(group: PlayerGroup, game: GameDescriptor, savePrevious: Boolean) {
        onReplaceGameWithGroup(group, savePrevious)
    }

    /** Opens [game]'s already-running match without resetting it. */
    open fun onResumeGroupGame(game: GameDescriptor) {
        onResumeGroupPlayGame()
    }

    /** Game the Groups Play button will start, when one is known. */
    @Composable
    open fun rememberGroupPlayGame(): GameDescriptor? = null

    /**
     * Describes the running match that tapping Play in Groups would overwrite, or null
     * when the target game has no active match.
     */
    @Composable
    open fun rememberActiveGroupPlayMatch(): ActiveGroupPlayMatch? =
        if (isGameRunning()) {
            ActiveGroupPlayMatch(
                gameTitle = rememberAppTitle(),
                activeGroupName = currentGameGroupName()
            )
        } else {
            null
        }

    @Composable
    open fun ExtraGameplaySettings(scope: ColumnScope) = Unit

    open val hasExtraGameplaySettings: Boolean = false

    /**
     * Scoreboard drawn on the selected TV. Games override this with their own layout.
     */
    @Composable
    open fun TvScreen() {
        RankedScoreboardTv(
            title = rememberAppTitle(),
            scoreboard = rememberCastScoreboard()
        )
    }

    @Composable
    abstract fun GameTabContent(
        groups: List<PlayerGroup>,
        onGoToGroups: () -> Unit
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val coreState: CoreUiState by coreViewModel.uiState.collectAsStateWithLifecycle()
            val running = isGameRunning()
            val groupName = currentGameGroupName()

            val useDarkTheme = when (coreState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            LaunchedEffect(coreState.settings.keepScreenOn, running) {
                if (coreState.settings.keepScreenOn && running) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            val resolvedTitle = rememberAppTitle()
            val resolvedSubtitle = rememberAppSubtitle()
            val resolvedVersionLabel = rememberVersionLabel()
            val resolvedBrandIcon = rememberBrandIcon()
            val resolvedLauncherForeground = rememberBrandLauncherForegroundRes()
            val resolvedLightScheme = rememberLightColorScheme()
            val resolvedDarkScheme = rememberDarkColorScheme()
            val resolvedComponentVersions = rememberComponentVersions()
            val castActive = isCastActive()
            val syncActive = isLocalSyncActive()
            val syncPeers = localSyncPeerCount()
            val groupPlayGame = rememberGroupPlayGame()
            val activeGroupPlayMatch = rememberActiveGroupPlayMatch()
            val playableGames = rememberPlayableGames()
            val activeMatchesByGame = rememberActiveMatchesByGame()

            ScoreDeckTheme(
                themeMode = coreState.settings.themeMode,
                dynamicColor = coreState.settings.dynamicColor,
                lightColorScheme = resolvedLightScheme,
                darkColorScheme = resolvedDarkScheme
            ) {
                ScoreDeckShell(
                    appTitle = resolvedTitle,
                    appSubtitle = resolvedSubtitle,
                    versionLabel = resolvedVersionLabel,
                    coreState = coreState,
                    hasActiveGame = running,
                    activeGroupName = groupName,
                    onSelectTab = coreViewModel::selectTab,
                    onUpsertGroup = coreViewModel::upsertGroup,
                    onDeleteGroup = coreViewModel::deleteGroup,
                    onRestoreGroup = coreViewModel::restoreGroup,
                    onForgetDeletedGroup = coreViewModel::forgetDeletedGroup,
                    onReorderGroups = coreViewModel::reorderGroups,
                    onPlayWithGroup = ::onPlayWithGroup,
                    activeGroupPlayMatch = activeGroupPlayMatch,
                    onReplaceGameWithGroup = ::onReplaceGameWithGroup,
                    onResumeGroupPlayGame = ::onResumeGroupPlayGame,
                    playGame = groupPlayGame,
                    playableGames = playableGames,
                    activeMatchesByGameId = activeMatchesByGame,
                    onPlayGroupWithGame = ::onPlayGroupWithGame,
                    onReplaceGroupWithGame = ::onReplaceGroupWithGame,
                    onResumeGroupGame = ::onResumeGroupGame,
                    onSelectThemeMode = coreViewModel::setThemeMode,
                    onToggleDynamicColor = coreViewModel::setDynamicColor,
                    onToggleCollapseNavBar = coreViewModel::setCollapseNavBarWhenIdle,
                    onSelectNavBarPosition = coreViewModel::setNavBarPosition,
                    onSelectNavBarAutoHideSeconds = coreViewModel::setNavBarAutoHideSeconds,
                    onToggleSwipeTabsBetweenScreens = coreViewModel::setSwipeTabsBetweenScreens,
                    onToggleSwipeNavBubble = coreViewModel::setSwipeNavBubble,
                    onSelectLanguage = { language ->
                        if (language != coreState.settings.language) {
                            coreViewModel.setLanguage(language)
                            applyAppLanguage(language)
                        }
                    },
                    onToggleKeepScreenOn = coreViewModel::setKeepScreenOn,
                    onSendFeedback = ::openFeedbackEmail,
                    brandIcon = resolvedBrandIcon,
                    brandLauncherForegroundRes = resolvedLauncherForeground,
                    showCast = supportsCast,
                    isCasting = castActive,
                    onOpenCast = if (supportsCast) ::onOpenCast else null,
                    showLocalSync = supportsLocalSync,
                    isLocalSyncActive = syncActive,
                    localSyncPeerCount = syncPeers,
                    onOpenLocalSync = if (supportsLocalSync) ::onOpenLocalSync else null,
                    componentVersions = resolvedComponentVersions,
                    extraGameplaySettings = if (hasExtraGameplaySettings) {
                        { ExtraGameplaySettings(this) }
                    } else {
                        null
                    },
                    statsContent = if (hasStatsTab) {
                        { StatsTabContent() }
                    } else {
                        null
                    },
                    onNavigateBackTab = { coreViewModel.navigateBackTab() },
                    gameContent = { groups, onGoToGroups ->
                        GameTabContent(groups = groups, onGoToGroups = onGoToGroups)
                    }
                )
                CastOverlay()
                LocalSyncOverlay()
                StatsOverlay()
            }
        }
    }

    /**
     * The activity declares `configChanges="locale|layoutDirection"`, so switching language no
     * longer recreates it (which caused a brief black flash). On API 33+ the framework delivers
     * the new configuration to the view tree itself. Below API 33 AppCompat applies the locale
     * manually and only calls this method, so forward it to the views so Compose's
     * `LocalConfiguration` updates and every `stringResource` recomposes in the new language.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            window?.decorView?.dispatchConfigurationChanged(newConfig)
        }
    }

    private fun applyAppLanguage(language: AppLanguage) {
        val locales = if (language == AppLanguage.SYSTEM) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.tag)
        }
        // API 33+ persists the locale with a blocking LocaleManager binder call. Doing that
        // on the UI thread freezes input until the system server returns. The configuration
        // change that actually swaps strings is delivered back on the main thread afterwards.
        // Below API 33 AppCompat updates this activity directly, so that stays on the main
        // thread, posted so the selected chip can draw before the resource update.
        AppLocaleApplier.apply(locales) { action -> window.decorView.post(action) }
    }

    private fun openFeedbackEmail() {
        val email = feedbackEmail.trim()
        val subject = getString(R.string.settings_feedback_subject, appTitle, versionLabel)
        val mailtoUri = Uri.parse("mailto:$email?subject=${Uri.encode(subject)}")
        val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
            putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(
                this,
                getString(R.string.settings_feedback_unavailable),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}

/**
 * Applies per-app locales without blocking the UI thread on the Android 13+ binder call.
 * Rapid taps keep only the latest request; older ones are dropped once a newer ticket exists.
 */
private object AppLocaleApplier {
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var generation = 0

    fun apply(locales: LocaleListCompat, postOnMain: (Runnable) -> Unit) {
        val ticket = ++generation
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            scope.launch {
                mutex.withLock {
                    if (ticket != generation) return@withLock
                    AppCompatDelegate.setApplicationLocales(locales)
                }
            }
        } else {
            postOnMain(
                Runnable {
                    if (ticket != generation) return@Runnable
                    AppCompatDelegate.setApplicationLocales(locales)
                }
            )
        }
    }
}
