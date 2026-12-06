package com.novelrealm.mobile.core.designsystem.shape

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens

/**
 * A chat bubble with no tail: round corners, and the corners joined to the neighbouring bubbles of a cluster squared
 * on the sender's side, the end side for [ownSide]. Start and end corners keep it mirrored in right-to-left layouts.
 */
fun nrBubbleShape(position: NrClusterPosition, ownSide: Boolean): Shape {
    val round = CornerSize(NrSpace.xl)
    val joined = CornerSize(NrSharedTokens.Radius.tiny)
    val top = if (position == NrClusterPosition.Middle || position == NrClusterPosition.Last) joined else round
    val bottom = if (position == NrClusterPosition.Middle || position == NrClusterPosition.First) joined else round

    return if (ownSide) RoundedCornerShape(round, top, bottom, round) else RoundedCornerShape(top, round, round, bottom)
}

/** Where a message sits in a run of messages from the same sender, which squares the corners it shares. */
enum class NrClusterPosition { Single, First, Middle, Last }
