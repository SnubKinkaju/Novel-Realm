package com.novelrealm.mobile.feature.messages.reaction

import com.novelrealm.mobile.core.data.emoji.EmojiEntry
import com.novelrealm.mobile.core.data.emoji.EmojiGroup
import com.novelrealm.mobile.core.data.emoji.EmojiSearchResult
import com.novelrealm.mobile.core.data.emoji.ReactionPaletteSnapshot
import com.novelrealm.mobile.core.ui.emoji.palette.EmojiChoice
import com.novelrealm.mobile.core.ui.emoji.palette.EmojiSearchResults
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPalette
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPaletteEvents

/** The catalog and the reader's emoji, and the results of the query typed in the picker. */
data class ReactionPaletteUiState(
    val snapshot: ReactionPaletteSnapshot = ReactionPaletteSnapshot(),
    val search: EmojiSearchResult = EmojiSearchResult(),
)

/** The palette the pickers draw, each emoji with the skin tone the reader chose for it. */
internal fun ReactionPaletteUiState.toPalette(events: ReactionPaletteEvents): ReactionPalette {
    val tones = snapshot.tones
    val choice = { entry: EmojiEntry -> entry.toChoice(tones) }
    val defaults = ReactionPalette()

    return ReactionPalette(
        frequent = snapshot.frequent.map(choice).ifEmpty { defaults.frequent },
        categories = EmojiGroup.entries.map { group -> snapshot.groups[group].orEmpty().map(choice) },
        results = EmojiSearchResults(search.query, search.entries.map(choice)),
        names = snapshot.groups.values.flatten().flatMap { entry ->
            (listOf(entry.emoji) + entry.variants).map { it to entry.name }
        }.toMap(),
        events = events,
    )
}

private fun EmojiEntry.toChoice(tones: Map<String, String>) =
    EmojiChoice(emoji = tones[emoji] ?: emoji, base = emoji, variants = variants, name = name)
