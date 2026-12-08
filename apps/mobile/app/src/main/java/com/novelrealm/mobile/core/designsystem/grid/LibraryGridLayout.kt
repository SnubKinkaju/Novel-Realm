// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.grid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.scroll.FastScrollerOptions
import com.novelrealm.mobile.core.designsystem.scroll.VerticalGridFastScroller

data class LibraryGridLayout(val columns: GridCells, val padding: PaddingValues = PaddingValues(),
    val gap: Dp = 4.dp) {
    constructor(list: Boolean = false, requestedColumns: Int = 0, listVerticalInset: Dp = 0.dp) : this(
        columns = when {
            list -> GridCells.Fixed(1)
            requestedColumns > 0 -> GridCells.Fixed(requestedColumns)
            else -> GridCells.Adaptive(128.dp)
        },
        padding = if (list) PaddingValues(vertical = listVerticalInset) else PaddingValues(8.dp),
        gap = if (list) 0.dp else 4.dp,
    )
}

@Composable
fun LazyLibraryGrid(layout: LibraryGridLayout, state: LazyGridState, modifier: Modifier = Modifier,
    content: LazyGridScope.() -> Unit) {
    VerticalGridFastScroller(state = state, modifier = modifier, options = FastScrollerOptions(
        thumbColor = MaterialTheme.colorScheme.primary)) {
        LazyVerticalGrid(columns = layout.columns, state = state, contentPadding = layout.padding,
            verticalArrangement = Arrangement.spacedBy(layout.gap), horizontalArrangement = Arrangement.spacedBy(
                layout.gap),
            content = content)
    }
}
