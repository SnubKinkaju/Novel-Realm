package com.novelrealm.mobile.core.data.anchor

import com.novelrealm.client.api.AnnotationAnchorApi
import com.novelrealm.client.model.AnnotationAnchorResponse
import com.novelrealm.mobile.core.data.catalog.RecentEntries
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** As many chapters as the reader keeps in memory: the current one, the next one fetched ahead, the one just left. */
private const val REMEMBERED_CHAPTERS = 3

/**
 * The anchors of the chapters the reader holds, hashed from their text on [worker] once per text, and the anchor a
 * comment, a reaction or a quote was written with, which the server keeps for the reader to place on its own text.
 */
class AnchorRepository(
    private val annotationAnchorApi: AnnotationAnchorApi,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
) {

    private val chapters = RecentEntries<Long, HashedText>(REMEMBERED_CHAPTERS)

    /**
     * The anchors of [content], the text of [chapterId]: those in memory for this very text answer without suspending,
     * so that a chapter prepared ahead still opens in the frame of the tap.
     */
    suspend fun anchorsOf(chapterId: Long, content: String): ChapterAnchors =
        chapters[chapterId]?.takeIf { it.content == content }?.anchors
            ?: withContext(worker) { ChapterAnchors(content) }.also { chapters.put(chapterId, HashedText(content, it)) }

    /** The anchors of the chapter as last hashed, or null when it was not. */
    fun cached(chapterId: Long): ChapterAnchors? = chapters[chapterId]?.anchors

    /**
     * The anchor of the annotation [annotationId] as the server keeps it. A comment whose passage lies past the
     * member's reading answers `ANNOTATION_SPOILER_HIDDEN` unless [reveal] says the member chose to see it.
     */
    suspend fun annotation(annotationId: Long, reveal: Boolean = false): ApiResult<AnnotationAnchorResponse> =
        safeApiCall { annotationAnchorApi.anchor(annotationId, reveal) }

    private class HashedText(val content: String, val anchors: ChapterAnchors)
}
