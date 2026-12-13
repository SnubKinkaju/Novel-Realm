// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.tabs

import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.tabs.CountedTab
import com.novelrealm.mobile.core.designsystem.tabs.ScrollableTabRow
import com.novelrealm.mobile.feature.library.browse.LibraryPages
import com.novelrealm.mobile.core.designsystem.text.resolve

@Composable
internal fun LibraryTabRow(pages: LibraryPages, index: Int) {
    val tabs = pages.tabs.map { tab ->
        CountedTab(tab.label.resolve(), if (pages.state.display.tabCounts) tab.count.toInt() else null,
            !pages.state.selecting)
    }

    ScrollableTabRow(tabs, index, pages.onTab)
}
