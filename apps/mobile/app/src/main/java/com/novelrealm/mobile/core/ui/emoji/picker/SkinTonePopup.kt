package com.novelrealm.mobile.core.ui.emoji.picker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.ui.emoji.palette.EmojiChoice
import com.novelrealm.mobile.core.ui.emoji.reaction.rememberReactionPopupPosition

private val ToneCellSize = 44.dp
private val PopupShadow = 6.dp

/** The base emoji and its five skin tones, above the emoji pressed. */
@Composable
internal fun SkinTonePopup(choice: EmojiChoice, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val title = stringResource(R.string.ui_emoji_skin_tone_title)

    Popup(
        popupPositionProvider = rememberReactionPopupPosition(anchor = null),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shadowElevation = PopupShadow,
            modifier = Modifier.semantics { paneTitle = title },
        ) {
            Row(Modifier.padding(horizontal = NrSpace.xs)) {
                (listOf(choice.base) + choice.variants).forEach { variant ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(ToneCellSize)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = choice.name) { onPick(variant) },
                    ) {
                        Text(variant, style = EmojiGlyphStyle)
                    }
                }
            }
        }
    }
}
