package com.novelrealm.mobile.core.data.quotecard

import kotlinx.serialization.Serializable

/**
 * Everything the forge keeps on this device for one account: the cards saved by key (`quote/<id>`, or `passage/<hash>`
 * until the quote exists), the drafts not saved yet under the same keys, the looks saved newest first, the last look
 * and ratio a new card starts from, whether the first-run hint was shown, and what the server last received of each
 * saved card.
 */
@Serializable
data class CardArchive(
    val schema: Int = QuoteCard.SCHEMA,
    val lastLook: CardLook? = null,
    val lastRatio: CardRatio? = null,
    val looks: List<CardLook> = emptyList(),
    val hinted: Boolean = false,
    val cards: Map<String, QuoteCard> = emptyMap(),
    val drafts: Map<String, QuoteCard> = emptyMap(),
    val pushed: Map<String, CardPush> = emptyMap(),
) {
    fun photos(): Set<String> = (cards.values + drafts.values).mapNotNull { it.picture.photo }.toSet()

    /** The card the forge resumes under [key]: its draft, else the card saved. */
    fun latest(key: String): QuoteCard? = drafts[key] ?: cards[key]

    companion object {
        const val MAX_LOOKS = 12
    }
}

/** What the server last received of a card: the [design] hash of the card, and the [photo] it draws on, if any. */
@Serializable
data class CardPush(val design: Int, val photo: String? = null)
