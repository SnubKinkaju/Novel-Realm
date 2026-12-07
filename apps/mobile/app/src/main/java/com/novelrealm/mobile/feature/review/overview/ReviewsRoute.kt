package com.novelrealm.mobile.feature.review.overview

import androidx.compose.runtime.Composable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RateReview
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import kotlinx.serialization.Serializable

@Serializable
data class ReviewsRoute(val novelId: Long, val edit: Boolean = false, val caughtUp: Boolean = false) : NavKey

data class ReviewsNavigation(val onBack: () -> Unit, val route: ReviewsRoute? = null,
    val owner: ViewModelStoreOwner? = null, val publication: @Composable (Long) -> Unit = {})

internal val ReviewsUiState.editButton: NrButtonSpec get() = NrButtonSpec(
    if (myReview == null) "Écrire un avis" else "Modifier mon avis",
    state = if (hasLoaded && !isSaving) NrButtonStatus.Ready else NrButtonStatus.Disabled,
    icon = Icons.Outlined.RateReview,
)
