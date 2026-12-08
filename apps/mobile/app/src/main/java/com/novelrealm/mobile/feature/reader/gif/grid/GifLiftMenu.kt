package com.novelrealm.mobile.feature.reader.gif.grid

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.novelrealm.mobile.core.designsystem.lift.NrLiftMenu
import com.novelrealm.mobile.core.designsystem.lift.NrLiftMenuSpec
import com.novelrealm.mobile.core.designsystem.lift.NrLiftState
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.gif.favoriteLabel
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerAction
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerUiState

/**
 * The menu of the GIF a long press lifted, the one of the quotes of a profile: the GIF larger at its proportions, then
 * « Ajouter aux favoris » or « Retirer des favoris », and « Envoyer ». The GIF and whether it was a favourite are kept
 * from the lift: removing it from the favourites takes it out of the grid at once, while its copy fades.
 */
@Composable
internal fun NrAppearance.GifLiftMenu(uiState: GifPickerUiState, lift: NrLiftState,
    onAction: (GifPickerAction) -> Unit) {
    val key = lift.lifted?.key ?: return
    val found = uiState.shownGifs.firstOrNull { it.id == key }
    var held by remember(key) { mutableStateOf(found) }

    if (found != null) held = found

    val gif = held ?: return
    val favorite = remember(key) { uiState.isFavorite(gif) }
    val heart = if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
    val items = listOf(
        NrMenuItemSpec(favoriteLabel(favorite), { onAction(GifPickerAction.ToggleFavorite(gif)) }, heart),
        NrMenuItemSpec(SEND_LABEL, { onAction(GifPickerAction.Pick(gif)) }, Icons.AutoMirrored.Outlined.Send),
    )

    this.NrLiftMenu(lift, NrLiftMenuSpec(items, MENU_LABEL)) { LiftedGif(gif, motion) }
}
