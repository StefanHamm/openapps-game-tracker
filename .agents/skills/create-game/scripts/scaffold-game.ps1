<#
.SYNOPSIS
    Scaffolds a new dual-ship ScoreDeck game (`:games:<id>` + `:apps:<id>`) and wires `:apps:hub`.

.DESCRIPTION
    Generates the complete boilerplate for a new ScoreDeck game tracker:
      - `:games:<id>` library module (Gradle config, Plugin, Models, Controller, Screen, TvScreen,
        in-app vector icon placeholder, 4-locale strings, unit test skeleton)
      - `:apps:<id>` standalone app module (Gradle config, Manifest, MainActivity, CHANGELOG.md,
        app_name alias, ScoreDeck obsidian-slate adaptive launcher icon)
      - Registration in `settings.gradle.kts`, `apps/hub/build.gradle.kts`,
        `apps/hub/src/main/java/com/scoredeck/hub/GameRegistry.kt`, and `versions.properties`.

    Safe by default: refuses to overwrite an existing `games/<id>` or `apps/<id>` directory and
    supports `-DryRun` to preview every file and edit without modifying the repository.

.EXAMPLE
    .\.agents\skills\create-game\scripts\scaffold-game.ps1 `
        -Id phase10 -ClassName Phase10 -DisplayName "Phase 10" `
        -Tagline "Rummy phase tracker" -Subtitle "Track phases & scores" `
        -AccentHex "#0284C7" -MinPlayers 2 -MaxPlayers 6 -LowestScoreWins -PlayerOrderMatters
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^[a-z][a-z0-9]{1,24}$')]
    [string]$Id,

    [Parameter(Mandatory = $true)]
    [ValidatePattern('^[A-Z][A-Za-z0-9]{1,30}$')]
    [string]$ClassName,

    [Parameter(Mandatory = $true)]
    [string]$DisplayName,

    [string]$Tagline = 'Score tracker',

    [string]$Subtitle = 'Track rounds & scores',

    [ValidatePattern('^#?[0-9A-Fa-f]{6}$')]
    [string]$AccentHex = '#0284C7',

    [ValidateRange(1, 20)]
    [int]$MinPlayers = 2,

    [ValidateRange(1, 50)]
    [int]$MaxPlayers = 6,

    [switch]$LowestScoreWins,

    [switch]$PlayerOrderMatters,

    [switch]$DryRun
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

if ($MaxPlayers -lt $MinPlayers) {
    throw "MaxPlayers ($MaxPlayers) must be >= MinPlayers ($MinPlayers)."
}

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\..')).Path
$GameDir = Join-Path $RepoRoot "games\$Id"
$AppDir = Join-Path $RepoRoot "apps\$Id"

if ((Test-Path $GameDir) -or (Test-Path $AppDir)) {
    throw "Target module already exists (games/$Id or apps/$Id). Aborting to avoid overwriting."
}

$CleanHex = $AccentHex.TrimStart('#').ToUpperInvariant()
$KotlinColorHex = "0xFF$CleanHex"
$Today = Get-Date -Format 'yyyy-MM-dd'
$LowestStr = if ($LowestScoreWins) { 'true' } else { 'false' }
$OrderStr = if ($PlayerOrderMatters) { 'true' } else { 'false' }

function Escape-XmlText {
    param([string]$Text)
    return $Text.Replace('&', '&amp;').Replace('<', '&lt;').Replace('>', '&gt;').Replace("'", "\'")
}

$XmlDisplayName = Escape-XmlText $DisplayName
$XmlTagline = Escape-XmlText $Tagline
$XmlSubtitle = Escape-XmlText $Subtitle

$CreatedFiles = New-Object System.Collections.Generic.List[string]
$UpdatedFiles = New-Object System.Collections.Generic.List[string]

function Write-ProjectFile {
    param(
        [string]$RelativePath,
        [string]$Content
    )
    $fullPath = Join-Path $RepoRoot $RelativePath
    $CreatedFiles.Add($RelativePath)
    if ($DryRun) {
        Write-Host "  [DRY-RUN CREATE] $RelativePath" -ForegroundColor DarkCyan
        return
    }
    $parent = Split-Path -Parent $fullPath
    if (-not (Test-Path $parent)) {
        New-Item -ItemType Directory -Path $parent -Force | Out-Null
    }
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($fullPath, $Content.Replace("`r`n", "`n"), $utf8NoBom)
    Write-Host "  [CREATE] $RelativePath" -ForegroundColor Green
}

function Update-ProjectFile {
    param(
        [string]$RelativePath,
        [scriptblock]$Transform
    )
    $fullPath = Join-Path $RepoRoot $RelativePath
    if (-not (Test-Path $fullPath)) {
        throw "Expected repository file not found: $RelativePath"
    }
    $original = [System.IO.File]::ReadAllText($fullPath)
    $updated = & $Transform $original
    if ($updated -eq $original) {
        Write-Host "  [SKIP] $RelativePath (already wired)" -ForegroundColor Yellow
        return
    }
    $UpdatedFiles.Add($RelativePath)
    if ($DryRun) {
        Write-Host "  [DRY-RUN UPDATE] $RelativePath" -ForegroundColor DarkYellow
        return
    }
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($fullPath, $updated, $utf8NoBom)
    Write-Host "  [UPDATE] $RelativePath" -ForegroundColor Cyan
}

Write-Host ""
Write-Host "==> Scaffolding ScoreDeck game '$DisplayName' (:games:$Id + :apps:$Id)" -ForegroundColor Cyan

# ---------------------------------------------------------------------------
# 1. Library module :games:<id>
# ---------------------------------------------------------------------------
Write-ProjectFile "games/$Id/build.gradle.kts" @"
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val moduleVersionName = extra["moduleVersionName"] as String

android {
    namespace = "com.scoredeck.games.$Id"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
        buildConfigField("String", "TRACKER_VERSION", "\"`$moduleVersionName\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    api(project(":core"))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
"@

Write-ProjectFile "games/$Id/consumer-rules.pro" @"
# Consumer ProGuard rules for :games:$Id
"@

Write-ProjectFile "games/$Id/src/main/java/com/scoredeck/games/$Id/${ClassName}Models.kt" @"
package com.scoredeck.games.$Id

import com.scoredeck.core.model.CastPlayerScore
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.GameStatHighlight
import com.scoredeck.core.stats.MatchRoundSnapshot
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ${ClassName}Player(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player): ${ClassName}Player =
            ${ClassName}Player(id = player.id, name = player.name, colorHex = player.colorHex)
    }
}

@Serializable
data class ${ClassName}RoundRecord(
    val roundNumber: Int,
    val deltas: Map<String, Int>
)

@Serializable
data class ${ClassName}Match(
    val groupName: String,
    val players: List<${ClassName}Player>,
    val scores: Map<String, Int>,
    val currentRoundDeltas: Map<String, Int> = emptyMap(),
    val round: Int = 1,
    val isFinished: Boolean = false,
    val history: List<${ClassName}RoundRecord> = emptyList()
) {
    val lowestScoreWins: Boolean
        get() = $LowestStr

    fun totalScore(playerId: String): Int =
        (scores[playerId] ?: 0) + (currentRoundDeltas[playerId] ?: 0)

    fun hasAnyRecordedProgress(): Boolean =
        history.isNotEmpty() || currentRoundDeltas.values.any { it != 0 }

    fun rankedPlayers(): List<${ClassName}Player> = if (lowestScoreWins) {
        players.sortedWith(compareBy<${ClassName}Player> { totalScore(it.id) }.thenBy { it.name.lowercase() })
    } else {
        players.sortedWith(compareByDescending<${ClassName}Player> { totalScore(it.id) }.thenBy { it.name.lowercase() })
    }

    fun leaderIds(): Set<String> {
        if (players.isEmpty() || !hasAnyRecordedProgress()) return emptySet()
        val best = if (lowestScoreWins) players.minOf { totalScore(it.id) } else players.maxOf { totalScore(it.id) }
        return players.filter { totalScore(it.id) == best }.map { it.id }.toSet()
    }

    fun toMatchRecord(
        gameTitle: String,
        completedAtEpochMs: Long,
        isLive: Boolean
    ): CompletedMatchRecord? {
        if (players.isEmpty()) return null
        if (!isLive && !hasAnyRecordedProgress()) return null

        val allRecords = buildList {
            addAll(history.sortedBy { it.roundNumber })
            if (!isFinished && (currentRoundDeltas.values.any { it != 0 } || history.isEmpty())) {
                add(
                    ${ClassName}RoundRecord(
                        roundNumber = round,
                        deltas = players.associate { it.id to (currentRoundDeltas[it.id] ?: 0) }
                    )
                )
            }
        }
        val finalScores = players.associate { it.id to totalScore(it.id) }
        val winnerIds = if (hasAnyRecordedProgress()) leaderIds().toList() else emptyList()

        return CompletedMatchRecord(
            gameId = ${ClassName}Controller.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = null,
            lowestScoreWins = lowestScoreWins,
            players = players.map { it.toCorePlayer() },
            rounds = allRecords.map { rec ->
                MatchRoundSnapshot(roundNumber = rec.roundNumber, deltas = rec.deltas)
            },
            finalScores = finalScores,
            winnerIds = winnerIds,
            extraHighlights = emptyList<GameStatHighlight>(),
            isLive = isLive
        )
    }

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val leaders = leaderIds()
        return CastScoreboardState(
            gameTitle = gameTitle,
            groupName = groupName,
            roundNumber = round,
            targetScore = null,
            rankedScores = rankedPlayers().map { player ->
                CastPlayerScore(
                    player = player.toCorePlayer(),
                    score = totalScore(player.id),
                    roundDelta = currentRoundDeltas[player.id],
                    isLeader = player.id in leaders
                )
            }
        )
    }
}

@Serializable
enum class ${ClassName}ActionType {
    ADD_DELTA,
    NEXT_ROUND,
    PREVIOUS_ROUND,
    REMATCH
}

@Serializable
data class ${ClassName}RemoteAction(
    val type: ${ClassName}ActionType,
    val playerId: String? = null,
    val delta: Int? = null
)

object ${ClassName}SyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: ${ClassName}Match): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): ${ClassName}Match? =
        runCatching { json.decodeFromString<${ClassName}Match>(snapshotJson) }.getOrNull()

    fun encodeAction(action: ${ClassName}RemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): ${ClassName}RemoteAction? =
        runCatching { json.decodeFromString<${ClassName}RemoteAction>(actionJson) }.getOrNull()
}
"@

Write-ProjectFile "games/$Id/src/main/java/com/scoredeck/games/$Id/${ClassName}Controller.kt" @"
package com.scoredeck.games.$Id

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class ${ClassName}Controller(
    private val gameTitle: String = "$DisplayName"
) : GameController {

    companion object {
        const val GAME_ID = "$Id"
        const val MIN_PLAYERS = $MinPlayers
        const val MAX_PLAYERS = $MaxPlayers
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<${ClassName}Match?>(null)
    val match: StateFlow<${ClassName}Match?> = _match.asStateFlow()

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
        val players = group.players.map(${ClassName}Player::fromCore)
        updateMatch {
            ${ClassName}Match(
                groupName = group.name,
                players = players,
                scores = players.associate { it.id to 0 },
                currentRoundDeltas = players.associate { it.id to 0 },
                round = 1,
                isFinished = false,
                history = emptyList()
            )
        }
    }

    fun addDelta(playerId: String, delta: Int) {
        if (delta == 0) return
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished || current.players.none { it.id == playerId }) return@updateMatch current
            val nextVal = (current.currentRoundDeltas[playerId] ?: 0) + delta
            current.copy(currentRoundDeltas = current.currentRoundDeltas + (playerId to nextVal))
        }
    }

    fun nextRound() {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            val deltas = current.players.associate { it.id to (current.currentRoundDeltas[it.id] ?: 0) }
            val nextScores = current.players.associate { it.id to current.totalScore(it.id) }
            val record = ${ClassName}RoundRecord(roundNumber = current.round, deltas = deltas)
            current.copy(
                scores = nextScores,
                currentRoundDeltas = current.players.associate { it.id to 0 },
                round = current.round + 1,
                history = listOf(record) + current.history
            )
        }
    }

    fun previousRound() {
        val current = _match.value ?: return
        val last = current.history.firstOrNull() ?: return
        val restoredScores = current.players.associate { p ->
            p.id to ((current.scores[p.id] ?: 0) - (last.deltas[p.id] ?: 0))
        }
        updateMatch {
            current.copy(
                scores = restoredScores,
                currentRoundDeltas = current.players.associate { p -> p.id to (last.deltas[p.id] ?: 0) },
                round = last.roundNumber,
                isFinished = false,
                history = current.history.drop(1)
            )
        }
    }

    fun rematch() {
        updateMatch { current ->
            current ?: return@updateMatch null
            current.copy(
                scores = current.players.associate { it.id to 0 },
                currentRoundDeltas = current.players.associate { it.id to 0 },
                round = 1,
                isFinished = false,
                history = emptyList()
            )
        }
    }

    override fun endMatch() {
        updateMatch { null }
    }

    override fun buildCompletedMatchRecord(completedAtEpochMs: Long): CompletedMatchRecord? =
        _match.value?.toMatchRecord(gameTitle = gameTitle, completedAtEpochMs = completedAtEpochMs, isLive = false)

    override fun buildLiveMatchSnapshot(): CompletedMatchRecord? =
        _match.value?.toMatchRecord(gameTitle = gameTitle, completedAtEpochMs = System.currentTimeMillis(), isLive = true)

    override fun exportSyncSnapshotJson(): String? =
        _match.value?.let(${ClassName}SyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = ${ClassName}SyncCodec.decodeMatch(snapshotJson) ?: return false
        setMatch(decoded, bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = ${ClassName}SyncCodec.decodeAction(actionJson) ?: return false
        when (action.type) {
            ${ClassName}ActionType.ADD_DELTA -> {
                val pid = action.playerId ?: return false
                val delta = action.delta ?: return false
                addDelta(pid, delta)
            }

            ${ClassName}ActionType.NEXT_ROUND -> nextRound()
            ${ClassName}ActionType.PREVIOUS_ROUND -> previousRound()
            ${ClassName}ActionType.REMATCH -> rematch()
        }
        return true
    }

    private fun updateMatch(transform: (${ClassName}Match?) -> ${ClassName}Match?) {
        val prev = _match.value
        val next = transform(prev)
        if (next === prev) return
        setMatch(next, bumpVersion = true)
    }

    private fun setMatch(next: ${ClassName}Match?, bumpVersion: Boolean) {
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
"@

Write-ProjectFile "games/$Id/src/main/java/com/scoredeck/games/$Id/${ClassName}Plugin.kt" @"
package com.scoredeck.games.$Id

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scoredeck.core.game.GameController
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.sync.LocalSyncUiState

/**
 * Reusable $DisplayName score tracker plugin mounted by both `:apps:$Id` and `:apps:hub`.
 */
object ${ClassName}Plugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = ${ClassName}Controller.GAME_ID,
        titleRes = R.string.${Id}_game_title,
        taglineRes = R.string.${Id}_tagline,
        descriptionRes = R.string.${Id}_launcher_subtitle,
        icon = Icons.Rounded.Casino,
        accentColorHex = $KotlinColorHex,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = null,
        minPlayers = ${ClassName}Controller.MIN_PLAYERS,
        maxPlayers = ${ClassName}Controller.MAX_PLAYERS,
        lowestScoreWins = $LowestStr,
        playerOrderMatters = $OrderStr,
        iconDrawableRes = R.drawable.ic_${Id}_icon
    )

    override fun createController(): GameController = ${ClassName}Controller()

    @Composable
    override fun GameContent(
        controller: GameController,
        groups: List<PlayerGroup>,
        syncState: LocalSyncUiState,
        onSendRemoteAction: (String) -> Unit,
        onOpenLocalSync: () -> Unit,
        onGoToGroups: () -> Unit,
        onSwitchGame: (() -> Unit)?,
        onCompleteMatch: (CompletedMatchRecord) -> Unit,
        onOpenLiveStats: (() -> Unit)?,
        onUpdateGroupOrder: (String, List<String>) -> Unit
    ) {
        val gameController = controller as? ${ClassName}Controller ?: return
        val match by gameController.match.collectAsStateWithLifecycle()

        fun dispatch(action: ${ClassName}RemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(${ClassName}SyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        ${ClassName}Screen(
            match = match,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group -> gameController.startMatch(group) },
            onAddDelta = { playerId, delta ->
                dispatch(
                    ${ClassName}RemoteAction(
                        type = ${ClassName}ActionType.ADD_DELTA,
                        playerId = playerId,
                        delta = delta
                    )
                ) { gameController.addDelta(playerId, delta) }
            },
            onPreviousRound = {
                dispatch(${ClassName}RemoteAction(type = ${ClassName}ActionType.PREVIOUS_ROUND)) {
                    gameController.previousRound()
                }
            },
            onNextRound = {
                dispatch(${ClassName}RemoteAction(type = ${ClassName}ActionType.NEXT_ROUND)) {
                    gameController.nextRound()
                }
            },
            onRematch = {
                dispatch(${ClassName}RemoteAction(type = ${ClassName}ActionType.REMATCH)) {
                    gameController.rematch()
                }
            },
            onSaveAndEndMatch = {
                gameController.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                gameController.endMatch()
            },
            onEndMatch = { gameController.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame,
            onUpdateGroupOrder = onUpdateGroupOrder
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val gameController = controller as? ${ClassName}Controller ?: return
        val match by gameController.match.collectAsStateWithLifecycle()
        ${ClassName}TvScreen(match)
    }
}
"@

Write-ProjectFile "games/$Id/src/main/java/com/scoredeck/games/$Id/${ClassName}Screen.kt" @"
package com.scoredeck.games.$Id

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PrimaryPillButton

@Composable
fun ${ClassName}Screen(
    match: ${ClassName}Match?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup) -> Unit,
    onAddDelta: (String, Int) -> Unit,
    onPreviousRound: () -> Unit,
    onNextRound: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit = {},
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)? = null,
    onOpenLocalSync: () -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)? = null,
    onUpdateGroupOrder: (String, List<String>) -> Unit = { _, _ -> }
) {
    // TODO: Replace starter stub with full launcher + live ScoreDeck Pill UI.
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (match == null && onSwitchGame != null) {
            item {
                OutlinedPillButton(
                    text = stringResource(R.string.${Id}_all_games),
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onClick = onSwitchGame,
                    height = 38.dp
                )
            }
        }
        item {
            if (match == null) {
                val firstGroup = groups.firstOrNull()
                PrimaryPillButton(
                    text = stringResource(CoreR.string.game_start_button),
                    icon = Icons.Rounded.PlayArrow,
                    enabled = firstGroup != null,
                    onClick = { firstGroup?.let(onStartMatch) },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(text = match.groupName)
            }
        }
    }
}
"@

Write-ProjectFile "games/$Id/src/main/java/com/scoredeck/games/$Id/${ClassName}TvScreen.kt" @"
package com.scoredeck.games.$Id

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.scoredeck.core.ui.components.CastTvWaiting
import com.scoredeck.core.ui.components.RankedScoreboardTv

@Composable
fun ${ClassName}TvScreen(match: ${ClassName}Match?) {
    val title = stringResource(R.string.${Id}_game_title)
    if (match == null) {
        CastTvWaiting(title = title)
        return
    }
    // TODO: Replace with dedicated game-specific TvScaffold scoreboard.
    RankedScoreboardTv(
        title = title,
        scoreboard = match.toCastScoreboard(title)
    )
}
"@

Write-ProjectFile "games/$Id/src/main/res/drawable/ic_${Id}_icon.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="48dp"
    android:height="48dp"
    android:viewportWidth="72"
    android:viewportHeight="72">
    <!-- TODO: Replace with custom vector artwork matching apps/$Id/ic_launcher_foreground.xml -->
    <group android:translateX="-18" android:translateY="-18">
        <path
            android:fillColor="#$CleanHex"
            android:pathData="M54,30 m-24,0 a24,24 0 1,0 48,0 a24,24 0 1,0 -48,0" />
        <path
            android:fillColor="#FFFFFF"
            android:pathData="M54,42 L64,54 L54,66 L44,54 Z" />
    </group>
</vector>
"@

Write-ProjectFile "games/$Id/src/main/res/values/strings.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="${Id}_game_title">$XmlDisplayName</string>
    <string name="${Id}_tagline">$XmlTagline</string>
    <string name="${Id}_launcher_subtitle">$XmlSubtitle</string>
    <string name="${Id}_all_games">All Games</string>
</resources>
"@

Write-ProjectFile "games/$Id/src/main/res/values-de/strings.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="${Id}_game_title">$XmlDisplayName</string>
    <string name="${Id}_tagline">$XmlTagline</string>
    <string name="${Id}_launcher_subtitle">$XmlSubtitle</string>
    <string name="${Id}_all_games">Alle Spiele</string>
</resources>
"@

Write-ProjectFile "games/$Id/src/main/res/values-es/strings.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="${Id}_game_title">$XmlDisplayName</string>
    <string name="${Id}_tagline">$XmlTagline</string>
    <string name="${Id}_launcher_subtitle">$XmlSubtitle</string>
    <string name="${Id}_all_games">Todos</string>
</resources>
"@

Write-ProjectFile "games/$Id/src/main/res/values-fr/strings.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="${Id}_game_title">$XmlDisplayName</string>
    <string name="${Id}_tagline">$XmlTagline</string>
    <string name="${Id}_launcher_subtitle">$XmlSubtitle</string>
    <string name="${Id}_all_games">Tous les jeux</string>
</resources>
"@

Write-ProjectFile "games/$Id/src/test/java/com/scoredeck/games/$Id/${ClassName}ControllerTest.kt" @"
package com.scoredeck.games.$Id

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ${ClassName}ControllerTest {

    private fun sampleGroup(): PlayerGroup = PlayerGroup(
        id = "g1",
        name = "Table",
        accentColorHex = ${KotlinColorHex}L,
        players = listOf(
            Player(id = "p1", name = "Alice", colorHex = ${KotlinColorHex}L),
            Player(id = "p2", name = "Bob", colorHex = ${KotlinColorHex}L)
        )
    )

    @Test
    fun startMatch_andSyncRoundTrip() {
        val host = ${ClassName}Controller()
        host.startMatch(sampleGroup())
        assertTrue(host.hasActiveMatch.value)

        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)

        val guest = ${ClassName}Controller()
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))
        assertEquals("Table", guest.match.value?.groupName)
    }
}
"@

# ---------------------------------------------------------------------------
# 2. Standalone app module :apps:<id>
# ---------------------------------------------------------------------------
Write-ProjectFile "apps/$Id/build.gradle.kts" @"
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val moduleVersionName = extra["moduleVersionName"] as String
val appVersionCode = extra["appVersionCode"] as Int

android {
    namespace = "com.scoredeck.$Id"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.scoredeck.$Id"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = moduleVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        generateLocaleConfig = false
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":sync"))
    implementation(project(":games:$Id"))
    testImplementation(libs.junit)
}
"@

Write-ProjectFile "apps/$Id/proguard-rules.pro" @"
# ProGuard rules for :apps:$Id
"@

Write-ProjectFile "apps/$Id/CHANGELOG.md" @"
# $DisplayName changelog

User-visible changes for ``:apps:$Id``. Updated by ``bumpVersion``.

## [0.1.0] - $Today

- Initial standalone $DisplayName score tracker release.
"@

Write-ProjectFile "apps/$Id/src/main/AndroidManifest.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <application
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:localeConfig="@xml/locales_config"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.ScoreDeck">

        <activity
            android:name=".MainActivity"
            android:configChanges="locale|layoutDirection"
            android:exported="true"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>

</manifest>
"@

Write-ProjectFile "apps/$Id/src/main/java/com/scoredeck/$Id/MainActivity.kt" @"
package com.scoredeck.$Id

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.$Id.${ClassName}Plugin
import com.scoredeck.sync.SyncedScoreDeckActivity

/**
 * Standalone $DisplayName score tracker app.
 *
 * Mounts only [${ClassName}Plugin] while automatically inheriting the shared `:core` Pill UI,
 * Groups, Themes, Multi-Language, Cast, and `:sync` Bluetooth/WLAN local multiplayer
 * (fully cross-compatible with the All-in-One ScoreDeck Hub app).
 */
class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(${ClassName}Plugin)

    override val appVersionName: String = BuildConfig.VERSION_NAME

    override val appVersionCode: Int = BuildConfig.VERSION_CODE
}
"@

Write-ProjectFile "apps/$Id/src/main/res/values/strings.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">@string/${Id}_game_title</string>
</resources>
"@

Write-ProjectFile "apps/$Id/src/main/res/mipmap-anydpi-v26/ic_launcher.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"@

Write-ProjectFile "apps/$Id/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"@

Write-ProjectFile "apps/$Id/src/main/res/drawable/ic_launcher_background.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">

    <!-- Shared ScoreDeck single-app Obsidian-Slate base canvas -->
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:endX="108"
                android:endY="108"
                android:startX="0"
                android:startY="0"
                android:type="linear">
                <item android:color="#192338" android:offset="0.0" />
                <item android:color="#101828" android:offset="0.58" />
                <item android:color="#0B111E" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>

    <!-- Soft top-left ambient sheen -->
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:centerX="26"
                android:centerY="24"
                android:gradientRadius="68"
                android:type="radial">
                <item android:color="#2E$CleanHex" android:offset="0.0" />
                <item android:color="#00$CleanHex" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>

    <!-- Subtle upper-right geometric corner facet -->
    <path
        android:fillColor="#12FFFFFF"
        android:pathData="M66,0 L108,0 L108,42 Z" />

    <!-- Signature ScoreDeck diagonal lower plane -->
    <path android:pathData="M0,71 L108,35 L108,108 L0,108 Z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:endX="108"
                android:endY="108"
                android:startX="12"
                android:startY="54"
                android:type="linear">
                <item android:color="#0E1525" android:offset="0.0" />
                <item android:color="#162136" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>

    <!-- Restrained bottom-right accent glow -->
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:centerX="84"
                android:centerY="86"
                android:gradientRadius="58"
                android:type="radial">
                <item android:color="#52$CleanHex" android:offset="0.0" />
                <item android:color="#14$CleanHex" android:offset="0.55" />
                <item android:color="#00$CleanHex" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>

    <!-- Signature ScoreDeck diagonal accent hairline -->
    <path android:pathData="M0,70.2 L108,34.2 L108,36.6 L0,72.6 Z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:endX="108"
                android:endY="35"
                android:startX="0"
                android:startY="71"
                android:type="linear">
                <item android:color="#1A$CleanHex" android:offset="0.0" />
                <item android:color="#99$CleanHex" android:offset="0.5" />
                <item android:color="#26$CleanHex" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
"@

Write-ProjectFile "apps/$Id/src/main/res/drawable/ic_launcher_foreground.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- TODO: Replace with bespoke foreground artwork inside the 66dp safe zone (21..87) -->
    <path
        android:fillColor="#$CleanHex"
        android:pathData="M54,30 m-24,0 a24,24 0 1,0 48,0 a24,24 0 1,0 -48,0" />
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M54,42 L64,54 L54,66 L44,54 Z" />
</vector>
"@

Write-ProjectFile "apps/$Id/src/main/res/drawable/ic_launcher_monochrome.xml" @"
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- TODO: Replace with crisp monochrome silhouette -->
    <path
        android:fillColor="#000000"
        android:pathData="M54,30 L74,54 L54,78 L34,54 Z" />
</vector>
"@

# ---------------------------------------------------------------------------
# 3. Wire settings.gradle.kts, apps/hub, and versions.properties
# ---------------------------------------------------------------------------
Update-ProjectFile 'settings.gradle.kts' {
    param($text)
    $out = $text
    if ($out -notmatch "include\(`":games:$Id`"\)") {
        $out = [regex]::Replace($out, '(\r?\n)(include\(":apps:hub"\))', "`$1include(`":games:$Id`")`$1`$2", 1)
    }
    if ($out -notmatch "include\(`":apps:$Id`"\)") {
        $out = [regex]::Replace($out, '(\r?\n)(include\(":apps:template"\))', "`$1include(`":apps:$Id`")`$1`$2", 1)
    }
    return $out
}

Update-ProjectFile 'apps/hub/build.gradle.kts' {
    param($text)
    if ($text -match "project\(`":games:$Id`"\)") { return $text }
    return [regex]::Replace(
        $text,
        '(\r?\n)(\s*testImplementation\(libs\.junit\))',
        "`$1    implementation(project(`":games:$Id`"))`$1`$2",
        1
    )
}

Update-ProjectFile 'apps/hub/src/main/java/com/scoredeck/hub/GameRegistry.kt' {
    param($text)
    $out = $text
    $importLine = "import com.scoredeck.games.$Id.${ClassName}Plugin"
    if ($out -notmatch [regex]::Escape($importLine)) {
        $out = [regex]::Replace(
            $out,
            '(import com\.scoredeck\.games\.[^\r\n]+)(\r?\n\r?\n/\*\*)',
            "`$1`n$importLine`$2",
            1
        )
    }
    if ($out -notmatch "\b${ClassName}Plugin\b(?=\s*(?:,|\)))") {
        $out = [regex]::Replace(
            $out,
            '(\s+[A-Za-z0-9]+Plugin)(\r?\n\s*\))',
            "`$1,`n        ${ClassName}Plugin`$2",
            1
        )
    }
    return $out
}

Update-ProjectFile 'versions.properties' {
    param($text)
    $out = $text
    if ($out -notmatch "(?m)^games\.$Id\.versionName=") {
        $out = [regex]::Replace(
            $out,
            '(\r?\n)(\r?\n# Android application modules)',
            "`$1games.$Id.versionName=0.1.0`$1`$2",
            1
        )
    }
    if ($out -notmatch "(?m)^apps\.$Id\.versionName=") {
        $out = [regex]::Replace(
            $out,
            '(\r?\n)(apps\.template\.versionName=)',
            "`$1apps.$Id.versionName=0.1.0`$1apps.$Id.versionCode=1`$1`$2",
            1
        )
    }
    return $out
}

Write-Host ""
Write-Host "Summary:" -ForegroundColor Green
Write-Host "  Files created : $($CreatedFiles.Count)"
Write-Host "  Files updated : $($UpdatedFiles.Count)"
if ($DryRun) {
    Write-Host "  (Dry-run mode — no files were written.)" -ForegroundColor Yellow
} else {
    Write-Host ""
    Write-Host "Next steps:" -ForegroundColor Cyan
    Write-Host "  1. Implement game rules, models, controller, UI, TV screen, vector icons, and 4-locale strings."
    Write-Host "  2. Run: .\gradlew.bat :games:${Id}:testDebugUnitTest :apps:${Id}:assembleDebug :apps:hub:assembleDebug"
    Write-Host "  3. Run: .\gradlew.bat syncVersionsDoc"
    Write-Host "  4. Run: .\gradlew.bat bumpVersion -Pmodule=apps/hub -Ppart=minor -Pnote='Add $DisplayName score tracker'"
    Write-Host "  5. Run: .\gradlew.bat checkVersions"
}
