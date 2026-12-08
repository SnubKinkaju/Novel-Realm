// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.feature.library.tabs.LibraryTabRow
import com.novelrealm.mobile.feature.library.tabs.showsTabRow

@Composable
internal fun LibraryPager(pages: LibraryPages, pager: PagerState, onEvent: (PageEvent) -> Unit,
    modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        if (showsTabRow(pages.tabs, pages.state.display.categoryTabs)) {
            LibraryTabRow(pages, pager.currentPage.coerceIn(pages.tabs.indices))
        }

        HorizontalPager(state = pager, key = { pages.tabs[it].key }, userScrollEnabled = !pages.state.selecting,
            modifier = Modifier.weight(1f)) { index ->
            LibraryPage(pages, pages.tabs[index], onEvent)
        }
    }
}
