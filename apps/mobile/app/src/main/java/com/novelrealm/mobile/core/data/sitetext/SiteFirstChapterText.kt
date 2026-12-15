package com.novelrealm.mobile.core.data.sitetext

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.chaptercache.ChapterCache
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.chaptertext.ChapterTextSource
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isConnectionFailure

/**
 * The text of a chapter as the reader and the downloads read it: kept in the [cache] for a day, or else read from the
 * site of its edition when this build has a source for it, as Mihon reads. The text of the [server] stays the
 * fallback while it has one: it answers when the site has no source or fails. When both fail, the reader learns why
 * the site did, unless the network was gone. [log] tells where each text came from. A text read is returned at once,
 * and written to the cache behind it, as Mihon writes the pages it read.
 */
class SiteFirstChapterText(
    private val sites: SiteChapterText,
    private val server: ChapterTextSource,
    private val cache: ChapterCache,
    private val log: (String) -> Unit,
) : ChapterTextSource {

    override suspend fun kept(chapterId: Long, chapter: ChapterResponse?): ChapterText? = cache.getText(chapterId)

    override fun keep(text: ChapterText) {
        if (text.content.isNotBlank()) cache.keepText(text)
    }

    override suspend fun text(chapterId: Long, chapter: ChapterResponse?): ApiResult<ChapterText> {
        val kept = kept(chapterId, chapter)

        if (kept != null) {
            log("Chapter $chapterId read from the chapter cache")

            return ApiResult.Success(kept)
        }

        val result = if (chapter == null) fromServer(chapterId, null, "no list names its edition")
        else read(chapterId, chapter)

        if (result is ApiResult.Success) keep(result.data)

        return result
    }

    private suspend fun read(chapterId: Long, chapter: ChapterResponse): ApiResult<ChapterText> {
        val site = sites.siteOf(chapter) ?: return fromServer(chapterId, chapter, "no source reads its edition")

        return when (val fromSite = sites.text(site, chapter)) {
            is ApiResult.Success -> fromSite.also { log("Chapter $chapterId read from ${site.source.name}") }
            is ApiResult.Error -> fallBack(chapterId, chapter, site, fromSite)
        }
    }

    private suspend fun fromServer(chapterId: Long, chapter: ChapterResponse?, why: String): ApiResult<ChapterText> {
        log("Chapter $chapterId read from the server: $why")

        return server.text(chapterId, chapter)
    }

    private suspend fun fallBack(
        chapterId: Long,
        chapter: ChapterResponse,
        site: SiteEdition,
        failure: ApiResult.Error,
    ): ApiResult<ChapterText> {
        val fromServer = server.text(chapterId, chapter)
        val served = fromServer is ApiResult.Success && fromServer.data.content.isNotBlank()
        val outcome = if (served) "read from the server" else "the server has no text for it either"

        log("Chapter $chapterId: ${site.source.name} failed (${failure.message}), $outcome")

        return when {
            served -> fromServer
            failure.isConnectionFailure && fromServer is ApiResult.Error -> fromServer
            else -> failure
        }
    }
}
