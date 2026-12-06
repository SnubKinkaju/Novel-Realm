// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.tabs

import androidx.compose.foundation.pager.PagerState

data class TabbedScreenOptions(
    val pager: PagerState? = null,
    val searchQuery: String? = null,
    val onChangeSearchQuery: ((String?) -> Unit)? = null,
)
