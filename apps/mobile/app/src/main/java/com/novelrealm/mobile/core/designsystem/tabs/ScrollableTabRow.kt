// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.tabs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.appbar.pageChromeColor
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ScrollableTabRow(tabs: List<CountedTab>, selectedIndex: Int, onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier) {
    if (tabs.isEmpty()) return

    val selected = selectedIndex.coerceIn(tabs.indices)

    // A scrollable row wraps its tabs, so its own divider stops under the last one: the divider spans the row here,
    // under it rather than in it, where the row's background would cover it.
    Column(modifier.fillMaxWidth()) {
        PrimaryScrollableTabRow(selectedTabIndex = selected, containerColor = pageChromeColor(),
            edgePadding = NrSpace.none, divider = {}) {
            tabs.forEachIndexed { index, tab ->
                Tab(selected = selected == index, enabled = tab.enabled, onClick = { onSelect(index) },
                    text = { TabText(tab.title, tab.count) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurface)
            }
        }

        NrDivider()
    }
}
