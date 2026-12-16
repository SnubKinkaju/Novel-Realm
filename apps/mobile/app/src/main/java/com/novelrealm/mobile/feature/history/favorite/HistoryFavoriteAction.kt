package com.novelrealm.mobile.feature.history.favorite

sealed interface HistoryFavoriteAction {
    /** The heart was tapped: the novel joins the library, or the member is asked first. */
    data object Start : HistoryFavoriteAction
    data object AddAnyway : HistoryFavoriteAction
    data class ConfirmCategories(val include: List<Long>) : HistoryFavoriteAction
    data object Dismiss : HistoryFavoriteAction
}
