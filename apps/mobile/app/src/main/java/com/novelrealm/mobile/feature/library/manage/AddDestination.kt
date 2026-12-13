package com.novelrealm.mobile.feature.library.manage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfDestinationChoice
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfDestinationPicker
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.shelves.shelfFeedback

@Composable
internal fun AddDestination(state: LibraryUiState, onBack: () -> Unit, onAction: (LibraryAction) -> Unit,
    modifier: Modifier = Modifier) {
    NrScreen(NrFrame.Detail(NrTopBarSpec(stringResource(R.string.library_new_novels_title), onBack)),
        state.shelfFeedback(onAction), modifier) {
        val choice = ShelfDestinationChoice(state.summary?.categories.orEmpty(), state.preference)
        ShelfDestinationPicker(choice, { value ->
            onAction(LibraryAction.ChooseDestination(value))
            onBack()
        }, onBack)
    }
}
