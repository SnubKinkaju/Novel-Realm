package com.novelrealm.mobile.feature.novel.source

import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.data.sheetreport.ShelfChoices
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.feature.novel.filter.ChapterSwipeMode

data class SourceNovelUiState(
    val novel: SNovel,
    val sourceName: String? = null,
    /** No added extension gives the source any more. */
    val missing: Boolean = false,
    val detailsLoading: Boolean = true,
    val detailsError: Throwable? = null,
    val chapters: List<SChapter> = emptyList(),
    val chaptersLoading: Boolean = true,
    val chaptersError: Throwable? = null,
    val webUrl: String? = null,
    /** The headers the source asks its covers with. */
    val coverHeaders: Map<String, String> = emptyMap(),
    val swipes: ChapterSwipeMode = ChapterSwipeMode.STANDARD,
    /**
     * The sheet goes to the server, then the page of the server's novel is fetched, or a chapter tapped waits for the
     * site to answer: the actions wait.
     */
    val reporting: Boolean = false,
    /** The shelves to choose from for the novel added to the library, while the member chooses. */
    val shelfChoices: ShelfChoices? = null,
    /** The page of the server's novel that replaces this one, once ready. */
    val handover: SourceNovelHandover? = null,
    /** The page of the site to open in the WebView over this one: a chapter tapped that no report could reach. */
    val sitePage: SitePage? = null,
    val notices: List<NrNotice> = emptyList(),
) {
    /** The site gave the details and the chapters, as the browse asks before it reports a novel held. */
    val siteAnswered: Boolean
        get() = !detailsLoading && !chaptersLoading && detailsError == null && chaptersError == null &&
            chapters.isNotEmpty()

    /** The sheet holds what the novel and its chapters are on the site, and no report is under way. */
    val reportable: Boolean get() = !missing && !reporting && siteAnswered
}

/** The status of a site in the words of the server's pages: a finished publication is a completed novel. */
internal fun SNovel.Status.novelStatus(): NovelStatus = when (this) {
    SNovel.Status.ONGOING -> NovelStatus.ONGOING
    SNovel.Status.COMPLETED, SNovel.Status.PUBLISHING_FINISHED -> NovelStatus.COMPLETED
    else -> NovelStatus.UNKNOWN_DEFAULT_OPEN_API
}
