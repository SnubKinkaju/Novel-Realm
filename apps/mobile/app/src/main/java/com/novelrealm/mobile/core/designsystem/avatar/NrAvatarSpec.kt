package com.novelrealm.mobile.core.designsystem.avatar

import androidx.compose.ui.unit.Dp
import com.novelrealm.mobile.core.designsystem.spacing.NrSize

data class NrAvatarSpec(val name: String?, val colorKey: Int, val size: Dp = NrSize.touch,
    val description: String? = null)
