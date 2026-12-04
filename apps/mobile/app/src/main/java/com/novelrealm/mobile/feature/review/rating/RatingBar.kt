package com.novelrealm.mobile.feature.review.rating

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val MAX_RATING = 5

val RatingRange = 1..MAX_RATING

private const val EMPTY_STAR_ALPHA = 0.5f

/** A row of five stars, read only unless [onRate] is given. */
@Composable
fun RatingBar(
    rating: Int,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    onRate: ((Int) -> Unit)? = null,
) {
    Row(modifier = modifier) {
        for (star in RatingRange) {
            Star(active = star <= rating, size = size, onClick = onRate?.let { rate -> { rate(star) } })
        }
    }
}

@Composable
private fun Star(active: Boolean, size: Dp, onClick: (() -> Unit)?) {
    val clickable = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(interactionSource = null, indication = null, onClick = onClick)
    }

    Icon(
        imageVector = if (active) Icons.Filled.Star else Icons.Filled.StarBorder,
        contentDescription = null,
        tint = if (active) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = EMPTY_STAR_ALPHA)
        },
        modifier = Modifier
            .size(size)
            .then(clickable),
    )
}
