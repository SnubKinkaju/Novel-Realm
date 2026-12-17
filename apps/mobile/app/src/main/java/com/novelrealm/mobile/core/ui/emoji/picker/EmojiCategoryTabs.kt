package com.novelrealm.mobile.core.ui.emoji.picker

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrEmojiGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.ui.emoji.palette.EmojiCategory

private val TabIconSize = NrEmojiGeometry.tabIcon
private val IndicatorWidth = NrEmojiGeometry.tabIndicator
private val IndicatorHeight = NrEmojiGeometry.underline

/** The categories as icon tabs of equal width; the label of each is its description, for TalkBack. */
@Composable
internal fun EmojiCategoryTabs(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().selectableGroup()) {
        EmojiCategory.entries.forEachIndexed { index, category ->
            CategoryTab(category, index == selected, { onSelect(index) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CategoryTab(category: EmojiCategory, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val tint by animateColorAsState(if (selected) colors.primary else colors.onSurfaceVariant, label = "tabTint")

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.height(NrSize.touch).selectable(selected, role = Role.Tab, onClick = onClick),
    ) {
        NrIcon(NrIconSpec(category.icon, stringResource(category.label)), Modifier.size(TabIconSize), tint = tint)

        if (selected) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .size(IndicatorWidth, IndicatorHeight)
                    .background(colors.primary, CircleShape),
            )
        }
    }
}
