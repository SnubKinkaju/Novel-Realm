package com.novelrealm.mobile.core.data.sitetext

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.EditionResponse
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.chaptertext.SiteFailure
import com.novelrealm.mobile.core.data.chaptertext.chapterText
import com.novelrealm.mobile.core.data.chaptertext.siteError
import com.novelrealm.mobile.core.data.chaptertext.toSiteError
import com.novelrealm.mobile.core.data.source.catalogue.Source
import com.novelrealm.mobile.core.data.source.catalogue.sourceResult
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.online.HttpSource
import com.novelrealm.mobile.core.network.ApiResult
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Where [SiteChapterText] finds the editions of a novel, and the source of a site by the key of its file. */
class SiteLookup(
    val editions: suspend (novelId: Long) -> List<EditionResponse>,
    val source: suspend (siteKey: String) -> Source?,
)

/**
 * The text of a chapter read from the site of its edition by the source the engine builds for that site, as Mihon
 * reads a chapter: at its address on the site, or, for a chapter the server knows by its number alone, at the address
 * of the chapter of that number in the list of the site. A source is called on [ioDispatcher], as its calls block.
 */
class SiteChapterText(
    private val lookup: SiteLookup,
    private val lists: SiteChapterLists,
    private val ioDispatcher: CoroutineDispatcher,
) {

    /** The edition of [chapter] on its site, or null when this build has no source for that site. */
    suspend fun siteOf(chapter: ChapterResponse): SiteEdition? {
        val edition = lookup.editions(chapter.novelId).firstOrNull { it.id == chapter.editionId } ?: return null

        return lookup.source(edition.source)?.let { SiteEdition(edition.id, it, SNovel(edition.address, title = "")) }
    }

    /**
     * The text of [chapter] on [site]: the site's text as is, which the anchors of the comments hash. A source parses
     * pages it does not control, so whatever it throws fails the chapter, as Mihon catches around its sources: a
     * failure of the network as what the site did, anything else as a page the source could not read, which the next
     * version of its file follows.
     */
    suspend fun text(site: SiteEdition, chapter: ChapterResponse): ApiResult<ChapterText> = withContext(ioDispatcher) {
        var page: String? = null
        val read = sourceResult {
            val listed = chapter.address?.let { SChapter(it, chapter.title) }
                ?: lists.find(site, chapter.chapterNumber)

            page = listed?.let { (site.source as? HttpSource)?.getChapterUrl(it) }
            listed?.let { site.source.getChapterText(it) }
        }

        read.fold(
            onSuccess = { text ->
                text?.let { ApiResult.Success(chapterText(chapter, it)) } ?: siteError(SiteFailure.NOT_FOUND, null)
            },
            onFailure = { it.toSiteFailure(page) },
        )
    }
}

private fun Throwable.toSiteFailure(page: String?): ApiResult.Error =
    (this as? IOException)?.toSiteError(page) ?: siteError(SiteFailure.DOWN, page, message)
