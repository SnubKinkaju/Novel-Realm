// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/browse/SourcesScreen.kt
// (SourceOptionsDialog).
// Modified for Novel Realm: every source can be hidden, there being no local source. The title is Mihon's visualName,
// the name alone for a source without a language.
package com.novelrealm.mobile.feature.explore.sources

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.source.sources.SourceEntry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

@Composable
internal fun SourceOptionsDialog(source: SourceEntry, onAction: (SourcesAction) -> Unit,
    modifier: Modifier = Modifier) {
    val close = { onAction(SourcesAction.CloseOptions) }
    val title = if (source.lang.isEmpty()) source.name else "${source.name} (${source.lang.uppercase()})"

    AlertDialog(onDismissRequest = close, confirmButton = {}, modifier = modifier,
        title = { NrText(NrTextRole.Title, title) },
        text = {
            Column {
                OptionText(stringResource(if (source.pinned) R.string.explore_unpin_description
                    else R.string.explore_pin_description)) {
                    onAction(SourcesAction.TogglePin(source.id))
                    close()
                }

                OptionText(stringResource(R.string.explore_hide_source_label)) {
                    onAction(SourcesAction.Hide(source.id))
                }
            }
        })
}

@Composable
private fun OptionText(label: String, onClick: () -> Unit) {
    NrText(NrTextRole.Body, label, Modifier.clickable(onClick = onClick).fillMaxWidth().padding(vertical = NrSpace.lg))
}
