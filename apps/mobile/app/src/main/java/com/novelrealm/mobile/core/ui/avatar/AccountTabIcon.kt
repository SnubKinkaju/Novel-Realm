package com.novelrealm.mobile.core.ui.avatar

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/**
 * The icon of the Profil tab, as Instagram draws it: the member's picture, or their initial, ringed while the tab is
 * shown. The ring is drawn outside the icon's box so the label stays on the line of the other tabs' labels.
 */
@Composable
fun AccountTabIcon(identity: AvatarIdentity, selected: Boolean, modifier: Modifier = Modifier) {
    val ring = LocalContentColor.current
    val outlined = if (!selected) modifier else modifier.drawBehind {
        val stroke = NrSpace.hair.toPx()

        drawCircle(ring, radius = size.minDimension / 2 + stroke, style = Stroke(stroke))
    }

    UserAvatar(identity, NrSize.iconAction, outlined)
}
