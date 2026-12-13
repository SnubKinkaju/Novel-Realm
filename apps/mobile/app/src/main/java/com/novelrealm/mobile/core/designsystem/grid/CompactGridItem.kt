// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.grid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R

private const val GRADIENT_HEIGHT_FRACTION = 0.33f
private val GradientShadow = Color(0xAA000000)

@Composable
fun CompactGridItem(art: GridArtwork, selection: GridSelection, modifier: Modifier = Modifier) {
    GridItemSelectable(
        modifier = modifier,
        selection = selection,
    ) {
        val title = art.title
        GridCover(art, selection.selected, content = title?.let {
            { CoverTextOverlay(it, art.resumeLabel ?: stringResource(R.string.common_resume), art.resume) }
        })
    }
}

@Composable
private fun BoxScope.CoverTextOverlay(
    title: String,
    resumeLabel: String,
    onClickContinueReading: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to GradientShadow,
                ),
            )
            .fillMaxHeight(GRADIENT_HEIGHT_FRACTION)
            .fillMaxWidth()
            .align(Alignment.BottomCenter),
    )

    Row(
        modifier = Modifier.align(Alignment.BottomStart),
        verticalAlignment = Alignment.Bottom,
    ) {
        GridItemTitle(
            modifier = Modifier
                .weight(1f)
                .padding(8.dp),
            title = title,
            style = MaterialTheme.typography.titleSmall.copy(
                color = Color.White,
                shadow = Shadow(
                    color = Color.Black,
                    blurRadius = 4f,
                ),
            ),
            lines = 1..2,
        )

        if (onClickContinueReading != null) {
            ContinueReadingButton(
                size = ContinueSize.Small,
                onClick = onClickContinueReading,
                label = resumeLabel,
                modifier = Modifier.padding(
                    end = ContinueReadingButtonGridPadding,
                    bottom = ContinueReadingButtonGridPadding,
                ),
            )
        }
    }
}
