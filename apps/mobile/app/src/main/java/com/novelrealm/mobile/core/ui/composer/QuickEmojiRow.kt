package com.novelrealm.mobile.core.ui.composer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.ui.emoji.palette.QUICK_REACTION_COUNT
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPalette
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionTarget
import com.novelrealm.mobile.core.ui.emoji.picker.EmojiPickerSheet

/** The emoji of the composer's quick row: the reader's most used reactions, the same order as the quick bar. */
internal fun quickEmoji(palette: ReactionPalette): List<String> =
    palette.frequent.take(QUICK_REACTION_COUNT).map { it.emoji }

/**
 * The reader's most used emoji, each inserted at the caret by a tap, then « + » towards the full picker, kept in view
 * while the emoji scroll when the row is short. Inserting text is not reacting: it leaves the ranking of the reactions
 * alone, so the row never reorders under the finger.
 */
@Composable
internal fun QuickEmojiRow(palette: ReactionPalette, onInsert: (String) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberNrHaptics()
    var picking by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Row(Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState())) {
            quickEmoji(palette).forEach { emoji ->
                EmojiKey(emoji) {
                    haptics.tick()
                    onInsert(emoji)
                }
            }
        }

        NrIconButton(NrIconButtonSpec(stringResource(R.string.ui_composer_more_emoji_description), Icons.Rounded.Add),
            onClick = { picking = true })
    }

    if (picking) {
        val close = { picking = false }
        val inserting = palette.copy(events = palette.events.copy(onUse = {}))

        EmojiPickerSheet(inserting, ReactionTarget(onPick = { emoji ->
            close()
            onInsert(emoji)
        }), onDismiss = close)
    }
}

@Composable
private fun EmojiKey(emoji: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(NrSize.touch)
            .clickable(role = Role.Button,
                onClickLabel = stringResource(R.string.ui_composer_insert_description, emoji), onClick = onClick),
    ) { NrText(NrTextRole.Section, emoji) }
}
