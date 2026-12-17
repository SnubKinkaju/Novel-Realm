package com.novelrealm.mobile.core.designsystem.badge

import androidx.compose.ui.graphics.vector.ImageVector

/** The badge can abbreviate the count. The button description always announces the full value. */
data class NrBadgedIconSpec(val icon: ImageVector, val description: String, val badge: String?)
