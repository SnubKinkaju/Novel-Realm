package com.novelrealm.mobile.core.designsystem.badge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

@Composable
fun NrBadge(badge: NrBadgeSpec, modifier: Modifier = Modifier, owner: NrAppearance = materialAppearance()) {
    val unread = stringResource(R.string.common_unread_state)

    when (badge) {
        is NrBadgeSpec.Dot -> Box(
            modifier.clearAndSetSemantics { contentDescription = badge.description ?: unread }.size(NrSpace.sm)
                .background(if (badge.muted) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary, NrShape.circle),
        )
        is NrBadgeSpec.Count -> badge.display()?.let { owner.BadgeLabel(it, badge.description, true, modifier) }
        is NrBadgeSpec.Status -> owner.BadgeLabel(badge.label, badge.label, false, modifier)
    }
}

@Composable
private fun NrAppearance.BadgeLabel(label: String, description: String, accented: Boolean, modifier: Modifier =
    Modifier) {
    val colors = this.colors
    val scheme = MaterialTheme.colorScheme
    Text(
        text = label,
        modifier = modifier.clearAndSetSemantics { contentDescription = description }
            .background(if (accented) colors.accentSoft else scheme.surfaceVariant, NrShape.small)
            .padding(horizontal = NrSpace.sm, vertical = NrSpace.hair),
        color = if (accented) scheme.primary else scheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
    )
}
