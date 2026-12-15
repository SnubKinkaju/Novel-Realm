// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/extension/details/
// ExtensionDetailsViewModel.kt (State and the order of the sources) and
// app/src/main/java/eu/kanade/domain/extension/interactor/GetExtensionSources.kt (labelAsName).
// Modified for Novel Realm: one state with flags rather than Mihon's three, an extension being added rather than
// installed, and no incognito mode.
package com.novelrealm.mobile.feature.explore.extensiondetails

import com.novelrealm.mobile.core.data.source.extensions.ExtensionItem
import com.novelrealm.mobile.core.data.source.sources.ExtensionSource
import com.novelrealm.mobile.core.data.source.sources.SourceLanguages
import com.novelrealm.mobile.core.designsystem.notice.NrNotice

/**
 * The details of an extension: [removed] is Mihon's uninstalled state, once the member removed it, which closes the
 * screen; [labelAsName] names each source by its name rather than by its language, when the site gives several
 * sources of different names.
 */
data class ExtensionDetailsUiState(
    val isLoading: Boolean = true,
    val removed: Boolean = false,
    val extension: ExtensionItem? = null,
    val sources: List<ExtensionSource> = emptyList(),
    val labelAsName: Boolean = false,
    val notices: List<NrNotice> = emptyList(),
)

/**
 * The state of the extension [extension] given whether the member still has it [added]: an added extension the index
 * has not been read for yet is still loading, and its sources come enabled first, then by their label.
 */
internal fun detailsState(added: Boolean, extension: ExtensionItem?, sources: List<ExtensionSource>):
    ExtensionDetailsUiState {
    val labelAsName = sources.size > 1 && sources.map { it.source.name }.distinct().size > 1
    val sorted = sources.sortedWith(compareBy({ !it.enabled }, { source ->
        if (labelAsName) source.source.name.lowercase() else SourceLanguages.displayName(source.source.lang).lowercase()
    }))

    return when {
        !added -> ExtensionDetailsUiState(isLoading = false, removed = true)
        extension == null -> ExtensionDetailsUiState()
        else -> ExtensionDetailsUiState(isLoading = false, extension = extension, sources = sorted,
            labelAsName = labelAsName)
    }
}
