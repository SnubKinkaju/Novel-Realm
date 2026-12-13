// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.core.designsystem.appbar

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionAppBar(count: Int, onCancel: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    SelectionAppBar(SelectionBarOptions(count, onCancel), actions = actions)
}

data class SelectionBarOptions(val count: Int, val onCancel: () -> Unit, val insets: WindowInsets? = null)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionAppBar(options: SelectionBarOptions, modifier: Modifier = Modifier, actions: @Composable RowScope.(
    ) -> Unit = {}) {
    val label = pluralStringResource(R.plurals.kit_selection_count, options.count, options.count)
    AppBar(titleContent = { AppBarTitle(options.count.toString(), Modifier.semantics {
        liveRegion = LiveRegionMode.Polite
        contentDescription = label
    }) }, modifier = modifier, options = AppBarOptions(
        isActionMode = true, actions = actions, windowInsets = options.insets ?: TopAppBarDefaults.windowInsets,
        navigateUp = options.onCancel))
}

@Composable
fun SelectionScopeActions(onSelectAll: () -> Unit, modifier: Modifier = Modifier, onInvert: (() -> Unit)? = null) {
    Row(modifier) {
        IconButton(onSelectAll) { Icon(Icons.Outlined.SelectAll, stringResource(R.string.kit_selection_all_label)) }
        onInvert?.let { invert ->
            IconButton(invert) { Icon(Icons.Outlined.FlipToBack, stringResource(R.string.kit_selection_invert_label)) }
        }
    }
}

@Composable
fun SelectionOverflow(actions: List<NrMenuItemSpec>, owner: NrAppearance = materialAppearance()) {
    var open by remember { mutableStateOf(false) }
    owner.NrMenu(NrMenuSpec(open, actions), { open = false }) {
        NrIconButton(
            NrIconButtonSpec(stringResource(R.string.kit_selection_more_description), Icons.Outlined.MoreHoriz),
                { open = true }, owner = owner)
    }
}
