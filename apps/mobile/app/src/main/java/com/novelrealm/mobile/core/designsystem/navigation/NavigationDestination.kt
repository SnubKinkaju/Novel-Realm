// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/** [picture], when given, is drawn in place of the icons, such as the member's own avatar; it is told when selected. */
data class NavigationDestination<T>(val key: T, val title: String, val icon: ImageVector,
    val activeIcon: ImageVector = icon, val count: Long = 0, val badgeDescription: String? = null,
    val picture: (@Composable (selected: Boolean) -> Unit)? = null, val dot: Boolean = false) {
    internal val countLabel: String? get() = count.takeIf { it > 0 }?.toString()
}
