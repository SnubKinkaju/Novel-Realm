// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88,
// app/src/main/java/eu/kanade/presentation/category/components/CategoryDialogs.kt.
// Modified for Novel Realm: the name field shared by the dialog that creates and the one that renames, which also
// refuses a name longer than the sync carries.
package com.novelrealm.mobile.feature.library.categoryedit

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R

/** The longest name of a category, which the server keeps for the other devices of the member. */
internal const val MAX_CATEGORY_NAME_LENGTH = 100

/** Why [name] cannot name a category, null when it can; [names] are those the categories already have. */
internal fun categoryNameProblem(name: String, names: List<String>): CategoryNameProblem? = when {
    name.isEmpty() -> CategoryNameProblem.Required
    name in names -> CategoryNameProblem.Taken
    name.length > MAX_CATEGORY_NAME_LENGTH -> CategoryNameProblem.TooLong
    else -> null
}

internal enum class CategoryNameProblem { Required, Taken, TooLong }

@Composable
internal fun CategoryCreateDialog(onDismissRequest: () -> Unit, categories: List<String>,
    modifier: Modifier = Modifier, onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val problem = categoryNameProblem(name, categories)

    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        confirmButton = {
            TextButton(enabled = problem == null, onClick = {
                onCreate(name)
                onDismissRequest()
            }) { Text(stringResource(R.string.library_shelf_add_label)) }
        },
        dismissButton = { TextButton(onDismissRequest) { Text(stringResource(R.string.common_cancel)) } },
        title = { Text(stringResource(R.string.library_shelf_add_title)) },
        text = { NameField(name, problem) { name = it } },
    )
}

@Composable
internal fun CategoryRenameDialog(onDismissRequest: () -> Unit, categories: List<String>, category: String,
    onRename: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(category) }
    var valueHasChanged by rememberSaveable { mutableStateOf(false) }
    val problem = categoryNameProblem(name, categories)

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(enabled = valueHasChanged && problem == null, onClick = {
                onRename(name)
                onDismissRequest()
            }) { Text(stringResource(R.string.library_shelf_rename_label)) }
        },
        dismissButton = { TextButton(onDismissRequest) { Text(stringResource(R.string.common_cancel)) } },
        title = { Text(stringResource(R.string.library_shelf_rename_title)) },
        text = {
            NameField(name, problem.takeIf { valueHasChanged }) {
                valueHasChanged = name != it
                name = it
            }
        },
    )
}

@Composable
internal fun CategoryDeleteDialog(onDismissRequest: () -> Unit, category: String, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton({
                onDelete()
                onDismissRequest()
            }) { Text(stringResource(R.string.common_delete)) }
        },
        dismissButton = { TextButton(onDismissRequest) { Text(stringResource(R.string.common_cancel)) } },
        title = { Text(stringResource(R.string.library_shelf_delete_title)) },
        text = { Text(stringResource(R.string.library_shelf_delete_confirm, category)) },
    )
}

@Composable
private fun NameField(name: String, problem: CategoryNameProblem?, onChange: (String) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    val shownError = problem.takeIf { name.isNotEmpty() }

    OutlinedTextField(
        value = name,
        onValueChange = onChange,
        modifier = Modifier.focusRequester(focusRequester),
        label = { Text(stringResource(R.string.library_shelf_name_label)) },
        supportingText = {
            Text(when (shownError) {
                CategoryNameProblem.Taken -> stringResource(R.string.library_shelf_name_taken_error)
                CategoryNameProblem.TooLong -> pluralStringResource(R.plurals.library_shelf_name_too_long,
                    MAX_CATEGORY_NAME_LENGTH, MAX_CATEGORY_NAME_LENGTH)
                CategoryNameProblem.Required, null -> stringResource(R.string.library_shelf_required)
            })
        },
        isError = shownError != null,
        singleLine = true,
    )

    SideEffect(Unit) { focusRequester.requestFocus() }
}
