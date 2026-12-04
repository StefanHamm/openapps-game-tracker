package com.scoredeck.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

/**
 * The same circular adaptive icon used on the Android home screen:
 * launcher background with the foreground artwork layered on top.
 */
@Composable
fun GameAppIcon(
    @DrawableRes backgroundRes: Int,
    @DrawableRes foregroundRes: Int,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    Box(modifier = modifier.clip(CircleShape)) {
        Image(
            painter = painterResource(backgroundRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )
        Image(
            painter = painterResource(foregroundRes),
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )
    }
}
