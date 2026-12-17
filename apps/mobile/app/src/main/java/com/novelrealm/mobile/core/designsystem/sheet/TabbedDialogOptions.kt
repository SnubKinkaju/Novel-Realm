// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.sheet

import androidx.compose.foundation.pager.PagerState
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec

data class TabbedDialogOptions(
    val tabTitles: List<String>? = null,
    val overflow: List<NrMenuItemSpec> = emptyList(),
    val pagerState: PagerState? = null,
)
