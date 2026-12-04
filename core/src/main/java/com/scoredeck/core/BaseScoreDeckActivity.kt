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
import com.scoredeck.core.cast.CastDisplayController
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
 * - Floating pill dock & top Cast button + external display Presentation
 * - Edge-to-edge system bars & Keep Screen Awake behavior
 */
abstract class BaseScoreDeckActivity : AppCompatActivity() {

    protected val coreViewModel: CoreAppViewModel by viewModels()
    private lateinit var castController: CastDisplayController

    abstract val appTitle: String
    abstract val appSubtitle: String
    abstract val versionLabel: String

    open val brandIcon: ImageVector = Icons.Rounded.Style
    open val lightColorScheme: ColorScheme = DefaultLightColorScheme
    open val darkColorScheme: ColorScheme = DefaultDarkColorScheme

    open val supportsLocalSync: Boolean = false

    /** Recipient email for Settings -> Give Feedback (override per app or via `feedback_email` string). */
    open val feedbackEmail: String
        get() = getString(R.string.feedback_email)

    @Composable
    open fun rememberAppTitle(): String = appTitle

    @Composable
    open fun rememberAppSubtitle(): String = appSubtitle

    @Composable
    open fun rememberBrandIcon(): ImageVector = brandIcon

    /** Home-screen icon background shown at the top left. Null keeps the vector brand mark. */
    @Composable
    open fun rememberBrandLauncherBackgroundRes(): Int? = null

    /** Home-screen icon foreground shown at the top left. Paired with [rememberBrandLauncherBackgroundRes]. */
    @Composable
    open fun rememberBrandLauncherForegroundRes(): Int? = null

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

    abstract fun onPlayWithGroup(group: PlayerGroup)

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

        castController = CastDisplayController(
            activity = this,
            onScreensChanged = coreViewModel::updateExternalDisplays,
            onCastingChanged = coreViewModel::setCastingToDisplay
        )

        setContent {
            val coreState: CoreUiState by coreViewModel.uiState.collectAsStateWithLifecycle()
            val running = isGameRunning()
            val round = currentGameRound()
            val tvSlot: @Composable () -> Unit = { TvScreen() }

            LaunchedEffect(castController) {
                castController.setTvContent(tvSlot)
            }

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
            val resolvedBrandIcon = rememberBrandIcon()
            val resolvedLauncherBackground = rememberBrandLauncherBackgroundRes()
            val resolvedLauncherForeground = rememberBrandLauncherForegroundRes()
            val resolvedLightScheme = rememberLightColorScheme()
            val resolvedDarkScheme = rememberDarkColorScheme()
            val resolvedComponentVersions = rememberComponentVersions()
            val syncActive = isLocalSyncActive()
            val syncPeers = localSyncPeerCount()

            ScoreDeckTheme(
                themeMode = coreState.settings.themeMode,
                dynamicColor = coreState.settings.dynamicColor,
                lightColorScheme = resolvedLightScheme,
                darkColorScheme = resolvedDarkScheme
            ) {
                ScoreDeckShell(
                    appTitle = resolvedTitle,
                    appSubtitle = resolvedSubtitle,
                    versionLabel = versionLabel,
                    coreState = coreState,
                    hasActiveGame = running,
                    activeGameRound = round,
                    onSelectTab = coreViewModel::selectTab,
                    onUpsertGroup = coreViewModel::upsertGroup,
                    onDeleteGroup = coreViewModel::deleteGroup,
                    onRestoreGroup = coreViewModel::restoreGroup,
                    onForgetDeletedGroup = coreViewModel::forgetDeletedGroup,
                    onPlayWithGroup = ::onPlayWithGroup,
                    onSelectThemeMode = coreViewModel::setThemeMode,
                    onToggleDynamicColor = coreViewModel::setDynamicColor,
                    onSelectLanguage = { language ->
                        coreViewModel.setLanguage(language)
                        applyAppLanguage(language)
                    },
                    onToggleKeepScreenOn = coreViewModel::setKeepScreenOn,
                    onConnectCastDisplay = castController::connect,
                    onDisconnectCast = castController::disconnect,
                    onCastSheetVisible = castController::setSheetOpen,
                    onSendFeedback = ::openFeedbackEmail,
                    onSetBigScreenPreview = coreViewModel::setBigScreenPreview,
                    tvContent = tvSlot,
                    brandIcon = resolvedBrandIcon,
                    brandLauncherBackgroundRes = resolvedLauncherBackground,
                    brandLauncherForegroundRes = resolvedLauncherForeground,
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
                LocalSyncOverlay()
                StatsOverlay()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        castController.start()
    }

    override fun onStop() {
        super.onStop()
        castController.stop()
    }

    override fun onDestroy() {
        if (!isChangingConfigurations && ::castController.isInitialized) {
            castController.disconnect()
        }
        super.onDestroy()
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
        AppCompatDelegate.setApplicationLocales(locales)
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
