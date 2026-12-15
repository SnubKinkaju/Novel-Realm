// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.lookup

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.paging.NrLoadingFooter
import com.novelrealm.mobile.core.designsystem.paging.NrPageError
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.network.ApiResult

@Composable
internal fun ResultMessage(error: ApiResult.Error?, empty: String, retry: () -> Unit) {
    EmptyScreen(error?.displayMessage()?.resolve() ?: empty,
        actionLabel = if (error == null) null else stringResource(R.string.common_retry), onAction = retry)
}

/** The footer row of the list. */
@Composable
internal fun PageFooterItem(footer: PageFooter, retry: () -> Unit) {
    when (footer) {
        PageFooter.Loading -> NrLoadingFooter()
        is PageFooter.Failed -> NrPageError(footer.error.displayMessage().resolve(), retry)
    }
}
