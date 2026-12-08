// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.sheet

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable

data class TabbedDialogOptions(
    val tabTitles: List<String> = listOf("Filtre", "Tri", "Affichage"),
    val overflow: (@Composable ColumnScope.(() -> Unit) -> Unit)? = null,
    val pagerState: PagerState? = null,
)
