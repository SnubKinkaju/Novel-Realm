package com.novelrealm.mobile.core.ui.composer

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

@Composable
fun ComposerPrompt(keptDraft: String?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().heightIn(min = NrSize.touch).clip(NrShape.pill)
        .border(NrLayout.hairline, colors.outline, NrShape.pill)
        .clickable(role = Role.Button, onClickLabel = "Écrire un commentaire", onClick = onOpen)
        .padding(horizontal = NrSpace.lg, vertical = NrSpace.sm),
        horizontalArrangement = Arrangement.spacedBy(NrSpace.md), verticalAlignment = Alignment.CenterVertically) {
        NrIcon(NrIconSpec(Icons.Outlined.ChatBubbleOutline, size = NrSize.iconMeta))
        Text(keptDraft?.takeIf(String::isNotBlank) ?: "Ajouter un commentaire…",
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 2,
            overflow = TextOverflow.Ellipsis)
    }
}
