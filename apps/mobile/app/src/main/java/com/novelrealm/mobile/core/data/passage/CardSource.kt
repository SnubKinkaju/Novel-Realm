package com.novelrealm.mobile.core.data.passage

import com.novelrealm.client.model.CreateQuoteRequest
import com.novelrealm.client.model.QuoteResponse
import com.novelrealm.mobile.core.data.carddesign.toCard
import com.novelrealm.mobile.core.data.quotecard.QuoteCard

/**
 * Where a quote card comes from: a quote already kept ([quoteId], and [postId] once published), or a selection of the
 * reader, whose quote the card editor keeps itself from [chapterId] and [anchor]. [design] is the card the server
 * keeps for the quote, drawn on the photo at [photoUrl] when it has one.
 */
data class CardSource(
    val passage: CardPassage,
    val quoteId: Long? = null,
    val postId: Long? = null,
    val chapterId: Long? = null,
    val anchor: CreateQuoteRequest? = null,
    val design: QuoteCard? = null,
    val photoUrl: String? = null,
) {
    companion object {
        fun of(quote: QuoteResponse) = CardSource(CardPassage.from(quote), quote.id, quote.publishedPostId,
            design = quote.card?.design?.toCard(), photoUrl = quote.card?.photoUrl)
    }
}
