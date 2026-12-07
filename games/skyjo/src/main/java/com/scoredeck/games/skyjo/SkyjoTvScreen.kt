package com.scoredeck.games.skyjo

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.ui.components.CastTvWaiting
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.TvAccent
import com.scoredeck.core.ui.components.TvBorder
import com.scoredeck.core.ui.components.TvDensity
import com.scoredeck.core.ui.components.TvGold
import com.scoredeck.core.ui.components.TvMuted
import com.scoredeck.core.ui.components.TvNegative
import com.scoredeck.core.ui.components.TvPositive
import com.scoredeck.core.ui.components.TvScaffold
import com.scoredeck.core.ui.components.TvSurface
import com.scoredeck.core.ui.components.TvSurfaceLeader
import com.scoredeck.core.ui.components.TvText
import com.scoredeck.core.ui.components.formatSignedScore
import com.scoredeck.core.ui.components.planTvCardGrid

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SkyjoTvScreen(match: SkyjoMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.skyjo_game_title))
        return
    }

    val shown = match.tvRound()
    val leaderIds = match.leaderIds()
    val orderedPlayers = match.rankedPlayers()
    val badges = buildList {
        add(stringResource(CoreR.string.game_round_label, shown.roundNumber))
        match.targetScore?.let {
            add(stringResource(CoreR.string.game_target_badge, it))
        }
        add(stringResource(R.string.skyjo_tv_lowest_wins))
        if (match.variant.hasActionBonuses) {
            add(stringResource(R.string.skyjo_variant_action))
        }
    }

    TvScaffold(
        title = "${stringResource(R.string.skyjo_game_title)}  ·  ${match.groupName}",
        subtitle = null,
        badges = badges
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            if (orderedPlayers.isEmpty()) {
                CastTvWaiting(title = "")
                return@BoxWithConstraints
            }
            val gap = if (orderedPlayers.size >= 7) 8.dp else 10.dp
            val plan = planTvCardGrid(
                itemCount = orderedPlayers.size,
                availableWidthDp = maxWidth.value,
                availableHeightDp = maxHeight.value,
                minCardWidthDp = if (maxWidth.value < 540f) 240f else 220f,
                preferredRowHeightDp = 110f,
                minRowHeightDp = 64f,
                gapDp = gap.value,
                maxColumns = 4
            )
            val rows = orderedPlayers.chunked(plan.columns)

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                rows.forEach { rowPlayers ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        rowPlayers.forEach { player ->
                            val rank = match.rankOf(player.id)
                            val raw = shown.rawScores[player.id] ?: 0
                            val roundPoints = shown.roundPoints[player.id] ?: 0
                            val total = shown.totals[player.id] ?: 0
                            val isLeader = player.id in leaderIds
                            val isFinisher = shown.finisherId == player.id
                            val isDoubled = shown.doubledPlayerId == player.id
                            val isEntered = player.id in shown.enteredIds

                            SkyjoTvPlayerCard(
                                rank = rank,
                                player = player,
                                rawScore = raw,
                                roundPoints = roundPoints,
                                total = total,
                                targetScore = match.targetScore,
                                isLeader = isLeader,
                                isFinisher = isFinisher,
                                isDoubled = isDoubled,
                                isEntered = isEntered,
                                density = plan.density,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        repeat(plan.columns - rowPlayers.size) {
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
private fun SkyjoTvPlayerCard(
    rank: Int,
    player: SkyjoPlayer,
    rawScore: Int,
    roundPoints: Int,
    total: Int,
    targetScore: Int?,
    isLeader: Boolean,
    isFinisher: Boolean,
    isDoubled: Boolean,
    isEntered: Boolean,
    density: TvDensity,
    modifier: Modifier = Modifier
) {
    val horizontalPad = when (density) {
        TvDensity.COMFORTABLE -> 16.dp
        TvDensity.COMPACT -> 12.dp
        TvDensity.DENSE -> 10.dp
    }
    val verticalPad = when (density) {
        TvDensity.COMFORTABLE -> 12.dp
        TvDensity.COMPACT -> 8.dp
        TvDensity.DENSE -> 6.dp
    }
    val avatarSize = when (density) {
        TvDensity.COMFORTABLE -> 38.dp
        TvDensity.COMPACT -> 30.dp
        TvDensity.DENSE -> 24.dp
    }
    val nameStyle = when (density) {
        TvDensity.COMFORTABLE -> MaterialTheme.typography.titleLargeEmphasized
        TvDensity.COMPACT -> MaterialTheme.typography.titleMediumEmphasized
        TvDensity.DENSE -> MaterialTheme.typography.labelLarge
    }
    val totalStyle = when (density) {
        TvDensity.COMFORTABLE -> MaterialTheme.typography.headlineMediumEmphasized
        TvDensity.COMPACT -> MaterialTheme.typography.headlineSmallEmphasized
        TvDensity.DENSE -> MaterialTheme.typography.titleLargeEmphasized
    }
    val deltaStyle = when (density) {
        TvDensity.COMFORTABLE -> MaterialTheme.typography.titleMediumEmphasized
        TvDensity.COMPACT -> MaterialTheme.typography.titleSmall
        TvDensity.DENSE -> MaterialTheme.typography.labelMedium
    }

    val nearLimit = targetScore != null && targetScore > 0 && total >= targetScore
    val borderColor = when {
        isDoubled || nearLimit -> TvNegative
        isLeader -> TvGold
        else -> TvBorder
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (density == TvDensity.DENSE) 12.dp else 16.dp),
        color = if (isLeader) TvSurfaceLeader else TvSurface,
        border = BorderStroke(
            width = if (isLeader || isDoubled || nearLimit) 2.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPad, vertical = verticalPad),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (density == TvDensity.DENSE) 6.dp else 10.dp)
            ) {
                Text(
                    text = "#$rank",
                    style = if (density == TvDensity.DENSE) {
                        MaterialTheme.typography.labelMedium
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (isLeader) TvGold else TvMuted,
                    maxLines = 1,
                    softWrap = false
                )
                PlayerAvatarBadge(
                    name = player.name,
                    colorHex = player.colorHex,
                    size = avatarSize
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = player.name,
                        style = nameStyle,
                        color = TvText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLeader) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = TvGold,
                            modifier = Modifier.size(if (density == TvDensity.DENSE) 14.dp else 20.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isEntered) {
                        Text(
                            text = formatSignedScore(roundPoints),
                            style = deltaStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                isDoubled -> TvNegative
                                roundPoints <= 0 -> TvPositive
                                roundPoints >= 20 -> TvNegative
                                else -> TvMuted
                            },
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Text(
                        text = total.toString(),
                        style = totalStyle,
                        color = when {
                            nearLimit -> TvNegative
                            isLeader -> TvPositive
                            else -> TvText
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (targetScore != null && targetScore > 0 && density != TvDensity.DENSE) {
                SkyjoTvDangerBar(
                    fraction = total.coerceAtLeast(0).toFloat() / targetScore.toFloat()
                )
            }

            val finisherLabel = stringResource(R.string.skyjo_finisher_badge)
            val doubledLabel = stringResource(R.string.skyjo_doubled_badge)

            if (density == TvDensity.DENSE) {
                val summary = buildList {
                    if (isDoubled) add("$rawScore×2 = $roundPoints")
                    else if (isFinisher) add(finisherLabel)
                    if (targetScore != null && targetScore > 0) add("$total/$targetScore")
                }.joinToString(" · ").ifEmpty { "—" }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDoubled) TvNegative else TvMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    maxLines = 1
                ) {
                    if (isFinisher) {
                        SkyjoTvChip(
                            label = finisherLabel,
                            container = Color(0xFF0C4A6E),
                            content = Color(0xFFBAE6FD),
                            compact = density != TvDensity.COMFORTABLE
                        )
                    }
                    if (isDoubled) {
                        SkyjoTvChip(
                            label = "$doubledLabel ($rawScore×2)",
                            container = Color(0xFF7F1D1D),
                            content = Color(0xFFFECACA),
                            compact = density != TvDensity.COMFORTABLE
                        )
                    }
                    if (!isFinisher && !isDoubled && isEntered && roundPoints <= 0) {
                        SkyjoTvChip(
                            label = formatSignedScore(roundPoints),
                            container = Color(0xFF064E3B),
                            content = Color(0xFFA7F3D0),
                            compact = density != TvDensity.COMFORTABLE
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkyjoTvDangerBar(
    fraction: Float,
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val barColor = when {
        clamped >= 0.85f -> TvNegative
        clamped >= 0.65f -> TvGold
        else -> TvAccent
    }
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
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun SkyjoTvChip(
    label: String,
    container: Color,
    content: Color,
    compact: Boolean
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = container,
        contentColor = content
    ) {
        Text(
            text = label,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 2.dp else 3.dp
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}
