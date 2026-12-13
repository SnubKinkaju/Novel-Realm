package com.novelrealm.mobile.core.data.cardprint.printing

import android.util.LruCache
import com.novelrealm.mobile.core.data.cardprint.composition.CardComposition
import com.novelrealm.mobile.core.data.cardprint.composition.CardLayout
import com.novelrealm.mobile.core.data.cardprint.composition.CardPlan
import com.novelrealm.mobile.core.data.cardprint.composition.CardType
import com.novelrealm.mobile.core.data.cardprint.composition.CardWording
import com.novelrealm.mobile.core.data.cardprint.composition.CardWords
import com.novelrealm.mobile.core.data.cardprint.composition.paragraphPages

private const val STORY = "story"
private const val CACHE_COUNT = 8

/** How the text of a card fits it: on one card, over [Paged.count] cards, or not at all. */
internal sealed interface CardFit {
    /** Whether the whole text fits on one card in 9:16. */
    val storyFits: Boolean

    data object Fits : CardFit {
        override val storyFits = true
    }

    data class Paged(val count: Int, override val storyFits: Boolean) : CardFit

    data class Overflow(override val storyFits: Boolean) : CardFit
}

internal data class CardSetting(val letters: CardLettering, val plan: CardPlan, val words: CardWords, val fit: CardFit)

private data class SettingKey(val words: CardWords, val ink: Int, val template: String, val format: String,
    val type: CardType, val page: Int)

internal class CardTypesetter(private val fonts: CardFonts, private val wording: CardWording) {
    private val cache = LruCache<SettingKey, CardSetting>(CACHE_COUNT)

    fun set(frame: CardComposition, words: CardWords, ink: Int, page: Int): CardSetting {
        val key = SettingKey(words, ink, frame.template.id, frame.formatKey, frame.type, page)

        return synchronized(cache) { cache.get(key) } ?: measure(frame, words, ink, page).also {
            synchronized(cache) { cache.put(key, it) }
        }
    }

    /** Whether [words] fit on one card of [frame]. */
    fun fits(frame: CardComposition, words: CardWords, ink: Int): Boolean =
        CardLayout(frame, CardLettering(frame, fonts, ink, words)::measure).fit(words).fits

    private fun measure(frame: CardComposition, words: CardWords, ink: Int, page: Int): CardSetting {
        val letters = CardLettering(frame, fonts, ink, words)
        val layout = CardLayout(frame, letters::measure)
        val plan = layout.fit(words)

        if (plan.fits) return CardSetting(letters, plan, words, CardFit.Fits).aligned()

        val storyFits = frame.formatKey != STORY && fits(frame.with(STORY), words, ink)
        val pages = paragraphPages(words, layout, wording::page)

        return if (pages.isEmpty()) {
            CardSetting(letters, plan, words, CardFit.Overflow(storyFits)).aligned()
        } else {
            val index = page.coerceIn(0, pages.lastIndex)

            pageSetting(frame, ink, words.page(pages[index], wording.page(index + 1, pages.size)),
                CardFit.Paged(pages.size, storyFits))
        }
    }

    /** The [printed] words of one page, set alone on a card of [frame]. */
    private fun pageSetting(frame: CardComposition, ink: Int, printed: CardWords, fit: CardFit): CardSetting {
        val letters = CardLettering(frame, fonts, ink, printed)
        val plan = CardLayout(frame, letters::measure).fit(printed)

        return CardSetting(letters, plan, printed, fit).aligned()
    }
}

/** Aligns the group, then lays every block out now, so drawing on another thread never writes to the lettering. */
private fun CardSetting.aligned(): CardSetting = also { setting ->
    letters.alignGroup(plan.body.measure.lines)
    plan.blocks.forEach { setting.letters.layout(it.run) }
}
