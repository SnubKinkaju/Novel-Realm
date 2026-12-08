package com.novelrealm.mobile.feature.reader.gif.grid

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.lift.rememberNrLiftState
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeleton
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.designsystem.sheet.NrSheetHandle
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerAction
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerContent
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerUiState

/**
 * The content of the GIF sheet: its handle, the search, the chips and the grid. The sheet has no way back of its own:
 * it closes on a drag down, a tap above it, or Back.
 */
@Composable
internal fun GifPickerSheet(uiState: GifPickerUiState, onAction: (GifPickerAction) -> Unit,
    modifier: Modifier = Modifier, owner: NrAppearance = materialAppearance()) {
    val lift = rememberNrLiftState()
    val events = remember(lift, onAction) { GifTileEvents(lift, onAction) }

    Column(modifier.fillMaxWidth()) {
        NrSheetHandle()
        GifSearchField(uiState.query, { onAction(GifPickerAction.ChangeQuery(it)) },
            Modifier.padding(horizontal = NrSpace.md))
        GifShelves(uiState.selectedShelf, uiState.favorites.size) { onAction(GifPickerAction.SelectShelf(it)) }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            owner.PickerResults(uiState, events)
            uiState.notice?.let { notice ->
                NrSnackbarHost(NrNoticeQueue(listOf(NrNotice("favorite/$notice", notice))) { _, _ ->
                    onAction(GifPickerAction.NoticeShown)
                }, Modifier.align(Alignment.BottomCenter))
            }
        }
    }

    owner.GifLiftMenu(uiState, lift, onAction)
}

@Composable
private fun NrAppearance.PickerResults(uiState: GifPickerUiState, events: GifTileEvents) {
    val appearance = this

    when (uiState.content) {
        GifPickerContent.LOADING -> NrSkeleton(NrSkeletonPattern.MediaGrid, owner = appearance)
        GifPickerContent.ERROR -> EmptyScreen(uiState.error.orEmpty(), actionLabel = "Réessayer",
            onAction = { events.onAction(GifPickerAction.Retry) })
        GifPickerContent.EMPTY -> EmptyScreen("Aucun GIF trouvé")
        GifPickerContent.NO_FAVORITES -> EmptyScreen("Maintenez un GIF pour l'ajouter à vos favoris")
        // Each chip opens its grid at the top.
        GifPickerContent.GRID -> key(uiState.selectedShelf) { appearance.GifGrid(uiState, events) }
    }
}
