package com.novelrealm.mobile.feature.reader.quote.creation

import com.novelrealm.client.model.QuoteResponse
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteRange

data class ChapterQuoteUiState(
    val selection: QuoteRange? = null,
    val isSaving: Boolean = false,
    val error: UiText? = null,
    val confirmation: UiText? = null,
    val savedQuote: QuoteResponse? = null,
)

internal data class QuoteChapter(val id: Long, val blocks: List<String>)
