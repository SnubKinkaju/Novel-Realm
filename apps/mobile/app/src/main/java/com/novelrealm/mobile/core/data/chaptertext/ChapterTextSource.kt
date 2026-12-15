package com.novelrealm.mobile.core.data.chaptertext

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.network.ApiResult

/**
 * Where the reader and the downloads read the text of a chapter. [chapter] is what the list of the server says of
 * chapter [chapterId], its edition and its address on the site; null when the list could not be read, which leaves
 * the server alone to ask.
 */
fun interface ChapterTextSource {

    suspend fun text(chapterId: Long, chapter: ChapterResponse?): ApiResult<ChapterText>

    /** The text the device keeps of the chapter, read without asking a site or the server; null when it keeps none. */
    suspend fun kept(chapterId: Long, chapter: ChapterResponse?): ChapterText? = null

    /** Keeps [text], read elsewhere, as one this source read, without waiting for it to be written. */
    fun keep(text: ChapterText) = Unit
}
