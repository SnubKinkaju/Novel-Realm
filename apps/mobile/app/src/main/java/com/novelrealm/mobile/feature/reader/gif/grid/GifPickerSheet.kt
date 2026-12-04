package com.novelrealm.mobile.ui.gif

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto

private const val HANDLE_ALPHA = 0.35f
private const val ATTRIBUTION_ALPHA = 0.5f
private const val PILL_CORNER_PERCENT = 50
private val LOADING_HEIGHT = 200.dp
private val MESSAGE_HEIGHT = 120.dp

data class GifPickerActions(
    val onPick: (GifDto) -> Unit,
    val onClose: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onFavoritesViewChange: (Boolean) -> Unit,
    val onLoadMore: () -> Unit,
    val onToggleFavorite: (GifDto) -> Unit,
)

@Composable
fun GifPickerSheet(
    state: GifPickerState,
    actions: GifPickerActions,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 6.dp,
        shadowElevation = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            // Swallows the taps on the sheet so that they never reach the scrim that closes it.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 14.dp)
                .padding(top = 10.dp, bottom = 12.dp),
        ) {
            SheetTopBar(onClose = actions.onClose)
            Spacer(Modifier.height(12.dp))

            if (state.showingFavorites) {
                FavoritesHeader(count = state.favorites.size, onBack = { actions.onFavoritesViewChange(false) })
            } else {
                GifSearchField(query = state.query, onQueryChange = actions.onQueryChange)
            }

            Spacer(Modifier.height(10.dp))
            GifPickerBody(state = state, actions = actions)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "GIF fournis par KLIPY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = ATTRIBUTION_ALPHA),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun SheetTopBar(onClose: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = 38.dp, height = 4.dp)
                .clip(RoundedCornerShape(PILL_CORNER_PERCENT))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA)),
        )

        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Fermer",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .clip(CircleShape)
                .clickable(onClick = onClose)
                .padding(7.dp)
                .size(17.dp),
        )
    }
}

@Composable
private fun GifPickerBody(state: GifPickerState, actions: GifPickerActions) {
    when (state.content) {
        GifPickerContent.LOADING -> CenteredBox(height = LOADING_HEIGHT) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        }

        GifPickerContent.ERROR -> CenteredBox(height = MESSAGE_HEIGHT) {
            PickerMessage(state.error.orEmpty())
        }

        GifPickerContent.EMPTY -> CenteredBox(height = MESSAGE_HEIGHT) {
            PickerMessage(emptyMessage(state))
        }

        GifPickerContent.GRID -> GifGrid(state = state, actions = actions)
    }
}

private fun emptyMessage(state: GifPickerState): String = when {
    state.searching -> "Aucun GIF pour « ${state.query} »"
    state.showingFavorites -> "Aucun favori pour l'instant.\nÉtoile un GIF pour le retrouver ici."
    else -> "Aucun GIF pour le moment"
}

@Composable
private fun CenteredBox(height: Dp, content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth().height(height),
    ) { content() }
}

@Composable
private fun PickerMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
