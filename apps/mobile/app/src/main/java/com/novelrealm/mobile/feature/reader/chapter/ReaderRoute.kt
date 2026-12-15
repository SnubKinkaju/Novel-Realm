package com.novelrealm.mobile.feature.reader.chapter

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavKey
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.core.data.anchor.StoredAnchor
import com.novelrealm.mobile.core.data.chapteractivity.ChapterActivityRepository
import com.novelrealm.mobile.core.data.passage.CardSource
import com.novelrealm.mobile.core.ui.opening.Opening
import com.novelrealm.mobile.core.ui.opening.TracedRoute
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerPanel
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState
import com.novelrealm.mobile.feature.reader.passage.text.NO_BLOCK
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.serialization.Serializable

/** No comment to reach: the reader opens as it would from the novel. */
const val NO_COMMENT = -1L

@Serializable
data class ReaderRoute(
    val novelId: Long,
    val chapterId: Long,
    /** The block to reach and highlight on opening, as a quote or a passage comment notification asks. */
    val block: Int = NO_BLOCK,
    val openComments: Boolean = false,
    val fromTop: Boolean = false,
    /**
     * The comment to show, highlighted, as a comment of a profile asks: in the thread of [block], or in the discussion
     * under the chapter with [openComments].
     */
    val commentId: Long = NO_COMMENT,
    /**
     * Where the passage of [block] was written, as a shared quote carries it (`StoredAnchor.encode`): the reader places
     * it on its text rather than trusting [block], which the text may have moved since.
     */
    val anchor: String? = null,
) : NavKey, TracedRoute {
    override val opening: Opening get() = Opening.Reader

    /** Whether [chapterId] is only looked at for one of its comments: opening it for that is not reading it. */
    fun visitsComment(chapterId: Long): Boolean = commentId != NO_COMMENT && chapterId == this.chapterId

    /** The route once the reader showed another chapter: a return to [chapterId] opens it as any neighbour. */
    fun withoutTarget(): ReaderRoute = ReaderRoute(novelId, chapterId)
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

@NonRestartableComposable
@Composable
internal fun BoxScope.MessageGifPickerScreen(visible: Boolean, pick: (GifResponse) -> Unit, close: () -> Unit) {
    GifPickerPanel(visible, pick, close)
}

/** The route as the navigation stores it, its arguments named after its properties. */
internal fun SavedStateHandle.readerRoute(): ReaderRoute = ReaderRoute(
    novelId = get<Long>(ReaderRoute::novelId.name) ?: 0L,
    chapterId = get<Long>(ReaderRoute::chapterId.name) ?: 0L,
    block = get<Int>(ReaderRoute::block.name) ?: NO_BLOCK,
    fromTop = get<Boolean>(ReaderRoute::fromTop.name) ?: false,
    openComments = get<Boolean>(ReaderRoute::openComments.name) ?: false,
    commentId = get<Long>(ReaderRoute::commentId.name) ?: NO_COMMENT,
    anchor = get<String>(ReaderRoute::anchor.name),
)

/**
 * Starts fetching where the passage the route opens [chapterId] on was written: as the shared quote of the route
 * carries it, or as the server keeps the passage comment to show. Null when the route names no passage of [chapterId],
 * or names it by its index only.
 */
internal fun ReaderRoute.passageAnchor(
    chapterId: Long,
    activity: ChapterActivityRepository,
    scope: CoroutineScope,
): Deferred<StoredAnchor?>? = when {
    chapterId != this.chapterId -> null
    anchor != null -> CompletableDeferred(StoredAnchor.decode(anchor))
    block >= 0 && commentId != NO_COMMENT -> activity.requestAnchor(commentId, scope)
    else -> null
}

// The reader moves between chapters without changing its route, and the navigation restores only the route after the
// death of the process: the reader keeps where it is under keys of its own, apart from the route's argument names.
private const val READING_CHAPTER_KEY = "readingChapterId"
private const val TARGET_LEFT_KEY = "routeTargetLeft"

/** The route as the reader left it: without its target once another chapter was shown. */
internal fun SavedStateHandle.readingRoute(): ReaderRoute =
    readerRoute().let { if (get<Boolean>(TARGET_LEFT_KEY) == true) it.withoutTarget() else it }

/** The chapter the reader showed last, or the route's before it showed any. */
internal fun SavedStateHandle.readingChapter(route: ReaderRoute): Long =
    get<Long>(READING_CHAPTER_KEY) ?: route.chapterId

/** Keeps [chapterId] as the chapter being read, and returns the route that applies to it. */
internal fun SavedStateHandle.showReading(chapterId: Long, route: ReaderRoute): ReaderRoute {
    set(READING_CHAPTER_KEY, chapterId)

    if (chapterId == route.chapterId) return route

    set(TARGET_LEFT_KEY, true)

    return route.withoutTarget()
}

/**
 * Receives the state of the page and the actions of the screen at each composition: the instrumented tests of the
 * reader read the geometry of the list through it. The app passes none.
 */
internal fun interface ReaderProbe {
    fun onScreen(screen: ReaderScreenState, onAction: (ReaderAction) -> Unit)
}
