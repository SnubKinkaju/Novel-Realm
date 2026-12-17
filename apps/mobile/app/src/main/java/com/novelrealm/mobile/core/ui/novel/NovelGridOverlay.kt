package com.novelrealm.mobile.core.ui.novel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.badge.NrBadge
import com.novelrealm.mobile.core.designsystem.badge.NrBadgeSpec
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrIconKind
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private const val MAX_UNREAD_SHOWN = 999L

internal fun unreadBadge(count: Long, description: String) = NrBadgeSpec.Count(count, MAX_UNREAD_SHOWN,
    description = description)

internal fun unreadDescription(count: Long) =
    UiText.Plural(R.plurals.ui_novel_unread_count, count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), listOf(count))

internal fun partialReadFraction(readFraction: Float?): Float? = readFraction?.takeIf { it > 0f && it < 1f }

internal fun libraryHeartDescription(inLibrary: Boolean, actionable: Boolean): Int = when {
    !actionable -> R.string.ui_novel_in_library_description
    inLibrary -> R.string.ui_novel_remove_description
    else -> R.string.ui_novel_add_description
}

@Composable
internal fun CoverCount(count: Long, modifier: Modifier = Modifier, owner: NrAppearance = materialAppearance()) {
    NrBadge(unreadBadge(count, unreadDescription(count).resolve()), modifier, owner = owner)
}

@Composable
internal fun CoverSelection(modifier: Modifier = Modifier, owner: NrAppearance = materialAppearance()) {
    val colors = owner.colors
    Box(modifier.size(NrSize.iconAction).background(colors.accentFill,
        NrShape.circle).border(NrLayout.focusStroke, colors.onMedia, NrShape.circle),
            contentAlignment = Alignment.Center) {
        NrIcon(NrIconSpec(Icons.Outlined.Check, null), Modifier.size(NrSize.iconMeta), tint = colors.onAccentFill)
    }
}

@Composable
internal fun LibraryHeart(inLibrary: Boolean, onToggle: (() -> Unit)?, modifier: Modifier = Modifier,
    owner: NrAppearance = materialAppearance()) {
    val colors = owner.colors
    val icon = if (inLibrary) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder
    val label = stringResource(libraryHeartDescription(inLibrary, onToggle != null))

    if (onToggle != null) {
        NrIconButton(NrIconButtonSpec(label, icon, NrIconKind.Tonal, checked = inLibrary), onToggle, modifier, owner =
            owner)
    } else if (inLibrary) {
        NrIcon(NrIconSpec(icon, label), modifier.background(colors.overlay, NrShape.circle).padding(NrSpace.xs)
            .size(NrSize.iconMeta), tint = colors.onMedia)
    }
}

@Composable
internal fun ReadingProgressBar(readFraction: Float?, modifier: Modifier = Modifier, owner: NrAppearance =
    materialAppearance()) {
    val fraction = partialReadFraction(readFraction) ?: return
    val colors = owner.colors
    Box(modifier.fillMaxWidth().height(NrSpace.xs).background(colors.overlay)
        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) }) {
        Box(Modifier.fillMaxWidth(fraction).height(NrSpace.xs).background(colors.accentFill))
    }
}
