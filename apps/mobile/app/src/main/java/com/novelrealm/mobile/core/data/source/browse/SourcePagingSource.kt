// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, data/src/main/java/tachiyomi/data/source/SourcePagingSource.kt.
// Modified for Novel Realm: one paging source for the three listings, which pages the novels of the site as they are,
// with no local copy, on the dispatcher it is given.
package com.novelrealm.mobile.core.data.source.browse

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.catalogue.sourceResult
import com.novelrealm.mobile.core.data.source.http.uncachedUnlessKept
import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.online.HttpSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.Cache

private const val FIRST_PAGE = 1

/**
 * The pages of a [listing] of [source], from 1. A page the site lists again, as a popular list does while it moves,
 * keeps only the novels not shown yet; an empty first page is a [NoResultsException]. A page that failed or held
 * nothing leaves no answer in the cache of the site, so that Retry asks the site again.
 */
class SourcePagingSource(
    private val source: CatalogueSource,
    private val listing: SourceListing,
    private val ioDispatcher: CoroutineDispatcher,
) : PagingSource<Int, SNovel>() {

    private val seenNovels = hashSetOf<String>()

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, SNovel> {
        val page = params.key ?: FIRST_PAGE
        val result = sourceResult {
            withContext(ioDispatcher) {
                uncachedUnlessKept(source.siteCache(), { it.novels.isNotEmpty() }) { requestPage(page) }
            }.takeIf { it.novels.isNotEmpty() } ?: throw NoResultsException()
        }

        return result.fold(
            onSuccess = { novelsPage ->
                val novels = novelsPage.novels.filter { seenNovels.add(it.url) }

                LoadResult.Page(novels, prevKey = null, nextKey = if (novelsPage.hasNextPage) page + 1 else null)
            },
            onFailure = { LoadResult.Error(it) },
        )
    }

    override fun getRefreshKey(state: PagingState<Int, SNovel>): Int? = state.anchorPosition?.let { position ->
        val anchorPage = state.closestPageToPosition(position)

        anchorPage?.prevKey ?: anchorPage?.nextKey
    }

    private suspend fun requestPage(page: Int): NovelsPage = when (listing) {
        SourceListing.Popular -> source.getPopularNovel(page)
        SourceListing.Latest -> source.getLatestUpdates(page)
        is SourceListing.Search -> source.getSearchNovel(page, listing.query, listing.filters)
    }
}

/** The cache of the client [this] source reads its site with, which every client of the sites shares. */
fun CatalogueSource.siteCache(): Cache? = (this as? HttpSource)?.client?.cache

/** A listing whose first page holds nothing. */
class NoResultsException : Exception("The source found no novel")
