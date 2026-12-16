package com.novelrealm.mobile.core.data.chapteractivity

import com.novelrealm.mobile.core.data.anchor.AnchorRepository
import com.novelrealm.mobile.core.data.anchor.StoredAnchor
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.network.dataOrNull

/**
 * What other readers left on the chapter being read, by the server's id of the chapter, which `chapter_link` gives
 * once the link lane reported it: the marks under its paragraphs, placed by the hashes of its paragraphs, the passage a
 * notification or a comment opens it on. The text never waits for any of it: each arrives on the text already shown.
 */
class ChapterActivityRepository(
    private val passages: PassageRepository,
    private val anchors: AnchorRepository,
) {

    /** Fetches the marks of the chapter [serverChapterId] into the memory the text panel draws them from. */
    suspend fun fetchMarks(serverChapterId: Long) {
        passages.activities.prefetch(serverChapterId)
    }

    /**
     * Where the passage comment [annotationId] the chapter opens on was written. Null when the server does not say, as
     * for a spoiler the member keeps hidden: the index of the route serves then.
     */
    suspend fun anchorOf(annotationId: Long): StoredAnchor? =
        anchors.annotation(annotationId).dataOrNull()?.let(StoredAnchor::of)

    /**
     * The hashes of the paragraphs of [content], the text of the chapter [serverChapterId], which its marks are placed
     * by, and where the passage [target] lands. Those of a chapter prepared ahead are in memory already.
     */
    suspend fun place(serverChapterId: Long, content: String, target: StoredAnchor?): PlacedChapter {
        val placed = anchors.anchorsOf(serverChapterId, content)

        return PlacedChapter(placed, target?.let(placed::land))
    }
}
