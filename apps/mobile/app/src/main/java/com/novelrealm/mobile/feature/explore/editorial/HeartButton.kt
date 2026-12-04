package com.novelrealm.mobile.feature.explore.editorial

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val FOLLOWED_SCALE = 1f
private const val NOT_FOLLOWED_SCALE = 0.92f
private const val BACKDROP_ARGB = 0xB3000000

data class HeartSize(val button: Dp, val icon: Dp) {

    companion object {
        val HERO = HeartSize(button = 40.dp, icon = 20.dp)
        val ROW = HeartSize(button = 28.dp, icon = 15.dp)
    }
}

@Composable
internal fun HeartButton(
    inLibrary: Boolean,
    onToggle: () -> Unit,
    size: HeartSize,
    modifier: Modifier = Modifier,
) {
    val pop by animateFloatAsState(
        targetValue = if (inLibrary) FOLLOWED_SCALE else NOT_FOLLOWED_SCALE,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "heartPop",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size.button)
            .clip(CircleShape)
            .background(Color(BACKDROP_ARGB))
            .clickable(onClick = onToggle),
    ) {
        Icon(
            imageVector = if (inLibrary) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = if (inLibrary) "Retirer de ta bibliothèque" else "Ajouter à ta bibliothèque",
            tint = if (inLibrary) MaterialTheme.colorScheme.primary else Color.White,
            modifier = Modifier
                .size(size.icon)
                .graphicsLayer {
                    scaleX = pop
                    scaleY = pop
                },
        )
    }
}
