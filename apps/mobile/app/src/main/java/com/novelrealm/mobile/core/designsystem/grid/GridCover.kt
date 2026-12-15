// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.core.designsystem.grid

import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.badge.BadgeGroup
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout

@Composable
internal fun GridCover(
    art: GridArtwork,
    selected: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (BoxScope.() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(NrLayout.coverRatio),
    ) {
        Box(Modifier.matchParentSize().clip(MaterialTheme.shapes.extraSmall)
            .alpha(if (selected) GRID_SELECTED_COVER_ALPHA else art.alpha), content = art.cover)

        if (content != null) content() else art.resume?.let { resume ->
            ContinueReadingButton(size = ContinueSize.Large, onClick = resume,
                label = art.resumeLabel ?: stringResource(R.string.common_resume),
                modifier = Modifier.align(Alignment.BottomEnd).padding(ContinueReadingButtonGridPadding))
        }

        if (art.badges.start != null) {
            BadgeGroup(
                modifier = Modifier
                    .padding(4.dp)
                    .align(Alignment.TopStart),
                content = art.badges.start,
            )
        }

        if (art.badges.end != null) {
            BadgeGroup(
                modifier = Modifier
                    .padding(4.dp)
                    .align(Alignment.TopEnd),
                content = art.badges.end,
            )
        }
    }
}

@Composable
internal fun GridItemTitle(
    title: String,
    style: TextStyle,
    lines: IntRange,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier,
        text = title,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        minLines = lines.first,
        maxLines = lines.last,
        overflow = TextOverflow.Ellipsis,
        style = style,
    )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun GridItemSelectable(
    selection: GridSelection,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .semantics { selected = selection.selected }
            .combinedClickable(
                role = Role.Button, onClickLabel = stringResource(R.string.common_open),
                    onLongClickLabel = selection.holdLabel ?: stringResource(R.string.common_select),
                onClick = selection.open,
                onLongClick = selection.hold,
            )
            .selectedOutline(isSelected = selection.selected, color = MaterialTheme.colorScheme.secondary)
            .padding(4.dp),
    ) {
        val contentColor = if (selection.selected) {
            MaterialTheme.colorScheme.onSecondary
        } else {
            LocalContentColor.current
        }

        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}


private fun Modifier.selectedOutline(
    isSelected: Boolean,
    color: Color,
) = drawBehind { if (isSelected) drawRect(color = color) }


data class CoverBadges(
    val start: (@Composable RowScope.() -> Unit)? = null,
    val end: (@Composable RowScope.() -> Unit)? = null,
)
/** Whether a cover is [selected], what a tap and a long press do, and what a screen reader says of [hold]. */
data class GridSelection(val selected: Boolean, val open: () -> Unit, val hold: (() -> Unit)?,
    val holdLabel: String? = null)

data class GridArtwork(val cover: @Composable BoxScope.() -> Unit, val title: String? = null,
    val alpha: Float = 1f, val badges: CoverBadges = CoverBadges(), val resume: (() -> Unit)? = null,
    val titleMaxLines: Int = 2, val resumeLabel: String? = null)
