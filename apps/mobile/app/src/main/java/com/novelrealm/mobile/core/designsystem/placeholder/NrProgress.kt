package com.novelrealm.mobile.core.designsystem.placeholder

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private const val ARC_START = -90f

private const val ARC_SWEEP = 260f

@Composable
fun NrProgress(modifier: Modifier = Modifier, decorative: Boolean = false, owner: NrAppearance = materialAppearance()) {
    val ink = LocalContentColor.current
    val target = modifier.size(NrSize.iconState)
    val semantics = if (decorative) Modifier.clearAndSetSemantics {} else Modifier.progressSemantics()

    if (owner.motion == NrMotion.Full) {
        CircularProgressIndicator(modifier = target.then(semantics), color = ink, strokeWidth = NrLayout.focusStroke)
    } else {
        Canvas(target.then(semantics)) {
            val stroke = NrLayout.focusStroke.toPx()
            val inset = stroke / 2f
            drawArc(ink, ARC_START, ARC_SWEEP, false, Offset(inset, inset), Size(size.width - stroke,
                size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}
