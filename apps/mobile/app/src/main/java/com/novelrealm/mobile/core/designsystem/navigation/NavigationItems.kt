// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.navigation

data class NavigationItems<T>(
    val destinations: List<NavigationDestination<T>>,
    val selected: T,
    val onSelect: (T) -> Unit,
)
