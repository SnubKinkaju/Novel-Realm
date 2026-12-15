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
// BrowseSourceViewModel.kt (State).
// Modified for Novel Realm: the pages of the listing are part of the state, which the screen collects.
package com.novelrealm.mobile.feature.explore.sourcebrowse

import androidx.paging.PagingData
import com.novelrealm.mobile.core.data.source.browse.SourceListing
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.feature.explore.novelgrid.BrowseLayout
import com.novelrealm.mobile.feature.explore.novelgrid.GridColumns
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

data class BrowseSourceUiState(
    val sourceId: Long,
    val source: BrowsedSource? = null,
    /** No added extension gives the source any more. */
    val missing: Boolean = false,
    val listing: SourceListing = SourceListing.Popular,
    val filters: FilterList = FilterList(),
    val toolbarQuery: String? = null,
    val novels: Flow<PagingData<SNovel>> = emptyFlow(),
    val filtersShown: Boolean = false,
    val layout: BrowseLayout = BrowseLayout.Compact,
    val columns: GridColumns = GridColumns(),
) {
    val searching: Boolean get() = listing is SourceListing.Search
}

/** What the screen shows of the source it browses, and the headers its covers are asked with. */
data class BrowsedSource(val name: String, val supportsLatest: Boolean, val homeUrl: String?,
    val coverHeaders: Map<String, String> = emptyMap())
