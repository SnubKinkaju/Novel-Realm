package com.novelrealm.mobile.core.ui.emoji.palette

import androidx.compose.runtime.Immutable

/** The six emoji of a reader who has not reacted yet, the API's `QUICK_EMOJIS`. */
val DefaultReactions: List<String> = listOf("❤️", "😂", "🤯", "😭", "🔥", "😱")

/** The emoji of the quick bar. */
const val QUICK_REACTION_COUNT = 6

/**
 * One emoji of a picker. [emoji] is what is shown and sent, with the skin tone the reader chose; [base] is the emoji
 * without tone, and [variants] its tones, empty when it has none.
 */
@Immutable
data class EmojiChoice(
    val emoji: String,
    val base: String = emoji,
    val variants: List<String> = emptyList(),
    val name: String = emoji,
)

/** The emoji a query found, best first. */
@Immutable
data class EmojiSearchResults(val query: String = "", val choices: List<EmojiChoice> = emptyList())

/** What the pickers tell the owner of the palette: a reaction put, a skin tone chosen, a query typed. */
@Immutable
data class ReactionPaletteEvents(
    val onUse: (emoji: String) -> Unit = {},
    val onTone: (base: String, variant: String) -> Unit = { _, _ -> },
    val onSearch: (query: String) -> Unit = {},
)

/**
 * Everything the reaction pickers show: the reader's emoji, most used first, the catalog by [EmojiCategory] (without
 * the frequent ones, in the order of the categories, empty while it loads) and the results of the last query.
 */
@Immutable
data class ReactionPalette(
    val frequent: List<EmojiChoice> = DefaultReactions.map(::EmojiChoice),
    val categories: List<List<EmojiChoice>> = emptyList(),
    val results: EmojiSearchResults = EmojiSearchResults(),
    val names: Map<String, String> = emptyMap(),
    val events: ReactionPaletteEvents = ReactionPaletteEvents(),
) {
    fun nameOf(emoji: String): String = names[emoji] ?: emoji

    fun page(category: EmojiCategory): List<EmojiChoice> =
        if (category == EmojiCategory.Frequent) frequent else categories.getOrNull(category.ordinal - 1).orEmpty()
}

/** An emoji put on a message or a passage, by how many readers, and whether the reader is among them. */
@Immutable
data class ReactionCount(val emoji: String, val count: Long, val mine: Boolean)

/**
 * What a reaction is put on: the reactions it has, and what to do with an emoji picked. Picking an emoji the reader
 * already put removes it, as the server toggles. In [tally] mode the quick bar shows the reactions of the target first,
 * with their counts.
 */
@Immutable
data class ReactionTarget(
    val reactions: List<ReactionCount> = emptyList(),
    val tally: Boolean = false,
    val onPick: (emoji: String) -> Unit,
) {
    val selected: Set<String> get() = reactions.filter { it.mine }.mapTo(mutableSetOf()) { it.emoji }
}
