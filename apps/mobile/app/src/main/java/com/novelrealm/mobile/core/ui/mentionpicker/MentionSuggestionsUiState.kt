package com.novelrealm.mobile.core.ui.mentionpicker

import androidx.compose.runtime.Immutable
import com.novelrealm.client.model.MentionSuggestionResponse

@Immutable
data class MentionSuggestionsUiState(
    val query: String? = null,
    val suggestions: List<MentionSuggestionResponse> = emptyList(),
    val loading: Boolean = false,
) {
    val isOpen: Boolean get() = query != null

    companion object {
        val Closed = MentionSuggestionsUiState()
    }
}
