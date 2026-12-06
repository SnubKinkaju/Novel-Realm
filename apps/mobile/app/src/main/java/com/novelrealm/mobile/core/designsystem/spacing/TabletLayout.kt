// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.spacing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration

private const val TABLET_WIDTH_DP = 720

@Composable
@ReadOnlyComposable
internal fun isTabletLayout() = LocalConfiguration.current.smallestScreenWidthDp >= TABLET_WIDTH_DP
