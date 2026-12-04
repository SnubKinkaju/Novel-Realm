package com.novelrealm.mobile.feature.reader.quote.creation

data class ChapterQuoteUiState(
    /** The block being quoted; `null` when no sheet is open. */
    val blockIndex: Int? = null,
    val blockText: String = "",
    val isSaving: Boolean = false,
    val error: String? = null,
    val confirmation: String? = null,
)
