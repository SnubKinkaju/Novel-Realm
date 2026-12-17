package com.novelrealm.mobile.feature.reader.chapter

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.anchor.ChapterAnchors
import com.novelrealm.mobile.core.data.anchor.StoredAnchor
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.chapteractivity.PassageLanding
import com.novelrealm.mobile.core.data.chapteractivity.PlacedChapter
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.chaptertext.SOURCE_MISSING
import com.novelrealm.mobile.core.data.chaptertext.withText
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.preference.reader.ReaderSettings
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.ui.novel.chapterDisplayTitle
import com.novelrealm.mobile.feature.reader.failure.ReaderSiteFailure
import com.novelrealm.mobile.feature.reader.failure.readerSiteFailure
import com.novelrealm.mobile.feature.reader.failure.siteFailurePhase
import com.novelrealm.mobile.feature.reader.page.Community
import com.novelrealm.mobile.feature.reader.page.NO_CHAPTER_ID
import com.novelrealm.mobile.feature.reader.page.PageDisplay
import com.novelrealm.mobile.feature.reader.page.PageOpening
import com.novelrealm.mobile.feature.reader.page.PassageFocus
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState
import com.novelrealm.mobile.feature.reader.passage.social.MovedPassage
import com.novelrealm.mobile.feature.reader.passage.text.NO_BLOCK
import com.novelrealm.mobile.feature.reader.session.ChapterCommunity
import com.novelrealm.mobile.feature.reader.session.ReaderChapter
import com.novelrealm.mobile.feature.reader.session.ViewerChapters
import com.novelrealm.mobile.feature.reader.style.ReaderStyle

data class ReaderNotice(val id: Long, val message: UiText)

/** The novel of the chapter read, as the bars and the cards name it. */
data class ReaderNovel(val title: String, val author: String?, val cover: String?)

/** A position another device wrote for the chapter on the page, which the page moves to; [id] tells two apart. */
data class PulledPosition(val id: Long, val position: ChapterPosition)

/**
 * Why the text did not come: the site's failure, worded, or another, with its words; [offline] when no answer came,
 * which the reader words as the device offline when it is.
 */
data class ReaderFailure(val message: UiText, val site: ReaderSiteFailure? = null, val offline: Boolean = false)

internal fun ApiResult.Error.toReaderFailure(): ReaderFailure =
    if (reason == SOURCE_MISSING) ReaderFailure(UiText.Resource(R.string.reader_source_missing_message))
    else ReaderFailure(toUiText(HttpMessagePolicy.ServerUnavailable), readerSiteFailure(), isConnectionFailure)

data class ReaderUiState(
    /** What the reader was opened for, whose passage applies to the chapter it names only. */
    val route: ReaderRoute = ReaderRoute(chapterId = 0L),
    val isLoading: Boolean = true,
    /** A neighbour is loading in place of the current chapter, which stays on screen with its bars meanwhile. */
    val loadingAdjacent: Boolean = false,
    val failure: ReaderFailure? = null,
    val chapter: ChapterText? = null,
    val novel: ReaderNovel? = null,
    val pageUrl: String? = null,
    /** The chapter read among its novel's chapters, once their list is read. */
    val viewer: ViewerChapters? = null,
    /** Where the page opens [chapter]: the position kept for it, the start for a chapter read. */
    val opening: ChapterPosition = ChapterPosition.START,
    val pulled: PulledPosition? = null,
    val isBookmarked: Boolean = false,
    val isRead: Boolean = false,
    val notices: List<ReaderNotice> = emptyList(),
    val preferences: ReaderSettings = ReaderSettings.DEFAULT,
    val community: ChapterCommunity = ChapterCommunity(Community.CONNECTING),
    /** The hashes of the paragraphs of [chapter], which what the member quotes is anchored by, once linked. */
    val anchors: ChapterAnchors? = null,
    /** Where the passage the route opens [chapter] on landed, once placed by its anchor. */
    val passage: PassageLanding? = null,
) {
    val previousChapter: Chapter? get() = viewer?.prevChapter

    val nextChapter: Chapter? get() = viewer?.nextChapter

    val hasPrevious: Boolean get() = previousChapter != null

    val hasNext: Boolean get() = nextChapter != null

    /** The server's id the comments, reactions and quotes of the chapter go by; none while its community waits. */
    val socialChapterId: Long
        get() = community.link.serverChapterId?.takeIf { community.community == Community.READY } ?: NO_CHAPTER_ID

    /**
     * The passage the page brings into view, and the comment of it to show: where its anchor landed, else the index
     * the route names. A passage gone from the text opens its thread apart, with the excerpt its comment kept.
     */
    fun passageFocus(): PassageFocus {
        if (chapter?.id != route.chapterId) return PassageFocus()

        val comment = route.commentId ?: NO_COMMENT

        return when (val landing = passage) {
            is PassageLanding.Found -> PassageFocus(landing.block, comment, landed = landing.anchor)
            is PassageLanding.Moved -> PassageFocus(NO_BLOCK, comment, landing.anchor.moved())
            null -> PassageFocus(route.block ?: NO_BLOCK, comment)
        }
    }

    /** The passage [text] of the chapter as a card names it, with the server's ids; none while unlinked. */
    fun cardPassage(text: String): CardPassage? {
        val read = chapter
        val link = community.link.takeIf { community.community == Community.READY }
        val novelId = link?.serverNovelId

        return if (read == null || novelId == null) null else CardPassage(text, novelId, novel?.title.orEmpty(),
            novel?.cover, link.serverChapterNumber?.toInt() ?: 0, read.title, novel?.author)
    }

    /** How the page shows the community: its marks in the text wait for it to be ready. */
    fun display(style: ReaderStyle): PageDisplay {
        val ready = community.community == Community.READY

        return PageDisplay(style, preferences.inTextComments && ready, preferences.inTextReactions && ready,
            community.community)
    }

    /**
     * [opened] shown with its text [content], the page at [opening]: its neighbours kept when [viewer] is the list of
     * that chapter, its community connecting again.
     */
    internal fun shown(
        opened: ReaderChapter,
        content: String,
        opening: ChapterPosition,
        viewer: ViewerChapters?,
    ): ReaderUiState {
        val chapter = opened.chapter
        val novel = opened.novel

        return copy(isLoading = false, loadingAdjacent = false, failure = null, chapter = chapter.withText(content),
            novel = ReaderNovel(novel.title, novel.author, novel.thumbnailUrl), pageUrl = opened.pageUrl,
            viewer = viewer?.takeIf { it.currChapter.id == chapter.id }, opening = opening, pulled = null,
            isBookmarked = chapter.bookmark, isRead = chapter.read, community = ChapterCommunity(Community.CONNECTING),
            anchors = null, passage = null)
    }

    /** The hashes of the paragraphs of [chapterId] and where its passage landed, while it is the chapter shown. */
    internal fun placed(chapterId: Long, placed: PlacedChapter): ReaderUiState =
        if (chapter?.id == chapterId) copy(anchors = placed.anchors, passage = placed.landing) else this

    /** The neighbour [action] opens, previous or next. */
    internal fun neighbour(action: ReaderAction): Chapter? =
        if (action == ReaderAction.OpenPrevious) previousChapter else nextChapter

    /** The text that did not come, for [failure]: the loading over, the chapter shown kept. */
    internal fun failed(failure: ReaderFailure): ReaderUiState =
        copy(isLoading = false, loadingAdjacent = false, failure = failure)

    internal fun withNotice(id: Long, message: UiText): ReaderUiState =
        copy(notices = notices + ReaderNotice(id, message))

    /** A notice of a community not ready yet, added under [id], or one the member dismissed, removed. */
    internal fun noticed(action: ReaderAction, id: Long): ReaderUiState =
        if (action is ReaderAction.DismissNotice) copy(notices = notices.filterNot { it.id == action.id })
        else withNotice(id, communityNotice(community.community))
}

/** Where the page shows the chapter first: where it was left, at the passage or the discussion asked, or saved. */
internal fun ReaderUiState.opening(screen: ReaderScreenState): PageOpening = when {
    screen.visit.initialized -> PageOpening.Kept(screen.visit.kept)
    chapter?.id == route.chapterId && route.commentId != null && route.block == null -> PageOpening.Discussion
    screen.focus.requestedBlock >= 0 -> PageOpening.Passage(screen.focus.requestedBlock)
    opening != ChapterPosition.START -> PageOpening.Saved(opening)
    else -> PageOpening.Top
}

internal val ChapterText.displayTitle: UiText get() = chapterDisplayTitle(title, chapterNumber)

internal val Chapter.displayTitle: UiText get() = chapterDisplayTitle(name, chapterNumber)

/** A hyphen between two letters, after which a heading may break. */
private val HYPHEN_IN_WORD = Regex("""(?<=\p{L})-(?=\p{L})""")

/**
 * The heading [title] with a break allowed after each hyphen of a compound word, which Android's line breaker does not
 * offer by itself: « Two-Hundred-and-Seventy-Seven » wraps at a hyphen rather than inside « Seven ».
 */
internal fun breakableHeading(title: String): String = title.replace(HYPHEN_IN_WORD, "-​")

/** What the reader says when the community of the chapter is asked for before it is ready. */
internal fun communityNotice(community: Community): UiText = UiText.Resource(
    if (community == Community.OFF) R.string.reader_community_off_notice
    else R.string.reader_community_connecting_notice,
)

@Composable
internal fun readerPhase(uiState: ReaderUiState, onAction: (ReaderAction) -> Unit): NrPhase {
    val failure = uiState.failure
    val shown = !uiState.chapter?.content.isNullOrBlank()

    return when {
        uiState.isLoading -> NrPhase.Loading(NrSkeletonPattern.Text)
        failure?.site != null -> siteFailurePhase(failure.site, shown, { onAction(ReaderAction.Retry) }) { url ->
            onAction(ReaderAction.OpenWebView(url))
        }

        failure != null -> failurePhase(failure, shown) { onAction(ReaderAction.Retry) }
        !shown -> NrPhase.Empty(NrMessage(stringResource(R.string.reader_phase_empty_title), ""))
        else -> NrPhase.Content
    }
}

@Composable
private fun failurePhase(failure: ReaderFailure, shown: Boolean, onRetry: () -> Unit): NrPhase {
    val retry = NrMessageActionSpec(stringResource(R.string.common_retry), onRetry)

    return if (failure.offline && !networkAvailable()) {
        NrPhase.Offline(NrMessage(stringResource(R.string.reader_phase_offline_title),
            stringResource(R.string.reader_phase_offline_message), retry), shown)
    } else {
        NrPhase.Error(NrMessage(stringResource(R.string.reader_phase_unavailable_title), failure.message.resolve(),
            retry), shown)
    }
}

private fun StoredAnchor.moved(): MovedPassage = MovedPassage(listOf(this), excerpt)
