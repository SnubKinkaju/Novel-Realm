package com.novelrealm.mobile.core.data.library.cover

import com.novelrealm.client.model.LibraryNovelEditionResponse
import com.novelrealm.mobile.core.data.source.browse.coverHeaders
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * The headers each cover of the library is asked with, as Mihon's covers are asked through the source of their manga:
 * those of the source of the site the server's sheet names for the novel's edition, when the member added its
 * extension, from [editions], the editions the library reads its novels in, and [addedSource], the source of a site by
 * its key. A novel without such a source has none, and its cover goes out as any image.
 */
class LibraryCoverHeaders(
    private val editions: suspend () -> ApiResult<List<LibraryNovelEditionResponse>>,
    private val addedSource: suspend (siteKey: String) -> CatalogueSource?,
    private val ioDispatcher: CoroutineDispatcher,
) {

    /** The headers of the cover of each novel of the library that has a source, by the id of the novel. */
    suspend fun byNovel(): Map<Long, Map<String, String>> = withContext(ioDispatcher) {
        val listed = editions().dataOrNull().orEmpty()
        val bySite = listed.map { it.edition.source }.distinct()
            .associateWith { addedSource(it)?.coverHeaders().orEmpty() }

        listed.mapNotNull { entry ->
            bySite[entry.edition.source]?.takeIf { it.isNotEmpty() }?.let { entry.novel.id to it }
        }.toMap()
    }
}
