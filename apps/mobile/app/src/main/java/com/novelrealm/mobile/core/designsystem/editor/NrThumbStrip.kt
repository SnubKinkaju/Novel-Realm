package com.novelrealm.mobile.core.designsystem.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

/**
 * A thumbnail of a strip: its picture, [width] wide and 56 dp tall, what it says, and whether it is the current one.
 */
data class NrThumb(val image: ImageBitmap?, val width: Dp, val description: String, val selected: Boolean)

/** What a thumbnail does: a tap, and a long press when it can be removed. */
data class NrThumbEvents(val onClick: () -> Unit, val onLongClick: (() -> Unit)? = null)

/**
 * A small print of a design in a strip of choices, the current one ringed a hair outside its corners. Its touch
 * target is at least 48 dp wide however narrow the print is.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NrThumbItem(thumb: NrThumb, events: NrThumbEvents, modifier: Modifier = Modifier) {
    val colors = materialAppearance().colors
    val ring = if (thumb.selected) colors.ink else Color.Transparent

    Box(modifier.sizeIn(minWidth = NrSize.touch).clip(NrShape.small)
        .combinedClickable(role = Role.Button, onLongClick = events.onLongClick, onClick = events.onClick)
        .semantics {
            contentDescription = thumb.description
            selected = thumb.selected
        }, contentAlignment = Alignment.Center) {
        Box(Modifier.border(NrLayout.focusStroke, ring, NrShape.small).padding(NrSpace.hair * 2)) {
            val size = Modifier.size(thumb.width, NrSize.field).clip(NrShape.tiny)

            if (thumb.image == null) Box(size.border(NrLayout.hairline, colors.outline, NrShape.tiny))
            else Image(thumb.image, null, size, contentScale = ContentScale.Crop)
        }
    }
}
