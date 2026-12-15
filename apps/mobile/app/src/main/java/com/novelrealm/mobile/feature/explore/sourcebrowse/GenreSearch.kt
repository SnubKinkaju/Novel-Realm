// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/browse/
// BrowseSourceViewModel.kt (searchGenre).
// Modified for Novel Realm: the choice of the genre, apart from the ViewModel, so that the tests reach it.
package com.novelrealm.mobile.feature.explore.sourcebrowse

import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterList

/**
 * Includes [genre] in [filters], where a group of genres lists it or a selection offers it, as Mihon's genre search;
 * says whether one did. The first filter that names the genre, whatever its case, takes it.
 */
internal fun selectGenre(filters: FilterList, genre: String): Boolean = filters.any { filter ->
    when (filter) {
        is Filter.Group<*> -> filter.state.filterIsInstance<Filter<*>>().any { it.include(genre) }
        is Filter.Select<*> -> filter.choose(genre)
        else -> false
    }
}

private fun Filter<*>.include(genre: String): Boolean {
    if (!name.equals(genre, ignoreCase = true)) return false

    return when (this) {
        is Filter.TriState -> { state = Filter.TriState.STATE_INCLUDE; true }
        is Filter.CheckBox -> { state = true; true }
        else -> false
    }
}

private fun Filter.Select<*>.choose(genre: String): Boolean {
    val index = values.filterIsInstance<String>().indexOfFirst { it.equals(genre, ignoreCase = true) }

    if (index != -1) state = index

    return index != -1
}
