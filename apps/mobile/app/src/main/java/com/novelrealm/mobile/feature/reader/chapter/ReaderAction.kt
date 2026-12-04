package com.novelrealm.mobile.feature.reader.chapter

import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.feature.reader.page.QuotedBlock

sealed interface ReaderAction {
    data object Back : ReaderAction

    data class OpenUser(val userId: Long) : ReaderAction

    data object OpenPrevious : ReaderAction

    data object OpenNext : ReaderAction

    data object ToggleFavorite : ReaderAction

    /** The reading percentage, debounced by the screen. */
    data class ScrollPercent(val percent: Int) : ReaderAction

    /** Scrolls the page to a share of its height, from the slider of the bottom bar. */
    data class Seek(val fraction: Float) : ReaderAction

    data object ToggleSettings : ReaderAction

    data object CloseSettings : ReaderAction

    data class UpdatePreferences(val transform: (ReaderPreferences) -> ReaderPreferences) : ReaderAction

    data object ResetPreferences : ReaderAction

    /** Opens the quote sheet on a block, asked from the thread of its passage. */
    data class Quote(val block: QuotedBlock) : ReaderAction
}
