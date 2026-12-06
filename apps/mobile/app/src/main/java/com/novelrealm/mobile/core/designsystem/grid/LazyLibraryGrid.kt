// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.grid

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection

@Composable
fun LazyLibraryGrid(columns: Int, modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues(),
    content: LazyGridScope.() -> Unit) {
    val direction = LocalLayoutDirection.current
    val layout = LibraryGridLayout(requestedColumns = columns)
    val inset = layout.padding.calculateTopPadding()
    val padding = PaddingValues(start = contentPadding.calculateStartPadding(direction) + inset,
        top = contentPadding.calculateTopPadding() + inset, end = contentPadding.calculateEndPadding(direction) + inset,
        bottom = contentPadding.calculateBottomPadding() + inset)
    LazyLibraryGrid(layout.copy(padding = padding), rememberLazyGridState(), modifier, content)
}
