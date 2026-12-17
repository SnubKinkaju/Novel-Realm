package com.novelrealm.mobile.core.ui.category

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.choice.NrCheckRow
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceRow
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation

data class RemoveNovelPrompt(val count: Int = 1, val hasDownloads: Boolean = false, val allowFilesOnly: Boolean = false)

data class RemoveNovelActions(
    val onDismiss: () -> Unit,
    val onConfirm: (removeFromLibrary: Boolean, deleteDownloads: Boolean) -> Unit,
)

@Composable
fun RemoveNovelDialog(target: RemoveNovelPrompt, actions: RemoveNovelActions, modifier: Modifier = Modifier) {
    val choose = target.hasDownloads && target.allowFilesOnly
    var library by rememberSaveable(choose) { mutableStateOf(!choose) }
    var files by rememberSaveable(target.hasDownloads) { mutableStateOf(false) }
    val confirm = stringResource(if (choose) R.string.common_delete else R.string.library_selection_remove_label)
    val message = pluralStringResource(
        if (choose) R.plurals.library_delete_options else R.plurals.library_confirm_remove, target.count, target.count)
    val prompt = NrConfirmation(confirm, message, confirm, stringResource(R.string.common_cancel),
        destructive = true, enabled = library || files)

    NrConfirmDialog(prompt, NrConfirmEvents({ actions.onConfirm(library, files) }, actions.onDismiss), modifier) {
        if (choose) {
            NrCheckRow(NrChoiceRow(stringResource(R.string.library_selection_remove_label)), ToggleableState(library),
                onToggle = { library = !library })
        }

        if (target.hasDownloads) {
            NrCheckRow(NrChoiceRow(stringResource(R.string.library_delete_files)), ToggleableState(files),
                onToggle = { files = !files })
        }
    }
}
