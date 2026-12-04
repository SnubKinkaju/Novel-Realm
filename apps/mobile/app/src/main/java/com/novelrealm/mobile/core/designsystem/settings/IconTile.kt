package com.novelrealm.mobile.core.designsystem.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

private const val BACKGROUND_ALPHA = 0.14f
private const val TILE_TO_CORNER_RATIO = 2.8f
private val TILE_SIZE = 40.dp
private val TILE_CORNER = TILE_SIZE / TILE_TO_CORNER_RATIO
private val ICON_SIZE = TILE_SIZE / 2

@Composable
fun IconTile(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(TILE_SIZE)
            .clip(RoundedCornerShape(TILE_CORNER))
            .background(tint.copy(alpha = BACKGROUND_ALPHA)),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(ICON_SIZE),
        )
    }
}
