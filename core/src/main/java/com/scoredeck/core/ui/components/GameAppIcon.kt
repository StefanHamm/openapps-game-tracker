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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.scoredeck.core.game.GameDescriptor

/**
 * In-app mark. The drawable is the artwork only, already cropped to the area
 * visible on the home-screen icon, so it fills the slot without the slate plate.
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
        modifier = modifier,
        contentScale = ContentScale.Fit
    )
}

@Composable
fun GameMark(
    descriptor: GameDescriptor,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val iconDrawableRes = descriptor.iconDrawableRes ?: descriptor.launcherForegroundRes
    when {
        iconDrawableRes != null -> GameAppIcon(
            foregroundRes = iconDrawableRes,
            contentDescription = contentDescription,
            modifier = modifier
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
