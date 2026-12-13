package com.novelrealm.mobile.feature.profile.paging

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.paging.NrLoadingFooter
import com.novelrealm.mobile.core.designsystem.paging.NrPageError
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeleton
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.error.toUiText

/**
 * The end of a paged list: the skeleton while the first page loads, a spinner while the next one does, and nothing
 * while the pull of the screen reloads what the list shows.
 */
@Composable
internal fun ProfilePageFooter(page: ProfilePage<*>, load: (Boolean) -> Unit) {
    val request by rememberUpdatedState(load)

    if (page.refreshing) return

    when {
        page.loading && page.items.isNotEmpty() -> NrLoadingFooter()
        page.error != null -> NrPageError(page.error.toUiText().resolve(), { load(page.cursor == null) })
        page.loading -> NrSkeleton(NrSkeletonPattern.Row, Modifier.fillMaxWidth().padding(NrSpace.lg))
        page.cursor != null -> SideEffect(page.cursor) { request(false) }
    }
}
