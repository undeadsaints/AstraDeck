package com.astradeck.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/**
 * The Astra star-A mark. Since 0.8 it is drawn live as a vector tile that
 * adapts to the active theme palette, so it stays crisp in the 26 dp header
 * badge and in the theme builder previews without shipping a raster asset.
 */
@Composable
fun AstraMark(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22),
) {
    AstraVectorMark(modifier = modifier, shape = shape)
}
