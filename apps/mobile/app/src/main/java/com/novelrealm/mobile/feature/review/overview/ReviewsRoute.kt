package com.novelrealm.mobile.feature.review.overview

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.R
import kotlinx.serialization.Serializable

@Serializable
data class ReviewsRoute(val novelId: Long, val edit: Boolean = false, val caughtUp: Boolean = false) : NavKey

data class ReviewsNavigation(val onBack: () -> Unit, val route: ReviewsRoute? = null,
    val owner: ViewModelStoreOwner? = null, val publication: @Composable (Long) -> Unit = {})

internal val ReviewsUiState.editButtonLabel: Int
    get() = if (myReview == null) R.string.review_overview_write_label else R.string.review_overview_edit_label
