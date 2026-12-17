package com.novelrealm.mobile.feature.socialfeed.composertools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.button.NrToolButton
import com.novelrealm.mobile.core.designsystem.button.NrToolSpec
import com.novelrealm.mobile.core.designsystem.field.NrBudgetSpec
import com.novelrealm.mobile.core.designsystem.field.NrCharacterRing
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider

/**
 * The one bar of tools above the keyboard, each an icon over its word since a picture alone would not say it, then the
 * character ring. A tool that cannot apply is dimmed; « Spoiler » stays pressed, in the accent, while it is on.
 */
@Composable
fun ComposerToolbar(tools: ComposerTools, length: Int, limit: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        NrDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = NrSpace.md, vertical = NrSpace.xs),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
            NrToolButton(NrToolSpec(stringResource(com.novelrealm.mobile.R.string.feed_tool_photo_label),
                Icons.Outlined.Image, tools.photo), tools.onPhoto)
            NrToolButton(NrToolSpec(stringResource(com.novelrealm.mobile.R.string.feed_tool_card_label),
                Icons.Outlined.FormatQuote, tools.card), tools.onCard)
            NrToolButton(NrToolSpec(stringResource(com.novelrealm.mobile.R.string.feed_tool_novel_label),
                Icons.AutoMirrored.Outlined.MenuBook, tools.novel), tools.onNovel)
            NrToolButton(NrToolSpec(stringResource(com.novelrealm.mobile.R.string.feed_tool_spoiler_label),
                Icons.Outlined.VisibilityOff, checked = tools.spoiler), tools.onSpoiler)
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
