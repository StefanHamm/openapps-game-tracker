package com.scoredeck.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R
import com.scoredeck.core.model.CastPlayerScore
import com.scoredeck.core.model.CastScoreboardState

val TvBackground = Color(0xFF0C1017)
val TvSurface = Color(0xFF141A24)
val TvSurfaceMuted = Color(0xFF10151E)
val TvSurfaceLeader = Color(0xFF1A2334)
val TvSurfaceHighlight = Color(0xFF162438)
val TvBorder = Color(0xFF243044)
val TvAccent = Color(0xFF38BDF8)
val TvGold = Color(0xFFFBBF24)
val TvText = Color(0xFFF1F5F9)
val TvMuted = Color(0xFF94A3B8)
val TvPositive = Color(0xFF34D399)
val TvNegative = Color(0xFFFB7185)

fun formatSignedScore(value: Int): String = if (value > 0) "+$value" else value.toString()

@Composable
fun TvHeaderBadge(
    text: String,
    accent: Boolean = false,
    gold: Boolean = false,
    compact: Boolean = false
) {
    val borderColor = when {
        gold -> TvGold.copy(alpha = 0.55f)
        accent -> TvAccent.copy(alpha = 0.55f)
        else -> TvBorder
    }
    val containerColor = when {
        gold -> TvGold.copy(alpha = 0.14f)
        accent -> TvAccent.copy(alpha = 0.14f)
        else -> TvSurface
    }
    val textColor = when {
        gold -> TvGold
        accent -> TvAccent
        else -> TvText
    }
    Surface(
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = text,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else 12.dp,
                vertical = if (compact) 4.dp else 5.dp
            )
        )
    }
}

@Composable
fun TvProgressBar(
    fraction: Float,
    isLeader: Boolean,
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(TvMuted.copy(alpha = 0.18f))
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .clip(CircleShape)
                    .background(if (isLeader) TvGold else TvAccent)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TvScaffold(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    badges: List<String> = emptyList(),
    content: @Composable () -> Unit
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(TvBackground)
    ) {
        val metrics = computeTvViewportMetrics(maxWidth.value, maxHeight.value)
        val badgeItems = buildList {
            if (badges.isNotEmpty()) {
                addAll(badges.filter { it.isNotBlank() })
            } else if (!subtitle.isNullOrBlank()) {
                subtitle.split("·")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .let(::addAll)
            }
        }
        val titleParts = title.split("·").map { it.trim() }.filter { it.isNotEmpty() }
        val mainTitle = titleParts.firstOrNull() ?: title
        val groupLabel = titleParts.drop(1).joinToString(" · ").takeIf { it.isNotBlank() }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = metrics.horizontalPaddingDp.dp,
                    vertical = metrics.verticalPaddingDp.dp
                ),
            verticalArrangement = Arrangement.spacedBy(metrics.sectionGapDp.dp)
        ) {
            if (metrics.isCompactWidth) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = mainTitle,
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = TvText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (groupLabel != null) {
                            Text(
                                text = "· $groupLabel",
                                style = MaterialTheme.typography.titleMedium,
                                color = TvMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (badgeItems.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            badgeItems.forEachIndexed { idx, badge ->
                                TvHeaderBadge(text = badge, accent = idx == 0, compact = true)
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = mainTitle,
                            style = if (metrics.isCompactHeight) {
                                MaterialTheme.typography.titleLargeEmphasized
                            } else {
                                MaterialTheme.typography.headlineSmallEmphasized
                            },
                            color = TvText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (groupLabel != null) {
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.titleMedium,
                                color = TvMuted.copy(alpha = 0.6f)
                            )
                            Text(
                                text = groupLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = TvMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                    if (badgeItems.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            badgeItems.forEachIndexed { idx, badge ->
                                TvHeaderBadge(
                                    text = badge,
                                    accent = idx == 0,
                                    compact = metrics.isCompactHeight
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CastTvWaiting(title: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            if (title.isNotBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = TvText,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = stringResource(R.string.cast_tv_waiting),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = TvMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RankedScoreboardTv(
    title: String,
    scoreboard: CastScoreboardState?
) {
    if (scoreboard == null) {
        CastTvWaiting(title = title)
        return
    }
    val badges = buildList {
        add(stringResource(R.string.game_round_label, scoreboard.roundNumber))
        scoreboard.targetScore?.let {
            add(stringResource(R.string.game_target_badge, it))
        }
    }
    TvScaffold(
        title = "${scoreboard.gameTitle}  ·  ${scoreboard.groupName}",
        subtitle = null,
        badges = badges
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val entries = scoreboard.rankedScores
            if (entries.isEmpty()) {
                CastTvWaiting(title = "")
                return@BoxWithConstraints
            }
            val gap = if (entries.size >= 9) 8.dp else 10.dp
            val plan = planTvCardGrid(
                itemCount = entries.size,
                availableWidthDp = maxWidth.value,
                availableHeightDp = maxHeight.value,
                minCardWidthDp = if (maxWidth.value < 540f) 240f else 220f,
                preferredRowHeightDp = 92f,
                minRowHeightDp = 52f,
                gapDp = gap.value,
                maxColumns = 4
            )
            val rows = entries.withIndex().chunked(plan.columns)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        rowItems.forEach { (index, entry) ->
                            RankedTvPlayerCard(
                                rank = index + 1,
                                entry = entry,
                                targetScore = scoreboard.targetScore,
                                density = plan.density,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        repeat(plan.columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RankedTvPlayerCard(
    rank: Int,
    entry: CastPlayerScore,
    targetScore: Int?,
    density: TvDensity,
    modifier: Modifier = Modifier
) {
    val avatarSize = when (density) {
        TvDensity.COMFORTABLE -> 42.dp
        TvDensity.COMPACT -> 34.dp
        TvDensity.DENSE -> 26.dp
    }
    val horizontalPad = when (density) {
        TvDensity.COMFORTABLE -> 18.dp
        TvDensity.COMPACT -> 14.dp
        TvDensity.DENSE -> 10.dp
    }
    val verticalPad = when (density) {
        TvDensity.COMFORTABLE -> 12.dp
        TvDensity.COMPACT -> 8.dp
        TvDensity.DENSE -> 6.dp
    }
    val nameStyle = when (density) {
        TvDensity.COMFORTABLE -> MaterialTheme.typography.headlineSmallEmphasized
        TvDensity.COMPACT -> MaterialTheme.typography.titleLargeEmphasized
        TvDensity.DENSE -> MaterialTheme.typography.titleMediumEmphasized
    }
    val scoreStyle = when (density) {
        TvDensity.COMFORTABLE -> MaterialTheme.typography.displaySmallEmphasized
        TvDensity.COMPACT -> MaterialTheme.typography.headlineMediumEmphasized
        TvDensity.DENSE -> MaterialTheme.typography.headlineSmallEmphasized
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (density == TvDensity.DENSE) 12.dp else 18.dp),
        color = if (entry.isLeader) TvSurfaceLeader else TvSurface,
        border = BorderStroke(
            width = if (entry.isLeader) 2.dp else 1.dp,
            color = if (entry.isLeader) TvGold else TvBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPad, vertical = verticalPad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (density == TvDensity.DENSE) 8.dp else 12.dp)
        ) {
            Text(
                text = "#$rank",
                style = if (density == TvDensity.DENSE) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.titleLargeEmphasized
                },
                color = if (entry.isLeader) TvGold else TvMuted
            )
            PlayerAvatarBadge(
                name = entry.player.name,
                colorHex = entry.player.colorHex,
                size = avatarSize
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.player.name,
                        style = nameStyle,
                        color = TvText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (entry.isLeader) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = TvGold,
                            modifier = Modifier.size(if (density == TvDensity.DENSE) 16.dp else 22.dp)
                        )
                    }
                }
                if (targetScore != null && targetScore > 0 && density != TvDensity.DENSE) {
                    TvProgressBar(
                        fraction = entry.score.toFloat() / targetScore.toFloat(),
                        isLeader = entry.isLeader
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                entry.roundDelta?.let { delta ->
                    Text(
                        text = formatSignedScore(delta),
                        style = if (density == TvDensity.DENSE) {
                            MaterialTheme.typography.labelMedium
                        } else {
                            MaterialTheme.typography.titleSmall
                        },
                        color = when {
                            delta > 0 -> TvPositive
                            delta < 0 -> TvNegative
                            else -> TvMuted
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Text(
                    text = entry.score.toString(),
                    style = scoreStyle,
                    color = if (entry.isLeader) TvPositive else TvText,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
