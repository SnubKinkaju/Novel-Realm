package com.novelrealm.mobile.core.data.carddesign

import com.novelrealm.client.model.QuoteCardDesign
import com.novelrealm.client.model.QuoteCardResponse
import com.novelrealm.mobile.core.data.quotecard.CardArchive
import com.novelrealm.mobile.core.data.quotecard.CardPush
import com.novelrealm.mobile.core.data.quotecard.PictureSource
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import com.novelrealm.mobile.core.data.quotecard.QuoteCardStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.WriteFate
import com.novelrealm.mobile.core.network.isTransient
import com.novelrealm.mobile.core.network.writeFate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The server's side of the card designs: the design of a quote's card, then the photo it draws on. */
interface CardDesignServer {
    suspend fun saveCard(quoteId: Long, design: QuoteCardDesign): ApiResult<QuoteCardResponse>

    suspend fun uploadCardPhoto(quoteId: Long, jpeg: ByteArray): ApiResult<QuoteCardResponse>
}

/** This device's side: the cards of the signed-in member, what the server holds of each, and a photo as a JPEG. */
interface CardDesignDevice {
    suspend fun archive(): CardArchive?

    suspend fun pushed(key: String, push: CardPush)

    suspend fun photo(id: String): ByteArray?
}

/**
 * Gives the server the cards the member saves, so that every member prints them as their author made them: the
 * design, then the photo when the card draws on one it does not hold yet. A card the server already has is not sent
 * again. A refusal is final, so the card is not offered again until it changes; a lost connection stops the sending,
 * and the next start of the app sends what is left.
 */
class CardDesignRepository(
    private val server: CardDesignServer,
    private val device: CardDesignDevice,
    private val scope: CoroutineScope,
) {
    private val sending = Mutex()

    /** Sends every saved card the server lacks, at each sign-in: the cards are those of the member signed in. */
    fun start(signedIn: Flow<Boolean>) {
        scope.launch {
            signedIn.collect { if (it) backfill() }
        }
    }

    /** Sends [card] in the scope of the application, so that leaving La Forge never stops it. */
    fun launch(quoteId: Long, card: QuoteCard) {
        scope.launch { push(quoteId, card) }
    }

    /** True once the server holds [card], or refused it for good. */
    suspend fun push(quoteId: Long, card: QuoteCard): Boolean = sending.withLock { send(quoteId, card) }

    /** Sends the card saved for this quote, if the server lacks it: a post must show the card on screen. */
    suspend fun ensure(quoteId: Long) {
        device.archive()?.cards?.get(QuoteCardStore.quoteKey(quoteId))?.let { push(quoteId, it) }
    }

    suspend fun backfill() {
        sending.withLock {
            val cards = device.archive()?.cards.orEmpty()

            for ((key, card) in cards) {
                val quoteId = key.takeIf { it.startsWith(QUOTE_PREFIX) }?.removePrefix(QUOTE_PREFIX)?.toLongOrNull()

                if (quoteId != null && !send(quoteId, card)) return
            }
        }
    }

    private suspend fun send(quoteId: Long, card: QuoteCard): Boolean {
        val last = device.archive()?.pushed?.get(QuoteCardStore.quoteKey(quoteId))
        val hash = designHash(card)

        return last?.design == hash || sendDesign(quoteId, card, CardPush(hash, last?.photo))
    }

    /** Sends the design of [card], whose hash [pushed] holds beside the photo the server held before. */
    private suspend fun sendDesign(quoteId: Long, card: QuoteCard, pushed: CardPush): Boolean {
        val key = QuoteCardStore.quoteKey(quoteId)
        val photo = card.picture.photo?.takeIf { card.picture.source == PictureSource.PHOTO }
        val held = pushed.photo?.takeIf { photo != null }
        val design = server.saveCard(quoteId, card.toDesign())

        return when {
            design is ApiResult.Error && design.writeFate != WriteFate.Delivered ->
                settled(design) { device.pushed(key, pushed) }
            photo == null || photo == held -> true.also { device.pushed(key, pushed.copy(photo = held)) }
            else -> sendPhoto(quoteId, photo) { sent ->
                device.pushed(key, pushed.copy(photo = if (sent) photo else held))
            }
        }
    }

    private suspend fun sendPhoto(quoteId: Long, photo: String, record: suspend (Boolean) -> Unit): Boolean {
        val bytes = device.photo(photo) ?: return true.also { record(false) }

        return when (val result = server.uploadCardPhoto(quoteId, bytes)) {
            is ApiResult.Success -> true.also { record(true) }
            is ApiResult.Error -> settled(result) { record(result.writeFate == WriteFate.Delivered) }
        }
    }

    companion object {
        private const val QUOTE_PREFIX = "quote/"

        /** The hash a card is known by from one start of the app to the next, unlike [QuoteCard.hashCode]. */
        fun designHash(card: QuoteCard): Int =
            QuoteCardStore.json.encodeToString(QuoteCard.serializer(), card).hashCode()
    }
}

/**
 * A refusal of the server is final, so it is recorded and the card is not offered again until it changes; a failure
 * for now, by [writeFate], stops the sending, to try later. An answer that did not decode means the server has it.
 */
private suspend fun settled(error: ApiResult.Error, record: suspend () -> Unit): Boolean {
    val final = !error.isTransient

    if (final) record()

    return final
}
