// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.choice

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.tabs.CountedTab
import com.novelrealm.mobile.core.designsystem.tabs.ScrollableTabRow

@Composable
fun <T> NrTabs(group: NrChoiceGroup<T>, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    ScrollableTabRow(group.options.map { CountedTab(it.label,
        it.count?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt(), it.enabled) },
        group.options.indexOfFirst { it.id == group.selected }, { onSelect(group.options[it].id) }, modifier)
}
