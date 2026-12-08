// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.selection

import androidx.compose.ui.graphics.vector.ImageVector

data class SelectionCommand(val title: String, val icon: ImageVector, val onClick: () -> Unit,
    val enabled: Boolean = true)
