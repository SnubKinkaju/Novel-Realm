package com.novelrealm.mobile.core.designsystem.chart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

/** One figure of a dashboard: the number large, its label small under it. */
@Composable
fun NrStatFigure(stat: NrStat, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}.padding(vertical = NrSpace.sm),
        verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
            stat.icon?.let { Icon(it, null, Modifier.size(NrSize.iconAction), tint = stat.tint) }
            Text(stat.value, style = MaterialTheme.typography.headlineMedium)
        }

        NrText(NrTextRole.Meta, stat.label)
    }
}

/** A figure and what it counts, such as "128" over "Chapitres lus"; [icon] stands before the figure, in [tint]. */
data class NrStat(val value: String, val label: String, val icon: ImageVector? = null,
    val tint: Color = Color.Unspecified)
