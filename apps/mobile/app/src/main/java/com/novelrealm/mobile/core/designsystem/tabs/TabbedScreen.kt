// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.tabs

import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbarOptions
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.zIndex
import com.novelrealm.mobile.core.designsystem.appbar.AppBarTitle
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbar
import com.novelrealm.mobile.core.designsystem.appbar.pageChromeColor
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import kotlinx.coroutines.launch

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TabbedScreen(
    title: String,
    tabs: List<TabContent>,
    modifier: Modifier = Modifier,
    options: TabbedScreenOptions = TabbedScreenOptions(),
) {
    if (tabs.isEmpty()) return

    val pager = options.pager ?: rememberPagerState { tabs.size }
    var localQuery by rememberSaveable { mutableStateOf<String?>(null) }
    val change = options.onChangeSearchQuery ?: { value: String? -> localQuery = value }
    val query = if (options.onChangeSearchQuery == null) localQuery else options.searchQuery
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(modifier, bars = ScaffoldBars(topBar = { behavior ->
            val tab = tabs[pager.currentPage.coerceIn(tabs.indices)]
            val searchEnabled = tab.searchEnabled

            SearchToolbar(if (searchEnabled) query else null, change, options = SearchToolbarOptions(titleContent = {
                AppBarTitle(title) }, searchEnabled = searchEnabled, actions = tab.actions, scrollBehavior = behavior))
        }, snackbarHost = { SnackbarHost(hostState = snackbarHostState) })) { contentPadding ->

        Column(
            modifier = Modifier.padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
                end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
            ),
        ) {
            PrimaryTabRow(
                selectedTabIndex = pager.currentPage.coerceIn(tabs.indices),
                modifier = Modifier.zIndex(1f),
                containerColor = pageChromeColor(),
            ) {
                tabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = pager.currentPage == index,
                        onClick = { scope.launch { pager.animateScrollToPage(index) } },
                        text = { TabText(text = tab.title, badgeCount = tab.badgeNumber) },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            HorizontalPager(
                modifier = Modifier.fillMaxSize(),
                state = pager,
                verticalAlignment = Alignment.Top,
            ) { page ->
                tabs[page].content(
                    PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                    snackbarHostState,
                )
            }
        }
    }
}

data class TabContent(
    val title: String,
    val badgeNumber: Int? = null,
    val searchEnabled: Boolean = false,
    val actions: @Composable RowScope.() -> Unit = {},
    val content: @Composable (contentPadding: PaddingValues, snackbarHostState: SnackbarHostState) -> Unit,
)
