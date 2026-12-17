package com.novelrealm.mobile.core.ui.composer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GifBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

@Immutable
data class ComposerContextContent(val icon: ImageVector, val title: String, val snippet: String? = null)

@Composable
fun ComposerContextBar(content: ComposerContextContent, onCancel: () -> Unit, modifier: Modifier = Modifier,
    owner: NrAppearance = materialAppearance()) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        NrIcon(NrIconSpec(content.icon, size = NrSize.iconMeta))
        Column(Modifier.weight(1f).padding(horizontal = NrSpace.sm)) {
            NrText(NrTextRole.Label, content.title)
            content.snippet?.takeIf(String::isNotBlank)?.let {
                NrText(NrTextRole.Inherit, it, options = NrTextOptions(color = owner.colors.inkMuted, maxLines = 1,
                        overflow = TextOverflow.Ellipsis))
            }
        }

        NrIconButton(NrIconButtonSpec(stringResource(R.string.common_cancel), Icons.Outlined.Close), onCancel,
            owner = owner)
    }
}

@Composable
internal fun FieldAffordances(onMention: (() -> Unit)?, onGif: (() -> Unit)?) {
    if (onMention != null) {
        NrIconButton(
            NrIconButtonSpec(stringResource(R.string.ui_composer_mention_description), Icons.Outlined.AlternateEmail),
            onMention)
    }

    if (onGif != null) NrIconButton(
        NrIconButtonSpec(stringResource(R.string.ui_composer_attach_gif_description), Icons.Outlined.GifBox), onGif)
}
