package com.novelrealm.mobile.feature.reader.quote.creation

sealed interface ChapterQuoteAction {
    /** Opens the sheet on a block, the whole of it selected. */
    data class Start(val blockIndex: Int, val blockText: String) : ChapterQuoteAction

    data object Cancel : ChapterQuoteAction

    /**
     * Sends only coordinates: the server extracts the text from the chapter, so a quote cannot hold anything but what
     * is written there. On failure the sheet stays open, keeping the selection the reader adjusted.
     */
    data class Save(val startOffset: Int, val endOffset: Int) : ChapterQuoteAction

    data object ConfirmationShown : ChapterQuoteAction
}
