package com.novelrealm.mobile.feature.quote.drafting

import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.quotecard.CardArchive
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import com.novelrealm.mobile.core.data.quotecard.QuoteCardStore

/** The keys of a card on this device: its passage's, and its quote's once the quote is kept. */
internal data class CardKeys(val passage: String, val quote: String?) {
    val current: String get() = quote ?: passage

    companion object {
        fun of(passage: CardPassage, quoteId: Long?) = CardKeys(
            QuoteCardStore.passageKey(passage.novelId, passage.chapter, passage.original),
            quoteId?.let(QuoteCardStore::quoteKey),
        )
    }
}

/**
 * The cards the forge may open on: the one of a process restored, the ones this device stored, and the one the server
 * keeps for the quote, made on another device.
 */
internal data class SeedSources(
    val restored: QuoteCard?,
    val byQuote: QuoteCard?,
    val byPassage: QuoteCard?,
    val archive: CardArchive,
    val server: QuoteCard? = null,
)

/** The cards the forge is given rather than finds here: [restored] with its process, [server] by its route. */
internal data class SeedGiven(val restored: QuoteCard?, val server: QuoteCard?)

/**
 * The card the forge opens on: the card of a process restored, else the card stored for the quote, else for the
 * passage, else the server's, else a new card on the last look and ratio, switched to 9:16 when the text fits there
 * only. A card stored is its draft when it has one, else the card saved.
 */
internal object CardSeed {
    fun seed(sources: SeedSources, fits: (QuoteCard, CardRatio) -> Boolean): QuoteCard {
        val known = sources.restored ?: sources.byQuote ?: sources.byPassage ?: sources.server

        if (known != null) return known

        val archive = sources.archive
        val look = archive.lastLook ?: CardLook(CardTemplateId.VOILE)
        val card = QuoteCard(look, archive.lastRatio ?: CardRatio.PORTRAIT)
        val story = card.ratio != CardRatio.STORY && !fits(card, card.ratio) && fits(card, CardRatio.STORY)

        return if (story) card.copy(ratio = CardRatio.STORY) else card
    }

    /** The card the forge opens on under [keys], its draft first, and the card saved there or on the server. */
    fun open(archive: CardArchive, keys: CardKeys, given: SeedGiven, fits: (QuoteCard, CardRatio) -> Boolean):
        Pair<QuoteCard, QuoteCard?> {
        val sources = SeedSources(given.restored, keys.quote?.let(archive::latest), archive.latest(keys.passage),
            archive, given.server)
        val kept = keys.quote?.let(archive.cards::get) ?: archive.cards[keys.passage] ?: given.server

        return seed(sources, fits) to kept
    }
}
