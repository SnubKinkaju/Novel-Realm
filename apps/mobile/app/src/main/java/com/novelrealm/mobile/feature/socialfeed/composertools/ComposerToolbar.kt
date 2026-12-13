package com.novelrealm.mobile.feature.socialfeed.composertools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.field.NrBudgetSpec
import com.novelrealm.mobile.core.designsystem.field.NrCharacterRing
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Opacity
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

/**
 * The one bar of tools above the keyboard, each an icon over its word since a picture alone would not say it, then the
 * character ring. A tool that cannot apply is dimmed; « Spoiler » stays pressed, in the accent, while it is on.
 */
@Composable
fun ComposerToolbar(tools: ComposerTools, length: Int, limit: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = NrLayout.hairline, color = materialAppearance().colors.outline)
        Row(Modifier.fillMaxWidth().padding(horizontal = NrSpace.md, vertical = NrSpace.xs),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
            ToolButton(Tool(stringResource(com.novelrealm.mobile.R.string.feed_tool_photo_label),
                Icons.Outlined.Image, tools.photo), tools.onPhoto)
            ToolButton(Tool(stringResource(com.novelrealm.mobile.R.string.feed_tool_card_label),
                Icons.Outlined.FormatQuote, tools.card), tools.onCard)
            ToolButton(Tool(stringResource(com.novelrealm.mobile.R.string.feed_tool_novel_label),
                Icons.AutoMirrored.Outlined.MenuBook, tools.novel), tools.onNovel)
            ToolButton(Tool(stringResource(com.novelrealm.mobile.R.string.feed_tool_spoiler_label),
                Icons.Outlined.VisibilityOff, on = tools.spoiler), tools.onSpoiler)
            Spacer(Modifier.weight(1f))
            NrCharacterRing(NrBudgetSpec(length, limit))
        }
    }
}

/**
 * What the composer's tools may do now, and what each does: « Photo », « Carte », « Roman », and the « Spoiler »
 * toggle, [spoiler] while the member declares the post one.
 */
data class ComposerTools(
    val photo: Boolean,
    val card: Boolean,
    val novel: Boolean,
    val spoiler: Boolean,
    val onPhoto: () -> Unit,
    val onCard: () -> Unit,
    val onNovel: () -> Unit,
    val onSpoiler: () -> Unit,
)

/** A tool of the bar: its word, its icon, whether it applies now, and for a toggle whether it is [on]. */
private data class Tool(val label: String, val icon: ImageVector, val enabled: Boolean = true, val on: Boolean? = null)

@Composable
private fun ToolButton(tool: Tool, onClick: () -> Unit) {
    val colors = materialAppearance().colors
    val on = tool.on == true
    val tint = if (on) colors.accentInk else colors.ink
    val action = if (tool.on == null) {
        Modifier.clickable(enabled = tool.enabled, role = Role.Button, onClick = onClick)
    } else {
        Modifier.toggleable(on, enabled = tool.enabled, role = Role.Switch) { onClick() }
    }

    val pressed = if (on) Modifier.background(colors.accentSoft) else Modifier

    Column(Modifier.heightIn(min = NrSize.field).widthIn(min = NrSize.field).clip(NrShape.medium).then(pressed)
        .then(action).alpha(if (tool.enabled) 1f else Opacity.disabledInk).padding(horizontal = NrSpace.sm),
        verticalArrangement = Arrangement.spacedBy(NrSpace.hair, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(tool.icon, null, Modifier.size(NrSize.iconInline), tint)
        Text(tool.label, color = tint, style = MaterialTheme.typography.labelSmall)
    }
}
