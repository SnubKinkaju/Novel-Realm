// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.preferencedialog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preference.TextPreferenceWidget
import com.novelrealm.mobile.core.designsystem.settingsitem.FilterChoice
import com.novelrealm.mobile.core.designsystem.settingsitem.TriStateItem

/** The keys of a list a tri-state dialog includes and excludes; a key in neither is left out of both. */
data class TriStateSelection(val included: Set<String> = emptySet(), val excluded: Set<String> = emptySet()) {

    fun choiceOf(key: String): FilterChoice = when (key) {
        in included -> FilterChoice.Include
        in excluded -> FilterChoice.Exclude
        else -> FilterChoice.Any
    }

    fun with(key: String, choice: FilterChoice): TriStateSelection = TriStateSelection(
        included = if (choice == FilterChoice.Include) included + key else included - key,
        excluded = if (choice == FilterChoice.Exclude) excluded + key else excluded - key,
    )
}

/** The [entries] of a tri-state dialog by key, what they hold, and the [details] it says above them. */
data class TriStateList(val entries: Map<String, String>, val selection: TriStateSelection, val details: String?)

/**
 * A row that opens Mihon's TriStateListDialog: each entry goes from left alone to included, to excluded, and back. The
 * choice applies on OK only.
 */
@Composable
internal fun TriStateListPreferenceWidget(title: String, list: TriStateList, onChange: (TriStateSelection) -> Unit,
    options: PreferenceOptions = PreferenceOptions()) {
    var draft by rememberSaveable { mutableStateOf<Pair<List<String>, List<String>>?>(null) }

    TextPreferenceWidget(title, options = options, onPreferenceClick = {
        draft = list.selection.included.toList() to list.selection.excluded.toList()
    })

    draft?.let { (included, excluded) ->
        val selection = TriStateSelection(included.toSet(), excluded.toSet())

        AlertDialog(onDismissRequest = { draft = null }, title = { Text(title) }, text = {
            Column {
                list.details?.let { Text(it, Modifier.padding(bottom = 8.dp)) }
                LazyColumn {
                    list.entries.forEach { (key, label) ->
                        item(key) {
                            TriStateItem(label, selection.choiceOf(key), { choice ->
                                val next = selection.with(key, choice)

                                draft = next.included.toList() to next.excluded.toList()
                            })
                        }
                    }
                }
            }
        }, dismissButton = { TextButton({ draft = null }) { Text(stringResource(R.string.common_cancel)) } },
            confirmButton = {
                TextButton({
                    draft = null
                    onChange(selection)
                }) { Text(stringResource(R.string.common_apply)) }
            })
    }
}
