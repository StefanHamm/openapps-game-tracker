package com.scoredeck.cast.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scoredeck.cast.CastDisplayController
import com.scoredeck.cast.CastScreenGroup
import com.scoredeck.cast.CastTransport
import com.scoredeck.cast.ExternalDisplayInfo
import com.scoredeck.cast.QrCodeMatrix
import com.scoredeck.cast.R
import com.scoredeck.cast.groupDisplaysByTv
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.TonalPillButton
import com.scoredeck.core.ui.components.TvBackground
import com.scoredeck.core.ui.components.TvBorder
import com.scoredeck.core.ui.components.TvText
import kotlinx.coroutines.delay

/**
 * Renders the Cast control sheet and full-screen TV preview overlay driven by [controller],
 * and keeps the controller's TV scoreboard content slot up to date.
 */
@Composable
fun CastOverlay(
    controller: CastDisplayController,
    scoreboard: CastScoreboardState? = null,
    waitingTitle: String = "",
    tvContent: @Composable () -> Unit
) {
    val castState by controller.uiState.collectAsStateWithLifecycle()
    val latestTvContent by rememberUpdatedState(tvContent)

    LaunchedEffect(controller) {
        controller.setTvContent { latestTvContent() }
    }

    LaunchedEffect(controller, scoreboard, waitingTitle) {
        controller.updateScoreboard(
            scoreboard = scoreboard,
            waitingTitle = waitingTitle
        )
    }

    if (castState.isSheetOpen) {
        CastControlSheet(
            externalDisplays = castState.externalDisplays,
            onConnectDisplay = controller::connect,
            onDisconnect = controller::disconnect,
            onOpenBigScreenPreview = controller::openBigScreenPreview,
            onDismiss = controller::dismissSheet,
            webCastUrl = castState.webCastUrl,
            isWebCastActive = castState.isWebCastActive,
            onStartWebCast = controller::startWebCast,
            onStopWebCast = controller::stopWebCast
        )
    }

    if (castState.isBigScreenPreviewOpen) {
        TvPreviewDialog(onDismiss = controller::closeBigScreenPreview) {
            tvContent()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CastControlSheet(
    externalDisplays: List<ExternalDisplayInfo>,
    onConnectDisplay: (String) -> Unit,
    onDisconnect: () -> Unit,
    onOpenBigScreenPreview: () -> Unit,
    onDismiss: () -> Unit,
    webCastUrl: String? = null,
    isWebCastActive: Boolean = false,
    onStartWebCast: () -> Unit = {},
    onStopWebCast: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = stringResource(R.string.cast_sheet_title),
                    style = MaterialTheme.typography.headlineSmallEmphasized
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val screenGroups = remember(externalDisplays) {
                        groupDisplaysByTv(externalDisplays)
                    }
                    if (screenGroups.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = stringResource(R.string.cast_no_displays),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.cast_external_displays),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        screenGroups.forEach { group ->
                            ScreenGroupRow(
                                group = group,
                                onConnectDisplay = onConnectDisplay,
                                onDisconnect = onDisconnect
                            )
                        }
                    }
                }
            }

            WebBrowserCastCard(
                webCastUrl = webCastUrl,
                isWebCastActive = isWebCastActive,
                onStartWebCast = onStartWebCast,
                onStopWebCast = onStopWebCast
            )

            WirelessDisplaySettingsCard(onDismissSheet = onDismiss)

            TonalPillButton(
                text = stringResource(R.string.cast_preview_tv),
                icon = Icons.Rounded.Tv,
                onClick = {
                    onDismiss()
                    onOpenBigScreenPreview()
                },
                height = 48.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ScreenGroupRow(
    group: CastScreenGroup,
    onConnectDisplay: (String) -> Unit,
    onDisconnect: () -> Unit
) {
    val single = group.options.singleOrNull()
    if (single != null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (single.isConnected) {
                        Icons.Rounded.CastConnected
                    } else {
                        Icons.Rounded.Tv
                    },
                    contentDescription = null,
                    tint = if (single.isConnected) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = single.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when {
                        single.isAwaitingPairing ->
                            stringResource(R.string.cast_accept_on_tv)
                        single.isConnecting ->
                            stringResource(R.string.cast_connecting)
                        else -> transportLabel(single.transport)
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (single.isAwaitingPairing) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (single.isConnected || single.isConnecting) {
                OutlinedPillButton(
                    text = stringResource(R.string.cast_disconnect),
                    contentColor = MaterialTheme.colorScheme.error,
                    onClick = onDisconnect,
                    height = 38.dp
                )
            } else {
                TonalPillButton(
                    text = stringResource(R.string.cast_connect_display),
                    onClick = { onConnectDisplay(single.id) },
                    height = 38.dp
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (group.isConnected) {
                    Icons.Rounded.CastConnected
                } else {
                    Icons.Rounded.Tv
                },
                contentDescription = null,
                tint = if (group.isConnected) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val active = group.activeOption
                val statusSubtitle = when {
                    group.isAwaitingPairing -> stringResource(R.string.cast_accept_on_tv)
                    active != null && active.isConnecting ->
                        "${stringResource(R.string.cast_connecting)} · ${transportLabel(active.transport)}"
                    active != null && active.isConnected -> transportLabel(active.transport)
                    else -> null
                }
                if (statusSubtitle != null) {
                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            group.isAwaitingPairing -> MaterialTheme.colorScheme.primary
                            group.isConnected -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            group.options.forEach { option ->
                if (option.isConnected || option.isConnecting) {
                    OutlinedPillButton(
                        text = stringResource(R.string.cast_disconnect),
                        contentColor = MaterialTheme.colorScheme.error,
                        onClick = onDisconnect,
                        height = 36.dp
                    )
                } else {
                    TonalPillButton(
                        text = transportLabel(option.transport),
                        onClick = { onConnectDisplay(option.id) },
                        height = 36.dp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WebBrowserCastCard(
    webCastUrl: String?,
    isWebCastActive: Boolean,
    onStartWebCast: () -> Unit,
    onStopWebCast: () -> Unit
) {
    val context = LocalContext.current
    var copied by remember(webCastUrl) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_800L)
            copied = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = if (isWebCastActive) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.cast_web_title),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.cast_web_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isWebCastActive) {
                    OutlinedPillButton(
                        text = stringResource(R.string.cast_disconnect),
                        contentColor = MaterialTheme.colorScheme.error,
                        onClick = onStopWebCast,
                        height = 38.dp
                    )
                } else {
                    TonalPillButton(
                        text = stringResource(R.string.cast_web_start),
                        onClick = onStartWebCast,
                        height = 38.dp
                    )
                }
            }

            if (isWebCastActive && !webCastUrl.isNullOrBlank()) {
                val qr = remember(webCastUrl) { QrCodeMatrix.encode(webCastUrl) }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (qr != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            QrCodeCanvas(
                                matrix = qr,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .size(164.dp)
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = webCastUrl,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                    TonalPillButton(
                        text = if (copied) {
                            stringResource(R.string.cast_web_copied)
                        } else {
                            stringResource(R.string.cast_web_copy)
                        },
                        icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("ScoreDeck", webCastUrl))
                            copied = true
                        },
                        height = 40.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun QrCodeCanvas(
    matrix: QrCodeMatrix,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = matrix.size
        val cell = minOf(size.width, size.height) / count
        val offsetX = (size.width - cell * count) / 2f
        val offsetY = (size.height - cell * count) / 2f
        for (y in 0 until count) {
            for (x in 0 until count) {
                if (matrix[x, y]) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(offsetX + x * cell, offsetY + y * cell),
                        size = Size(cell + 0.5f, cell + 0.5f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WirelessDisplaySettingsCard(
    onDismissSheet: () -> Unit
) {
    val context = LocalContext.current
    val castSettingsIntent = remember {
        Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val canOpen = remember(context) {
        runCatching {
            castSettingsIntent.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
    }
    if (!canOpen) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Cast,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.cast_wireless_display_title),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.cast_wireless_display_subtitle),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TonalPillButton(
                text = stringResource(R.string.cast_wireless_display_open),
                onClick = {
                    onDismissSheet()
                    runCatching { context.startActivity(castSettingsIntent) }
                },
                height = 38.dp
            )
        }
    }
}

@Composable
private fun transportLabel(transport: CastTransport): String = when (transport) {
    CastTransport.GOOGLE_CAST -> stringResource(R.string.cast_transport_google_cast)
    CastTransport.LG_WEBOS -> stringResource(R.string.cast_transport_lg_webos)
    CastTransport.SAMSUNG_TIZEN -> stringResource(R.string.cast_transport_samsung_tizen)
    CastTransport.DLNA -> stringResource(R.string.cast_transport_dlna)
    CastTransport.PRESENTATION -> stringResource(R.string.cast_transport_display)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TvPreviewDialog(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TvBackground)
                .systemBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tv,
                        contentDescription = null,
                        tint = TvText.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.cast_preview_tv),
                        style = MaterialTheme.typography.labelLarge,
                        color = TvText.copy(alpha = 0.72f)
                    )
                }
                Button(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(
                        shape = CircleShape,
                        pressedShape = RoundedCornerShape(12.dp)
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1E293B),
                        contentColor = TvText
                    ),
                    border = BorderStroke(1.dp, TvBorder),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 14.dp,
                        vertical = 6.dp
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.cast_close_preview),
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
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
