package com.novelrealm.mobile.feature.explore.results

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.explore.catalog.displayMessage

@Composable
internal fun ResultMessage(error: ApiResult.Error?, empty: String, retry: () -> Unit) {
    EmptyScreen(error?.displayMessage()?.resolve() ?: empty,
        actionLabel = if (error == null) null else stringResource(com.novelrealm.mobile.R.string.common_retry),
        onAction = retry)
}
