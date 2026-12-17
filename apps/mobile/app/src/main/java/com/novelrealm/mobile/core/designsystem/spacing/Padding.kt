// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.spacing

import androidx.compose.material3.MaterialTheme
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Space

object Padding {
    val extraSmall = Space.xs
    val small = Space.sm
    val medium = Space.lg
    val large = Space.xxl
    val extraLarge = Space.section
}

val MaterialTheme.padding: Padding get() = Padding
