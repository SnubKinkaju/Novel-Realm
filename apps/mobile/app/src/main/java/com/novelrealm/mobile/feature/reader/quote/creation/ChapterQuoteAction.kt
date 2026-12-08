package com.novelrealm.mobile.feature.reader.quote.creation

import com.novelrealm.mobile.feature.reader.quote.selection.QuoteRange

sealed interface ChapterQuoteAction {
    data class Select(val range: QuoteRange) : ChapterQuoteAction

    data object Cancel : ChapterQuoteAction

    data object Save : ChapterQuoteAction

    data object ConfirmationShown : ChapterQuoteAction

    /** Marks the quote just saved as a spoiler, or takes the mark back. */
    data object ToggleSpoiler : ChapterQuoteAction
}
