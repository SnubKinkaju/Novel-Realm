// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/browse/components/
// GlobalSearchResultItems.kt and GlobalSearchCardRow.kt.
// Modified for Novel Realm: the covers, the texts and the progress of the Nr* kit, the message of a failed site in the
// words of the app, and the novels the server knows marked as in a browse, each cover reading its own place.
package com.novelrealm.mobile.feature.explore.globalsearch

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Error
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.sheetreport.SourcePage
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.grid.GridSelection
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.placeholder.NrProgress
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.siteerror.siteErrorText
import com.novelrealm.mobile.feature.explore.languages.sourceLanguageName
import com.novelrealm.mobile.feature.explore.novelgrid.BrowseLayout
import com.novelrealm.mobile.feature.explore.novelgrid.SourceCover
import com.novelrealm.mobile.feature.explore.novelgrid.SourceCoverLook
import com.novelrealm.mobile.feature.explore.novelgrid.lookUp
import com.novelrealm.mobile.feature.explore.shelving.BrowseMembership
import com.novelrealm.mobile.feature.explore.shelving.rememberCover

private val CARD_WIDTH = 96.dp

/**
 * Where a result leads: the browse of its source on the same search, unless [openSource] is null, a novel, and the
 * novels' place in the library. The same for every source, so that a source that answers redraws its own row only.
 */
@Immutable
internal data class ResultLinks(
    val openSource: ((sourceId: Long) -> Unit)?,
    val openNovel: (sourceId: Long, novel: SNovel, knownId: Long?) -> Unit,
    val membership: BrowseMembership,
)

/** A source and what its search found; its header opens the browse of the source on the same search, if it can. */
@Composable
internal fun GlobalSearchResultItem(search: SourceSearch, links: ResultLinks, modifier: Modifier = Modifier) {
    Column(modifier) {
        val header = Modifier.padding(start = NrSpace.lg, end = NrSpace.xs).fillMaxWidth()
        val openSource = links.openSource?.let { open -> { open(search.source.id) } }

        Row(openSource?.let { header.clickable(onClick = it) } ?: header,
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                NrText(NrTextRole.Section, search.source.name)
                NrText(NrTextRole.Secondary, sourceLanguageName(search.source.lang))
            }

            openSource?.let {
                NrIconButton(NrIconButtonSpec(search.source.name, Icons.AutoMirrored.Rounded.ArrowForward), it)
            }
        }

        when (val result = search.result) {
            SearchItemResult.Loading -> LoadingResult()
            is SearchItemResult.Success -> CardRow(search, result.novels, links)
            is SearchItemResult.Error -> ErrorResult(siteErrorText(result.error).resolve())
        }
    }
}

@Composable
private fun LoadingResult() {
    Box(Modifier.fillMaxWidth().padding(vertical = NrSpace.lg), contentAlignment = Alignment.Center) {
        NrProgress()
    }
}

@Composable
private fun ErrorResult(message: String) {
    Column(Modifier.padding(horizontal = NrSpace.lg, vertical = NrSpace.sm).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
        NrIcon(NrIconSpec(Icons.Rounded.Error))
        NrText(NrTextRole.Secondary, message)
    }
}

/** Mihon's row of the covers a source found, the server asked which it knows; a long press opens one too. */
@Composable
private fun CardRow(search: SourceSearch, novels: List<SNovel>, links: ResultLinks) {
    if (novels.isEmpty()) {
        NrText(NrTextRole.Secondary, stringResource(R.string.common_no_results_empty),
            Modifier.padding(horizontal = NrSpace.lg, vertical = NrSpace.sm))

        return
    }

    val sourceId = search.source.id
    val membership = links.membership

    SideEffect(novels) { membership.lookUp(sourceId, novels) }

    LazyRow(contentPadding = PaddingValues(NrSpace.sm), horizontalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
        items(novels, key = { it.url }) { novel ->
            val page = remember(sourceId, novel.url) { SourcePage(sourceId, novel.url) }
            val place by membership.rememberCover(page)
            val look = SourceCoverLook(BrowseLayout.Comfortable, place.known, place.inLibrary, search.coverHeaders)
            val open = { links.openNovel(sourceId, novel, place.known?.novelId) }

            SourceCover(novel, look, GridSelection(false, open, open, stringResource(R.string.common_open)),
                Modifier.width(CARD_WIDTH))
        }
    }
}
