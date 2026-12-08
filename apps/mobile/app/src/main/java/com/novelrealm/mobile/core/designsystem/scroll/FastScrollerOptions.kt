// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.scroll

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class FastScrollerOptions(
    val thumbAllowed: () -> Boolean = { true },
    val thumbColor: Color = Color.Unspecified,
    val topContentPadding: Dp = 0.dp,
    val bottomContentPadding: Dp = 0.dp,
    val endContentPadding: Dp = 0.dp,
)
