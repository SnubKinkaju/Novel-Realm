package com.novelrealm.mobile.core.ui.composer

import com.novelrealm.mobile.core.ui.emoji.palette.EmojiChoice
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPalette
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickEmojiRowTest {

    @Test
    fun offersTheSixEmojiTheReaderUsesMostInTheirOrder() {
        val palette = ReactionPalette(frequent = listOf("🫡", "😂", "❤️", "🔥", "😭", "🤯", "😱").map(::EmojiChoice))

        assertEquals(listOf("🫡", "😂", "❤️", "🔥", "😭", "🤯"), quickEmoji(palette))
    }

    @Test
    fun aReaderWhoNeverReactedGetsTheDefaultReactions() {
        assertEquals(listOf("❤️", "😂", "🤯", "😭", "🔥", "😱"), quickEmoji(ReactionPalette()))
    }
}
