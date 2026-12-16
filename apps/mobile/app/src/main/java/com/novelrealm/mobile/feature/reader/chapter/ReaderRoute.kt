package com.novelrealm.mobile.feature.reader.chapter

import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavKey
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.core.data.anchor.StoredAnchor
import com.novelrealm.mobile.core.data.chapteractivity.ChapterActivityRepository
import com.novelrealm.mobile.core.data.passage.CardSource
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.core.ui.opening.Opening
import com.novelrealm.mobile.core.ui.opening.TracedRoute
import kotlinx.serialization.Serializable

/** No comment to reach: the reader opens as it would from the novel. */
const val NO_COMMENT = -1L

/**
 * The reader on the chapter [chapterId] of the phone's database. [block] is the passage to reach and highlight, as a
 * quote or a passage comment asks; [commentId] the comment to show; [anchor] where the passage of [block] was written
 * (`StoredAnchor.encode`), which the reader places on its text rather than trusting [block].
 */
@Serializable
data class ReaderRoute(
    val chapterId: Long,
    val block: Int? = null,
    val commentId: Long? = null,
    val anchor: String? = null,
) : NavKey, TracedRoute {
    override val opening: Opening get() = Opening.Reader

    companion object {
        /** The chapter [chapterId] with the discussion under it open, at the comment [commentId] when there is one. */
        fun discussion(chapterId: Long, commentId: Long? = null) =
            ReaderRoute(chapterId, commentId = commentId ?: NO_COMMENT)
    }
}

/** Where the passage the route opens [chapterId] on was written, when the route names one. */
internal suspend fun ReaderRoute.passageTarget(chapterId: Long, activity: ChapterActivityRepository): StoredAnchor? =
    when {
        chapterId != this.chapterId -> null
        anchor != null -> StoredAnchor.decode(anchor)
        block != null && commentId != null -> activity.anchorOf(commentId)
        else -> null
    }

data class ReaderNavigation(
    val onBack: () -> Unit,
    val onOpenUser: (Long) -> Unit = {},
    val onCreateCard: (CardSource) -> Unit = {},
    /** “Send in a message” for the chapter read: the root opens its sheet over the reader. */
    val onSendTo: (MessageShareResponse) -> Unit = {},
    /** The page of the chapter on its site, in the WebView. */
    val onOpenWebView: (String) -> Unit = {},
)

// The reader moves between chapters without changing its route, and the navigation restores only the route after the
// death of the process: the reader keeps the chapter it shows under a key of its own, apart from the route's names.
private const val READING_CHAPTER_KEY = "readingChapterId"

/** The chapter the reader showed last, or the route's before it showed any. */
internal fun SavedStateHandle.readingChapter(): Long =
    get<Long>(READING_CHAPTER_KEY) ?: toRoute<ReaderRoute>().chapterId

/** Keeps [chapterId] as the chapter being read. */
internal fun SavedStateHandle.showReading(chapterId: Long) {
    set(READING_CHAPTER_KEY, chapterId)
}
