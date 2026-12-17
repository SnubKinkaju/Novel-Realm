package com.novelrealm.mobile.core.designsystem.chip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

/** A row of independent pills, each one tap to switch, the switched ones filled. */
@Composable
fun NrTogglePills(pills: List<NrTogglePill>, onToggle: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(NrSpace.sm, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        pills.forEachIndexed { index, pill ->
            NrFilterChip(pill, { onToggle(index) })
        }
    }
}

@Composable
fun NrFilterChip(pill: NrTogglePill, onClick: () -> Unit, modifier: Modifier = Modifier,
    icon: ImageVector? = null) {
    val colors = materialAppearance().colors

    FilterChip(pill.on, onClick, { NrText(NrTextRole.Label, pill.label) },
        modifier.heightIn(min = NrSize.touch), shape = NrShape.pill,
        leadingIcon = icon?.let { { NrIcon(NrIconSpec(it, size = FilterChipDefaults.IconSize)) } },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.accentSoft,
            selectedLabelColor = colors.ink, labelColor = colors.inkMuted),
        border = FilterChipDefaults.filterChipBorder(true, pill.on, borderColor = colors.outline))
}

/** A pill that adds something or leaves it out. */
data class NrTogglePill(val label: String, val on: Boolean)
