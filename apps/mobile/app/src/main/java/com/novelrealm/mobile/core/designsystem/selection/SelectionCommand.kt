// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.selection

import androidx.compose.ui.graphics.vector.ImageVector
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec

data class SelectionCommand(val title: String, val icon: ImageVector, val onClick: () -> Unit,
    val enabled: Boolean = true, val menu: List<NrMenuItemSpec> = emptyList())
