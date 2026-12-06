package com.novelrealm.mobile.feature.explore.results

import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.explore.catalog.displayMessage

@Composable
internal fun ResultMessage(error: ApiResult.Error?, empty: String, retry: () -> Unit) {
    EmptyScreen(error?.displayMessage() ?: empty, actionLabel = if (error == null) null else "Réessayer",
        onAction = retry)
}
