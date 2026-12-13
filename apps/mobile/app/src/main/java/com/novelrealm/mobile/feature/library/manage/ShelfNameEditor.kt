// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.manage

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState

private const val MAX_NAME_LENGTH = 100

internal data class ShelfNameRequest(val title: UiText, val initial: String = "", val taken: List<String> = emptyList())

internal fun shelfNameProblem(name: String, request: ShelfNameRequest): UiText? {
    val trimmed = name.trim()

    return when {
        trimmed.length > MAX_NAME_LENGTH -> UiText.Plural(R.plurals.library_shelf_name_too_long, MAX_NAME_LENGTH)
        trimmed.isBlank() || trimmed == request.initial -> null
        request.taken.any { it.trim().equals(trimmed, ignoreCase = true) } ->
            UiText.Resource(R.string.library_shelf_name_taken_error)
        else -> null
    }
}

@Composable
internal fun ShelfNameEditor(id: Long?, state: LibraryUiState, onAction: (LibraryAction) -> Unit,
    onClose: (Long?) -> Unit) {
    val shelves = state.summary?.categories.orEmpty()
    val original = rememberSaveable(id) { shelves.firstOrNull { it.id == id }?.name.orEmpty() }
    val request = ShelfNameRequest(UiText.Resource(
        if (id == null) R.string.library_shelf_add_title else R.string.library_shelf_rename_title), original,
        shelves.filter { it.id != id }.map { it.name })
    var draft by rememberSaveable(id, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(original, TextRange(original.length)))
    }

    var sent by rememberSaveable(id) { mutableStateOf<String?>(null) }
    val saved = shelves.firstOrNull { (id == null || it.id == id) && it.name == sent }
    val problem = shelfNameProblem(draft.text, request)

    val submitEnabled = !state.writingShelf && problem == null && draft.text.isNotBlank() &&
        draft.text.trim() != original
    val submitId = if (id == null) R.string.library_shelf_add_label else R.string.library_shelf_rename_label
    val submitLabel = stringResource(submitId)
    val close by rememberUpdatedState(onClose)
    SideEffect(saved?.id, sent) { saved?.let { close(it.id) } }

    val focus = remember { FocusRequester() }
    SideEffect(Unit) { focus.requestFocus() }
    AlertDialog(onDismissRequest = { onClose(null) }, title = { Text(request.title.resolve()) }, text = {
        OutlinedTextField(draft, { draft = it; sent = null }, Modifier.focusRequester(focus),
            label = { Text(stringResource(R.string.library_shelf_name_label)) },
            isError = problem != null, supportingText = {
                Text((problem ?: state.shelfError)?.resolve() ?: stringResource(R.string.library_shelf_required))
            },
            singleLine = true)
    }, dismissButton = {
        TextButton({ onClose(null) }) { Text(stringResource(R.string.common_cancel)) }
    }, confirmButton = {
        TextButton({
            submitShelfName(draft.text, request, { onClose(id) }) { name ->
                sent = name
                onAction(if (id == null) LibraryAction.CreateShelf(name) else LibraryAction.RenameShelf(id, name))
            }
        }, enabled = submitEnabled) {
            Text(submitLabel)
        }
    })
}

private fun submitShelfName(text: String, request: ShelfNameRequest, unchanged: () -> Unit, save: (String) -> Unit) {
    val name = text.trim()

    if (name.isEmpty() || shelfNameProblem(name, request) != null) return

    if (name == request.initial) unchanged() else save(name)
}
