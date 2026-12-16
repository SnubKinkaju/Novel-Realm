package com.novelrealm.mobile.feature.history.favorite

import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.core.preference.checkbox.CheckboxChoice
import com.novelrealm.mobile.core.ui.category.CategoryOption
import com.novelrealm.mobile.core.ui.category.DuplicateNovelCard

/** Where adding a novel of History to the library stands: at work, done, or asking the member. */
@Immutable
sealed interface HistoryFavoriteUiState {
    data object Working : HistoryFavoriteUiState
    data object Done : HistoryFavoriteUiState

    /** Novels of the library of the same title: the member adds this one anyway, or opens one of them. */
    data class Duplicates(val duplicates: List<DuplicateNovelCard>) : HistoryFavoriteUiState

    /** The member chooses the categories of the novel. */
    data class AskCategories(val selection: List<CheckboxChoice<CategoryOption>>) : HistoryFavoriteUiState
}
