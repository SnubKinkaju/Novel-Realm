// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.spacing

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens

object NrSpace {
    val none = 0.dp
    val hair = Padding.extraSmall / 2
    val xs = Padding.extraSmall
    val sm = Padding.small
    val md = Padding.small + Padding.extraSmall
    val lg = Padding.medium
    val xl = Padding.medium + Padding.extraSmall
    val xxl = Padding.large
    val section = Padding.extraLarge
    val hero = Padding.large * 2
}

val NrSize = NrSharedTokens.Size

object NrLayout {
    val gridGap = Padding.extraSmall
    val rowGap = Padding.small
    val cardInset = NrSpace.lg
    val sectionGap = NrSpace.xxl
    val sheetInset = Padding.large
    val formWidth = 480.dp
    val sheetWidth = 460.dp
    val listWidth = 720.dp
    val gridWidth = 1200.dp
    const val coverRatio = 2f / 3f
    val hairline = 1.dp
    val focusStroke = 2.dp

    fun pageGutter(availableWidth: Dp): Dp = when {
        availableWidth >= 840.dp -> NrSpace.section
        availableWidth >= 600.dp -> NrSpace.xxl
        else -> NrSpace.lg
    }
}
