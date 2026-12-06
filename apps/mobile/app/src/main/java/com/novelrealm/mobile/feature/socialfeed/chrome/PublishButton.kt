package com.novelrealm.mobile.feature.socialfeed.chrome

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

/** « Publier », X's round button in the accent: it never shrinks, never fades and has no long press. */
@Composable
fun PublishButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = materialAppearance().colors

    FloatingActionButton(onClick, modifier.size(NrSize.field).semantics { contentDescription = "Publier" },
        shape = NrShape.circle, containerColor = colors.accentFill, contentColor = colors.onAccentFill) {
        Icon(Icons.Outlined.Edit, null, Modifier.size(NrSize.iconAction))
    }
}
