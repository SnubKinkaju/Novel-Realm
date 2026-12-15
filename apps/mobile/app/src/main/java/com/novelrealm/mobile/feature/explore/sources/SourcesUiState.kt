// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/SourcesViewModel.kt
// (State, toSourceUiModels) and app/src/main/java/eu/kanade/presentation/browse/SourceUiModel.kt.
// Modified for Novel Realm: the groups built by a function the tests reach, apart from the ViewModel, and whether a
// source is added at all, which the empty list needs to say why it is empty.
package com.novelrealm.mobile.feature.explore.sources

import com.novelrealm.mobile.core.data.source.sources.SourceEntry
import com.novelrealm.mobile.core.data.source.sources.SourceLanguages
import java.util.TreeMap

data class SourcesUiState(
    val items: List<SourceListItem> = emptyList(),
    val isLoading: Boolean = true,
    /** The source whose dialog is open. */
    val options: SourceEntry? = null,
    /** Whether the added extensions give any source, even one the languages or the hidden sources leave out. */
    val anyAdded: Boolean = false,
) {
    val isEmpty: Boolean get() = items.isEmpty()
}

/** A row of the list of sources: the header of a group, or a source. */
sealed interface SourceListItem {

    /** [language] is a language code, or [SourceLanguages.LAST_USED] or [SourceLanguages.PINNED]. */
    data class Header(val language: String) : SourceListItem

    data class Item(val source: SourceEntry) : SourceListItem
}

/** The source used last, then the pinned ones, then the others by language, those without one at the end. */
private val groupOrder = Comparator<String> { first, second ->
    when {
        first == SourceLanguages.LAST_USED && second != SourceLanguages.LAST_USED -> -1
        second == SourceLanguages.LAST_USED && first != SourceLanguages.LAST_USED -> 1
        first == SourceLanguages.PINNED && second != SourceLanguages.PINNED -> -1
        second == SourceLanguages.PINNED && first != SourceLanguages.PINNED -> 1
        first == "" && second != "" -> 1
        second == "" && first != "" -> -1
        else -> first.compareTo(second)
    }
}

internal fun sourceItems(sources: List<SourceEntry>): List<SourceListItem> {
    val groups = sources.groupByTo(TreeMap<String, MutableList<SourceEntry>>(groupOrder)) {
        when {
            it.usedLast -> SourceLanguages.LAST_USED
            it.pinned -> SourceLanguages.PINNED
            else -> it.lang
        }
    }

    return groups.flatMap { (language, members) ->
        listOf(SourceListItem.Header(language)) + members.map { SourceListItem.Item(it) }
    }
}
