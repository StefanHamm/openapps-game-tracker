package com.scoredeck.stats.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.stats.R
import com.scoredeck.stats.analytics.MatchAnalysis
import com.scoredeck.stats.analytics.WinDistributionEntry
import kotlin.math.ceil
import kotlin.math.max

/**
 * Interactive multi-player cumulative score progression line chart drawn with Compose Canvas.
 * Supports target-score reference line and tap-to-focus legend pills.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScoreProgressionLineChart(
    analysis: MatchAnalysis,
    focusedPlayerId: String?,
    onToggleFocusPlayer: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val goalColor = MaterialTheme.colorScheme.tertiary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceColor = MaterialTheme.colorScheme.surface

    val maxRounds = analysis.series.maxOfOrNull { (it.cumulativePoints.size - 1).coerceAtLeast(1) } ?: 1
    val rawMin = analysis.minScore
    val rawMax = analysis.maxScore
    val yStep = niceStep(max(1, rawMax - rawMin))
    val yMin = (rawMin / yStep) * yStep
    val yMax = max(yMin + yStep, (ceil(rawMax.toDouble() / yStep).toInt()) * yStep)
    val yRange = (yMax - yMin).coerceAtLeast(1)
    val yTicks = listOf(yMax, yMin + (yRange * 2) / 3, yMin + yRange / 3, yMin)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Y-axis tick labels
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(38.dp)
                    .padding(top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                yTicks.forEach { tick ->
                    Text(
                        text = tick.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 10.dp, bottom = 6.dp, end = 8.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@Canvas

                    fun yFor(value: Int): Float {
                        val norm = (value - yMin).toFloat() / yRange.toFloat()
                        return h - (norm * h)
                    }

                    fun xFor(stepIndex: Int): Float {
                        return if (maxRounds <= 0) 0f else (stepIndex.toFloat() / maxRounds.toFloat()) * w
                    }

                    // Horizontal grid lines
                    yTicks.forEach { tick ->
                        val y = yFor(tick)
                        drawLine(
                            color = gridColor.copy(alpha = 0.65f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Target score dashed reference line
                    analysis.match.targetScore?.let { goal ->
                        if (goal in yMin..yMax) {
                            val goalY = yFor(goal)
                            drawLine(
                                color = goalColor.copy(alpha = 0.85f),
                                start = Offset(0f, goalY),
                                end = Offset(w, goalY),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                            )
                        }
                    }

                    // Draw series (unfocused first, focused on top)
                    val orderedSeries = if (focusedPlayerId != null) {
                        analysis.series.sortedBy { if (it.player.id == focusedPlayerId) 1 else 0 }
                    } else {
                        analysis.series.reversed() // leader drawn last (on top)
                    }

                    orderedSeries.forEach { playerSeries ->
                        val points = playerSeries.cumulativePoints
                        if (points.size < 2) return@forEach

                        val isFocused = focusedPlayerId == null || focusedPlayerId == playerSeries.player.id
                        val isLeader = playerSeries.finalRank == 1
                        val baseColor = Color(playerSeries.player.colorHex)
                        val lineAlpha = if (isFocused) 1f else 0.16f
                        val strokePx = when {
                            focusedPlayerId == playerSeries.player.id -> 3.5.dp.toPx()
                            isLeader && focusedPlayerId == null -> 3.dp.toPx()
                            else -> 2.2.dp.toPx()
                        }

                        val path = Path()
                        val coords = points.mapIndexed { idx, score ->
                            Offset(xFor(idx), yFor(score))
                        }

                        path.moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) {
                            val prev = coords[i - 1]
                            val curr = coords[i]
                            val midX = (prev.x + curr.x) / 2f
                            path.cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }

                        // Subtle area fill under explicitly focused player or sole leader
                        if (focusedPlayerId == playerSeries.player.id || (focusedPlayerId == null && isLeader)) {
                            val fillPath = Path().apply {
                                addPath(path)
                                lineTo(coords.last().x, h)
                                lineTo(coords.first().x, h)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        baseColor.copy(alpha = if (focusedPlayerId != null) 0.22f else 0.12f),
                                        baseColor.copy(alpha = 0f)
                                    )
                                )
                            )
                        }

                        drawPath(
                            path = path,
                            color = baseColor.copy(alpha = lineAlpha),
                            style = Stroke(
                                width = strokePx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // Round dots
                        if (isFocused && coords.size <= 24) {
                            val dotRadius = if (focusedPlayerId == playerSeries.player.id) 3.8.dp.toPx() else 3.dp.toPx()
                            coords.drop(1).forEach { pt ->
                                drawCircle(
                                    color = surfaceColor,
                                    radius = dotRadius + 1.2.dp.toPx(),
                                    center = pt
                                )
                                drawCircle(
                                    color = baseColor,
                                    radius = dotRadius,
                                    center = pt
                                )
                            }
                        }
                    }
                }

                // X-axis round labels
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val labelIndices = buildXAxisIndices(maxRounds)
                    labelIndices.forEach { idx ->
                        val text = when {
                            idx == 0 && analysis.match.tracksLife -> stringResource(R.string.stats_chart_start)
                            idx == 0 -> "0"
                            analysis.match.tracksLife -> stringResource(R.string.stats_turn_short, idx)
                            else -> stringResource(R.string.stats_round_short, idx)
                        }
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelSmall,
                            color = labelColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Goal indicator pill if target score exists
        analysis.match.targetScore?.let { goal ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(2.dp)
                        .background(goalColor)
                )
                Text(
                    text = stringResource(R.string.stats_chart_goal_label, goal),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.stats_chart_tap_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } ?: Text(
            text = stringResource(R.string.stats_chart_tap_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Interactive Player Legend Pills
        val legendEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
        val legendSpatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            analysis.series.forEach { playerSeries ->
                val isSelected = focusedPlayerId == playerSeries.player.id
                val dimmed = focusedPlayerId != null && !isSelected
                val dotColor = Color(playerSeries.player.colorHex)
                val interactionSource = remember(playerSeries.player.id) { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) {
                        dotColor.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    animationSpec = legendEffectsSpec,
                    label = "legendBg_${playerSeries.player.id}"
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (isSelected) dotColor else MaterialTheme.colorScheme.outlineVariant,
                    animationSpec = legendEffectsSpec,
                    label = "legendBorder_${playerSeries.player.id}"
                )
                val pillCorner by animateDpAsState(
                    targetValue = when {
                        isPressed -> 8.dp
                        isSelected -> 20.dp
                        else -> 14.dp
                    },
                    animationSpec = legendSpatialSpec,
                    label = "legendCorner_${playerSeries.player.id}"
                )

                Surface(
                    onClick = { onToggleFocusPlayer(playerSeries.player.id) },
                    modifier = Modifier.alpha(if (dimmed) 0.45f else 1f),
                    shape = RoundedCornerShape(pillCorner),
                    color = pillBg,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = pillBorder
                    ),
                    interactionSource = interactionSource
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = playerSeries.player.name,
                            style = if (isSelected) {
                                MaterialTheme.typography.labelMediumEmphasized
                            } else {
                                MaterialTheme.typography.labelMedium
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = playerSeries.finalScore.toString(),
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = dotColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

/**
 * Horizontal pill bar chart showing wins & win rates across top players.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WinsDistributionBarChart(
    entries: List<WinDistributionEntry>,
    onPlayerClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxWins = (entries.maxOfOrNull { it.wins } ?: 1).coerceAtLeast(1)
    val barSpatialSpec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        entries.forEach { entry ->
            val targetFraction = (entry.wins.toFloat() / maxWins.toFloat()).coerceIn(0.08f, 1f)
            val animatedFraction by animateFloatAsState(
                targetValue = targetFraction,
                animationSpec = barSpatialSpec,
                label = "winBar_${entry.playerKey}"
            )
            val barColor = Color(entry.colorHex)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onPlayerClick(entry.playerKey) }
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayerAvatarBadge(
                        name = entry.playerName,
                        colorHex = entry.colorHex,
                        size = 24.dp
                    )
                    Text(
                        text = entry.playerName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(R.string.stats_wins_count, entry.wins),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = barColor
                    )
                    Text(
                        text = stringResource(R.string.stats_win_rate_pct, entry.winRatePercent),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
            }
        }
    }
}

/**
 * Compact sparkline curve used inside Player Profile to visualize recent final scores.
 */
@Composable
fun PlayerScoreSparkline(
    scores: List<Int>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (scores.size < 2) return
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceColor = MaterialTheme.colorScheme.surface
    val minVal = (scores.minOrNull() ?: 0).coerceAtMost(0)
    val maxVal = (scores.maxOrNull() ?: 10).coerceAtLeast(minVal + 10)
    val range = (maxVal - minVal).coerceAtLeast(1)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            // Baseline & top line
            drawLine(
                color = gridColor.copy(alpha = 0.5f),
                start = Offset(0f, h),
                end = Offset(w, h),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = gridColor.copy(alpha = 0.35f),
                start = Offset(0f, h * 0.5f),
                end = Offset(w, h * 0.5f),
                strokeWidth = 1.dp.toPx()
            )

            val stepX = w / (scores.size - 1).coerceAtLeast(1)
            val coords = scores.mapIndexed { idx, value ->
                val x = idx * stepX
                val y = h - ((value - minVal).toFloat() / range.toFloat()) * h
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    val prev = coords[i - 1]
                    val curr = coords[i]
                    val midX = (prev.x + curr.x) / 2f
                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, h)
                lineTo(coords.first().x, h)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.25f), accentColor.copy(alpha = 0f))
                )
            )
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            coords.forEach { pt ->
                drawCircle(color = surfaceColor, radius = 4.2.dp.toPx(), center = pt)
                drawCircle(color = accentColor, radius = 3.dp.toPx(), center = pt)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = scores.first().toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = scores.last().toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}

private fun niceStep(span: Int): Int = when {
    span <= 20 -> 5
    span <= 50 -> 10
    span <= 120 -> 25
    span <= 250 -> 50
    span <= 500 -> 100
    span <= 1200 -> 250
    else -> 500
}

private fun buildXAxisIndices(maxRounds: Int): List<Int> {
    if (maxRounds <= 6) return (0..maxRounds).toList()
    val count = 5
    return (0 until count).map { i ->
        if (i == count - 1) maxRounds else (i * maxRounds) / (count - 1)
    }.distinct()
}
