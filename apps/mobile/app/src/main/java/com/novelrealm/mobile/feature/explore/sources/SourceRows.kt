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
// (SourceHeader, SourceItem, SourcePinButton) and components/BaseSourceItem.kt.
// Modified for Novel Realm: the rows of the Nr* kit, with the initial of the source where Mihon draws the icon of
// its extension, and the name of its language under its own, as BaseSourceItem's content.
package com.novelrealm.mobile.feature.explore.sources

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.source.sources.SourceEntry
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.ui.avatar.SourceIcon
import com.novelrealm.mobile.feature.explore.languages.sourceLanguageName

@Composable
internal fun SourceHeader(language: String, modifier: Modifier = Modifier) {
    NrText(NrTextRole.Section, sourceLanguageName(language),
        modifier.padding(horizontal = NrSpace.lg, vertical = NrSpace.sm))
}

/** What a row of a source does: open its popular or latest novels, its options, and its pin. */
internal data class SourceRowActions(
    val open: (latest: Boolean) -> Unit,
    val options: () -> Unit,
    val togglePin: () -> Unit,
)

@Composable
internal fun SourceRow(source: SourceEntry, actions: SourceRowActions, modifier: Modifier = Modifier) {
    val language = source.lang.takeIf { it.isNotEmpty() }?.let { sourceLanguageName(it) }

    NrListRow(NrRowSpec(source.name, supporting = language, onClick = { actions.open(false) },
        onLongClick = actions.options), modifier, leading = { SourceIcon(source.name, source.icon) }) {
        if (source.supportsLatest) {
            NrButton(NrButtonSpec(stringResource(R.string.explore_listing_latest_label), NrButtonKind.Text),
                { actions.open(true) })
        }

        SourcePinButton(source.pinned, actions.togglePin)
    }
}

@Composable
private fun SourcePinButton(pinned: Boolean, onClick: () -> Unit) {
    val description =
        stringResource(if (pinned) R.string.explore_unpin_description else R.string.explore_pin_description)

    NrIconButton(NrIconButtonSpec(description, if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
        checked = pinned), onClick)
}
