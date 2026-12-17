// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.core.designsystem.sheet

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.util.fastForEachIndexed
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.menu.NrMenuButton
import com.novelrealm.mobile.core.designsystem.tabs.TabText
import kotlinx.coroutines.launch

@Composable
@NonRestartableComposable
fun TabbedDialog(onDismissRequest: () -> Unit, tabTitles: List<String>, modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit) {
    TabbedDialog(onDismissRequest, modifier, TabbedDialogOptions(tabTitles), content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabbedDialog(onDismissRequest: () -> Unit, modifier: Modifier = Modifier,
    options: TabbedDialogOptions = TabbedDialogOptions(), content: @Composable (Int) -> Unit) {
    val tabTitles = options.tabTitles ?: listOf(stringResource(R.string.common_filter_label),
        stringResource(R.string.kit_sort_tab_label), stringResource(R.string.common_display_label))
    val pagerState = options.pagerState ?: rememberPagerState { tabTitles.size }

    if (tabTitles.isEmpty()) return
    AdaptiveSheet(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        val scope = rememberCoroutineScope()

        Column {
            Row {
                PrimaryTabRow(
                    modifier = Modifier.weight(1f),
                    selectedTabIndex = pagerState.currentPage.coerceIn(tabTitles.indices),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    tabTitles.fastForEachIndexed { index, tab ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            text = { TabText(text = tab) },
                            unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                if (options.overflow.isNotEmpty()) NrMenuButton(options.overflow)
            }

            HorizontalPager(
                modifier = Modifier.animateContentSize(),
                state = pagerState,
                verticalAlignment = Alignment.Top,
                pageContent = { page -> content(page) },
            )
        }
    }
}
