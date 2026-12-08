package com.novelrealm.mobile.core.designsystem.icon

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import com.novelrealm.mobile.core.designsystem.spacing.NrSize

data class NrIconSpec(val image: ImageVector, val description: String? = null, val size: Dp = NrSize.iconAction)
