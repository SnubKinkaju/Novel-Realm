package com.novelrealm.mobile.feature.reader.passage.text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Which paragraph shows its quick reaction bar, opened by a double tap, and which one opened the full emoji picker.
 * Held above the paragraphs so that a single one is open at a time.
 */
@Stable
class ParagraphReactionsState {

    var reactionBarBlock by mutableStateOf<Int?>(null)
        private set

    var emojiPickerBlock by mutableStateOf<Int?>(null)
        private set

    fun openReactionBar(index: Int) {
        reactionBarBlock = index
    }

    fun closeReactionBar() {
        reactionBarBlock = null
    }

    fun openEmojiPicker(index: Int) {
        reactionBarBlock = null
        emojiPickerBlock = index
    }

    fun closeEmojiPicker() {
        emojiPickerBlock = null
    }
}

/** Switching the reactions off closes the bar or picker left open, and switching them on starts closed. */
@Composable
fun rememberParagraphReactionsState(reactionsShown: Boolean): ParagraphReactionsState =
    remember(reactionsShown) { ParagraphReactionsState() }
