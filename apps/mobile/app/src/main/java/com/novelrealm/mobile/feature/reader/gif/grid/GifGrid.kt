package com.novelrealm.mobile.feature.reader.gif.grid

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.GifResponse
import com.novelrealm.mobile.core.ui.gif.AnimatedGif
import com.novelrealm.mobile.core.ui.gif.gifAspectRatio
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerAction
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerUiState

private const val GRID_COLUMNS = 2
private val GRID_HEIGHT = 320.dp
private const val FAVORITES_TILE_KEY = "favorites-tile"
private const val FAVORITES_TILE_RATIO = 4f / 3f
private const val TILE_GRADIENT_END_ALPHA = 0.7f
private const val TILE_COUNT_ALPHA = 0.85f
private const val MIN_CELL_RATIO = 0.6f
private const val MAX_CELL_RATIO = 2.2f
private const val CELL_BACKGROUND_ALPHA = 0.06f
private const val STAR_BACKDROP_ALPHA = 0.35f
private const val STAR_RESTING_SCALE = 0.9f
private const val FAVORITE_STAR_ARGB = 0xFFFFC53D

private data class StarLook(val icon: ImageVector, val description: String, val tint: Color)

private val favoriteStar = StarLook(Icons.Filled.Star, "Retirer des favoris", Color(FAVORITE_STAR_ARGB))
private val plainStar = StarLook(Icons.Outlined.StarBorder, "Ajouter aux favoris", Color.White)

@Composable
internal fun GifGrid(uiState: GifPickerUiState, onAction: (GifPickerAction) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(GRID_COLUMNS),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().height(GRID_HEIGHT),
    ) {
        if (uiState.showsFavoritesTile) {
            item(key = FAVORITES_TILE_KEY) {
                FavoritesTile(
                    count = uiState.favorites.size,
                    onClick = { onAction(GifPickerAction.ShowFavorites(visible = true)) },
                )
            }
        }

        items(uiState.shownGifs, key = { it.id }) { gif ->
            GifCell(
                gif = gif,
                favorite = uiState.isFavorite(gif),
                onClick = { onAction(GifPickerAction.Pick(gif)) },
                onToggleFavorite = { onAction(GifPickerAction.ToggleFavorite(gif)) },
            )
        }

        if (uiState.canLoadMore) {
            item(span = { GridItemSpan(GRID_COLUMNS) }) {
                LoadMoreFooter(
                    loadingMore = uiState.loadingMore,
                    onLoadMore = { onAction(GifPickerAction.LoadMore) },
                )
            }
        }
    }
}

/** The size of a thumbnail and a gradient with a star, so that it stands apart from the GIFs around it. */
@Composable
private fun FavoritesTile(count: Int, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(FAVORITES_TILE_RATIO)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(primary, primary.copy(alpha = TILE_GRADIENT_END_ALPHA))))
            .clickable(onClick = onClick),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(26.dp),
            )

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Favoris",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
            )

            if (count > 0) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = TILE_COUNT_ALPHA),
                )
            }
        }
    }
}

/**
 * An animated thumbnail, so the reader sees what a GIF does before picking it. The lazy grid composes only the visible
 * cells and Coil releases the decoder of a cell that leaves the screen, so only what is on screen animates.
 */
@Composable
private fun GifCell(
    gif: GifResponse,
    favorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val ratio = gifAspectRatio(gif.width, gif.height).coerceIn(MIN_CELL_RATIO, MAX_CELL_RATIO)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = CELL_BACKGROUND_ALPHA))
            .clickable(onClick = onClick),
    ) {
        AnimatedGif(gifUrl = gif.url, stillUrl = gif.previewUrl.ifBlank { gif.url })
        FavoriteStar(
            favorite = favorite,
            onToggle = onToggleFavorite,
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
        )
    }
}

/** Its own `clickable` consumes the tap before the cell: the star toggles the favorite without picking the GIF. */
@Composable
private fun FavoriteStar(
    favorite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val look = if (favorite) favoriteStar else plainStar
    val pop by animateFloatAsState(targetValue = if (favorite) 1f else STAR_RESTING_SCALE, label = "starPop")

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = STAR_BACKDROP_ALPHA))
            .clickable(onClick = onToggle),
    ) {
        Icon(
            imageVector = look.icon,
            contentDescription = look.description,
            tint = look.tint,
            modifier = Modifier
                .size(16.dp)
                .scale(if (favorite) pop else 1f),
        )
    }
}

@Composable
private fun LoadMoreFooter(loadingMore: Boolean, onLoadMore: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        if (loadingMore) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Text(
                text = "Plus de GIF",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onLoadMore)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}
