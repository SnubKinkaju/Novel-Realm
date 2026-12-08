package com.novelrealm.mobile.core.designsystem.highlight

import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.novelrealm.mobile.core.designsystem.motion.platformMotion
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration
import com.novelrealm.mobile.core.designsystem.theme.materialColors

/**
 * The background of a row that waits for its reader, as X and Facebook tint an unread notification: the accent wash
 * while [unread], the plain surface once read, fading from one to the other.
 */
@Composable
fun animateUnreadFill(unread: Boolean): Color {
    val colors = materialColors()
    val fill by animateColorAsState(if (unread) colors.accentWash else colors.surface,
        platformMotion().effect(Duration.enter), label = "unread fill")

    return fill
}
