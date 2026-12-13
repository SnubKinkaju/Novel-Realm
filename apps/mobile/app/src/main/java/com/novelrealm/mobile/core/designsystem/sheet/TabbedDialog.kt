// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.core.designsystem.sheet

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.util.fastForEachIndexed
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.tabs.TabText
import kotlinx.coroutines.launch

@Composable
@NonRestartableComposable
fun TabbedDialog(onDismissRequest: () -> Unit, tabTitles: List<String>, modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit) {
    TabbedDialog(onDismissRequest, modifier, TabbedDialogOptions(tabTitles), content)
}

@Composable
@NonRestartableComposable
fun TabbedDialog(onDismissRequest: () -> Unit, tabOverflowMenuContent: @Composable ColumnScope.(() -> Unit) -> Unit,
    modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) {
    TabbedDialog(onDismissRequest, modifier, TabbedDialogOptions(overflow = tabOverflowMenuContent), content)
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

                options.overflow?.let { MoreMenu(it) }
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

@Composable
private fun MoreMenu(
    content: @Composable ColumnScope.(() -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.wrapContentSize(Alignment.TopStart)) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.common_more_options_description),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            content { expanded = false }
        }
    }
}
