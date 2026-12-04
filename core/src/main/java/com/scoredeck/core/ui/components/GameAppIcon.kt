package com.scoredeck.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.scoredeck.core.game.GameDescriptor

/**
 * Launcher foreground artwork only. The vector is drawn on the 108dp adaptive-icon
 * canvas, so it is scaled up to the 66dp safe zone and the slate background is left off.
 */
@Composable
fun GameAppIcon(
    @DrawableRes foregroundRes: Int,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    Image(
        painter = painterResource(foregroundRes),
        contentDescription = contentDescription,
        modifier = modifier
            .clipToBounds()
            .graphicsLayer {
                val zoom = 108f / 66f
                scaleX = zoom
                scaleY = zoom
            },
        contentScale = ContentScale.Fit
    )
}

@Composable
fun GameMark(
    descriptor: GameDescriptor,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val launcherForegroundRes = descriptor.launcherForegroundRes
    val iconDrawableRes = descriptor.iconDrawableRes
    when {
        launcherForegroundRes != null -> GameAppIcon(
            foregroundRes = launcherForegroundRes,
            contentDescription = contentDescription,
            modifier = modifier
        )
        iconDrawableRes != null -> Image(
            painter = painterResource(iconDrawableRes),
            contentDescription = contentDescription,
            modifier = modifier.clip(CircleShape)
        )
        else -> Box(
            modifier = modifier
                .clip(CircleShape)
                .background(Color(descriptor.accentColorHex)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = descriptor.icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.fillMaxSize(0.5f)
            )
        }
    }
}
