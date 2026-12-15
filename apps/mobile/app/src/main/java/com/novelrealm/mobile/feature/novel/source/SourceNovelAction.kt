package com.novelrealm.mobile.feature.novel.source

import com.novelrealm.mobile.feature.novel.detail.NovelPageRequest

/**
 * What the page of a site's novel does; every action but [Retry] and the shelves needs the novel on the server and
 * reports it first.
 */
sealed interface SourceNovelAction {

    data object Retry : SourceNovelAction

    /**
     * The reader opens the chapter at [url], over the page of the server's novel; its page on the site opens in the
     * WebView when the server gives it no id.
     */
    data class OpenChapter(val url: String) : SourceNovelAction

    /** Mihon's swipe on a chapter: the chapter at [url] bookmarked, or marked read. */
    data class MarkChapter(val url: String, val bookmark: Boolean) : SourceNovelAction

    data object AddToLibrary : SourceNovelAction

    /** Mihon's download or filter of the bar, which the page of the server's novel does once the novel is reported. */
    data class AskServerPage(val request: NovelPageRequest) : SourceNovelAction

    /** The shelves chosen for the novel added to the library, when the member asked to be asked. */
    data class ChooseShelves(val ids: List<Long>) : SourceNovelAction

    data object DismissShelves : SourceNovelAction

    /** The member rates the novel: the editor of their review opens over the page of the server's novel. */
    data object Rate : SourceNovelAction

    /** The WebView opened the page of the site that [SourceNovelUiState.sitePage] named. */
    data object SitePageOpened : SourceNovelAction

    data class NoticeShown(val id: String) : SourceNovelAction
}
