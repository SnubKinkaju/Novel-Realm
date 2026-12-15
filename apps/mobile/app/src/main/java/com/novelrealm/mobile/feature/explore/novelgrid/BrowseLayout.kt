// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.novelgrid

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ViewCompact
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec

/** Mihon's display modes of a browse: covers with their title under them, covers with it over them, or a list. */
enum class BrowseLayout(@param:StringRes val label: Int) {
    Comfortable(R.string.explore_layout_comfortable_label),
    Compact(R.string.explore_layout_compact_label),
    List(R.string.explore_layout_list_label),
}

/** The covers per row of the library, which Mihon's browse grids share: 0 fits as many as the width allows. */
data class GridColumns(val portrait: Int = 0, val landscape: Int = 0) {
    fun count(landscape: Boolean) = if (landscape) this.landscape else portrait
}

@Composable
internal fun DisplayMenu(layout: BrowseLayout, choose: (BrowseLayout) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val icon = when (layout) {
        BrowseLayout.List -> Icons.AutoMirrored.Filled.ViewList
        BrowseLayout.Compact -> Icons.Filled.ViewCompact
        BrowseLayout.Comfortable -> Icons.Filled.ViewModule
    }

    val modes = BrowseLayout.entries.map { mode ->
        NrMenuItemSpec(stringResource(mode.label), {
            choose(mode)
            open = false
        }, checked = mode == layout)
    }

    NrMenu(NrMenuSpec(open, modes), { open = false }) {
        NrIconButton(NrIconButtonSpec(stringResource(R.string.explore_display_mode_description), icon), { open = true })
    }
}
