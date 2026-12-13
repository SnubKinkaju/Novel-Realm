package com.novelrealm.mobile.feature.novel.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfChoice
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfChoiceDialog

@Composable
internal fun CategoryPickerDialog(uiState: NovelLibraryUiState, onAction: (NovelLibraryAction) -> Unit,
    onDismiss: () -> Unit) {
    key(uiState.novelId, uiState.entry?.membershipVersion, uiState.summary?.shelfVersion) {
        ShelfChoiceDialog(ShelfChoice(uiState.categories, uiState.shelvedIds, !uiState.busy, uiState.error?.resolve()),
            onConfirm = { onAction(NovelLibraryAction.ApplyShelves(it.applyTo(uiState.shelvedIds))) },
            onDismiss = onDismiss)
    }
}
