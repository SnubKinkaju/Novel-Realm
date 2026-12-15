package com.novelrealm.mobile.feature.reader.chapter

import com.novelrealm.mobile.core.data.passage.CardSource
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences

sealed interface ReaderAction {
    data object Back : ReaderAction

    data class CreateCard(val source: CardSource) : ReaderAction

    data class OpenUser(val userId: Long) : ReaderAction

    data object OpenPrevious : ReaderAction

    data object OpenNext : ReaderAction

    data object Finish : ReaderAction

    data object Retry : ReaderAction

    /** Opens the page of the chapter on its site, as Mihon's « Open in WebView » of a reader error. */
    data class OpenWebView(val url: String) : ReaderAction

    data object ToggleFavorite : ReaderAction

    /** “Send in a message” for the chapter read. */
    data object SendTo : ReaderAction

    data class DismissNotice(val id: Long) : ReaderAction

    data class ChapterShown(val chapterId: Long) : ReaderAction

    /** The reading percentage, debounced by the screen. */
    data class ScrollPercent(val percent: Int, val chapterId: Long? = null, val leaving: Boolean = false) : ReaderAction

    /** Scrolls the page to a share of its height, from the slider of the bottom bar. */
    data class Seek(val fraction: Float) : ReaderAction

    data object ToggleSettings : ReaderAction

    data object CloseSettings : ReaderAction

    data class UpdatePreferences(val transform: (ReaderPreferences) -> ReaderPreferences) : ReaderAction

    data object ResetPreferences : ReaderAction

    data class Quote(val blockIndex: Int) : ReaderAction
}
