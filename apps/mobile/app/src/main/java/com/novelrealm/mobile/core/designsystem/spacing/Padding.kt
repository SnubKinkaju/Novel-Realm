// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.spacing

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp

object Padding {
    val extraSmall = 4.dp
    val small = 8.dp
    val medium = 16.dp
    val large = 24.dp
    val extraLarge = 32.dp
}

val MaterialTheme.padding: Padding get() = Padding
