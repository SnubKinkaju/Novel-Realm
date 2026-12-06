package com.novelrealm.mobile.core.ui.emoji.reaction

import com.novelrealm.mobile.core.ui.emoji.palette.EmojiChoice
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionCount
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPalette
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionTarget
import org.junit.Assert.assertEquals
import org.junit.Test

private val PALETTE = ReactionPalette(frequent = listOf("🫡", "😂", "❤️", "🔥", "😭", "🤯", "😱").map(::EmojiChoice))

class QuickReactionBarTest {

    @Test
    fun showsTheSixMostUsedAndMarksTheReaderOwn() {
        val target = ReactionTarget(reactions = listOf(ReactionCount("😂", 3, mine = true)), onPick = {})

        val slots = quickSlots(PALETTE, target)

        assertEquals(listOf("🫡", "😂", "❤️", "🔥", "😭", "🤯"), slots.map { it.emoji })
        assertEquals(listOf("😂"), slots.filter { it.mine }.map { it.emoji })
    }

    @Test
    fun inTallyModeListsTheReactionsOfTheTargetFirstWithTheirCounts() {
        val reactions = listOf(ReactionCount("🔥", 4, mine = false), ReactionCount("🎉", 1, mine = true))
        val target = ReactionTarget(reactions = reactions, tally = true, onPick = {})

        val slots = quickSlots(PALETTE, target)

        assertEquals(listOf("🔥", "🎉", "🫡", "😂", "❤️", "😭"), slots.map { it.emoji })
        assertEquals(listOf(4L, 1L, null, null, null, null), slots.map { it.count })
    }
}
