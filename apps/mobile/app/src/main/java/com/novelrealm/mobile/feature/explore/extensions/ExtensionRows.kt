// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/browse/ExtensionsScreen.kt
// (ExtensionHeader, ExtensionItem, ExtensionItemMetadata and ExtensionItemActions).
// Modified for Novel Realm: the rows of the Nr* kit; a site is added with Mihon's install button, an added one opens
// its details with Mihon's settings button, or with its info button when this build cannot read it or it left the
// index; the metadata says why a site is unavailable or orphaned; a long press adds a site or removes an added one, as
// Mihon's installs or uninstalls an extension.
package com.novelrealm.mobile.feature.explore.extensions

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.source.extensions.ExtensionItem
import com.novelrealm.mobile.core.data.source.index.UnavailableExtension
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.ui.avatar.SourceIcon
import com.novelrealm.mobile.core.ui.avatar.SourceIconSize
import com.novelrealm.mobile.feature.explore.languages.sourceLanguageName

private const val METADATA_SEPARATOR = " • "

@Composable
internal fun ExtensionHeader(text: String, modifier: Modifier = Modifier) {
    NrText(NrTextRole.Section, text, modifier.padding(horizontal = NrSpace.lg, vertical = NrSpace.sm))
}

/** What a row of a site does: add it, open its details, open its site, and remove it. */
internal data class ExtensionRowActions(
    val add: () -> Unit,
    val openDetails: () -> Unit,
    val openSite: (String) -> Unit,
    val remove: () -> Unit,
)

/**
 * Mihon's `ExtensionItem`: a tap on an added site opens its details, as its settings button does, and a tap on another
 * site adds it, as its install button does. A long press removes an added site and adds another, as Mihon's long press
 * uninstalls or installs an extension.
 */
@Composable
internal fun ExtensionRow(item: ExtensionListItem.Item, actions: ExtensionRowActions, modifier: Modifier = Modifier) {
    val extension = item.extension
    val metadata = extensionMetadata(extension, showLanguage = item.added)
    val onClick = when {
        item.added -> actions.openDetails
        item.canAdd -> actions.add
        else -> null
    }

    val onLongClick = if (item.added) actions.remove else onClick

    NrListRow(NrRowSpec(extension.name, supporting = metadata.takeIf { it.isNotEmpty() }, onClick = onClick,
        onLongClick = onLongClick, subdued = extension.unavailable != null || extension.obsolete,
        minHeight = SourceIconSize.row), modifier,
        leading = {
            SourceIcon(extension.name, extension.icon)
        }) {
        item.buttons.forEach { button -> ExtensionButton(button, item, actions) }
    }
}

@Composable
private fun ExtensionButton(button: ExtensionButton, item: ExtensionListItem.Item, actions: ExtensionRowActions) {
    when (button) {
        ExtensionButton.Settings -> NrIconButton(NrIconButtonSpec(
            stringResource(R.string.explore_extension_settings_description), Icons.Rounded.Settings),
            actions.openDetails)
        ExtensionButton.Info -> NrIconButton(NrIconButtonSpec(
            stringResource(R.string.explore_extension_details_description), Icons.Rounded.Info), actions.openDetails)
        ExtensionButton.WebView -> item.extension.baseUrl?.let { url ->
            NrIconButton(NrIconButtonSpec(stringResource(R.string.explore_open_webview_label), Icons.Outlined.Public),
                { actions.openSite(url) })
        }
        ExtensionButton.Add -> NrIconButton(NrIconButtonSpec(stringResource(R.string.explore_extension_add_label),
            Icons.Rounded.Download, state = if (item.canAdd) NrButtonStatus.Ready else NrButtonStatus.Disabled),
            actions.add)
    }
}

/**
 * Plain text for what a site is, in the order of Mihon's metadata line: the name of its language where no header gives
 * it and its version, then why it is unavailable or whether it left the index, then 18+.
 */
@Composable
private fun extensionMetadata(extension: ExtensionItem, showLanguage: Boolean): String = listOfNotNull(
    extension.language.takeIf { showLanguage && it.isNotEmpty() }?.let { sourceLanguageName(it) },
    extension.version?.let { stringResource(R.string.explore_extension_version_value, it) },
    extension.unavailable?.let { stringResource(it.label()) },
    stringResource(R.string.explore_extension_obsolete_label).takeIf { extension.obsolete },
    stringResource(R.string.explore_extension_adult_label).takeIf { extension.adult },
).joinToString(METADATA_SEPARATOR)

private fun UnavailableExtension.Reason.label(): Int = when (this) {
    UnavailableExtension.Reason.NEEDS_NEWER_APP -> R.string.explore_extension_needs_update_label
    UnavailableExtension.Reason.BROKEN -> R.string.explore_extension_broken_label
}
