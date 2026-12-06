package com.novelrealm.mobile.feature.review.overview

sealed interface ReviewsAction {
    data object Retry : ReviewsAction
    data object Visible : ReviewsAction
    data object LoadMore : ReviewsAction
    data class Rate(val rating: Int) : ReviewsAction
    data class ChangeBody(val body: String) : ReviewsAction
    data object Save : ReviewsAction
    data object Delete : ReviewsAction
    data object DiscardDraft : ReviewsAction
    data object AcknowledgeSave : ReviewsAction
    data object Back : ReviewsAction
}
