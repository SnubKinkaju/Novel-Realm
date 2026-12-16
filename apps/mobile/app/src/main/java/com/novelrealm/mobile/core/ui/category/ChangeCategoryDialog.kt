// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/category/components/
// CategoryDialogs.kt (ChangeCategoryDialog).
// Modified for Novel Realm: the categories as values the screen gives, its callbacks in one ChangeCategoryActions,
// and the rows of the design kit.
package com.novelrealm.mobile.core.ui.category

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.choice.NrCheckRow
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceRow
import com.novelrealm.mobile.core.preference.checkbox.CheckboxChoice
import com.novelrealm.mobile.core.preference.checkbox.asToggleableState

/**
 * Mihon's dialog that moves a novel, or several, between categories: each row checked, unchecked or, for several
 * novels in different categories, left as it is; with no category yet, an invitation to create one.
 */
@Composable
fun ChangeCategoryDialog(initialSelection: List<CheckboxChoice<CategoryOption>>, actions: ChangeCategoryActions,
    modifier: Modifier = Modifier) {
    val editCategories = {
        actions.onDismissRequest()
        actions.onEditCategories()
    }

    if (initialSelection.isEmpty()) {
        AlertDialog(onDismissRequest = actions.onDismissRequest, modifier = modifier,
            confirmButton = { TextButton(editCategories) { Text(stringResource(R.string.ui_category_edit_label)) } },
            title = { Text(stringResource(R.string.ui_shelf_choice_title)) },
            text = { Text(stringResource(R.string.ui_shelf_choice_empty)) })

        return
    }

    var selection by remember(initialSelection) { mutableStateOf(initialSelection) }

    AlertDialog(onDismissRequest = actions.onDismissRequest, modifier = modifier,
        confirmButton = {
            Row(Modifier.fillMaxWidth()) {
                TextButton(editCategories) { Text(stringResource(R.string.common_edit)) }

                Spacer(Modifier.weight(1f))

                TextButton(actions.onDismissRequest) { Text(stringResource(R.string.common_cancel)) }
                TextButton({
                    actions.onDismissRequest()
                    actions.onConfirm(selection.included(), selection.excluded())
                }) { Text(stringResource(R.string.ui_shelf_confirm_label)) }
            }
        },
        title = { Text(stringResource(R.string.ui_shelf_choice_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                selection.forEachIndexed { index, choice ->
                    NrCheckRow(NrChoiceRow(choice.value.name), choice.toggleableState(), onToggle = {
                        selection = selection.toMutableList().also { it[index] = choice.next() }
                    })
                }
            }
        })
}

/** A category as the dialog shows it. */
data class CategoryOption(val id: Long, val name: String)

/** What the dialog does: closed, the screen of the categories opened, the categories [onConfirm] gives applied. */
data class ChangeCategoryActions(
    val onDismissRequest: () -> Unit,
    val onEditCategories: () -> Unit,
    /** The ids of the categories to add the novels to, then of those to take them out of. */
    val onConfirm: (include: List<Long>, exclude: List<Long>) -> Unit,
)

private fun CheckboxChoice<CategoryOption>.toggleableState(): ToggleableState = when (this) {
    is CheckboxChoice.TriState -> asToggleableState()
    is CheckboxChoice.State.Checked -> ToggleableState.On
    is CheckboxChoice.State.None -> ToggleableState.Off
}

private fun List<CheckboxChoice<CategoryOption>>.included(): List<Long> =
    filter { it is CheckboxChoice.State.Checked || it is CheckboxChoice.TriState.Include }.map { it.value.id }

private fun List<CheckboxChoice<CategoryOption>>.excluded(): List<Long> =
    filter { it is CheckboxChoice.State.None || it is CheckboxChoice.TriState.None }.map { it.value.id }
