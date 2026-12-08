package com.novelrealm.mobile.core.designsystem.pager

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

/**
 * A page's part of the one bar its pager shares: [actions] join that bar while the page is settled, and [mode], while
 * set, replaces the whole bar, as a selection or an open search does, and holds the pages still until it closes.
 */
@Immutable
data class NrPageBar(val actions: @Composable RowScope.() -> Unit = {}, val mode: (@Composable () -> Unit)? = null)
