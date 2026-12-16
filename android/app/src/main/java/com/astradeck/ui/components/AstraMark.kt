package com.astradeck.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.astradeck.R

/**
 * The Astra rocket-A mark. The artwork is cropped to the central mark so it
 * stays legible in the 26 dp header badge and in the theme builder previews.
 */
@Composable
fun AstraMark(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22),
) {
    Image(
        painter = painterResource(R.drawable.astra_mark),
        contentDescription = "Astra",
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(shape),
    )
}
