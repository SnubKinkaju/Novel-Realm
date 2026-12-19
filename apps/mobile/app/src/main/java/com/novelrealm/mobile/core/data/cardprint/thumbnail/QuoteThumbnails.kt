package com.novelrealm.mobile.core.data.cardprint.thumbnail

import android.graphics.Bitmap
import android.util.LruCache
import com.novelrealm.mobile.core.data.cardprint.artwork.CardArtwork
import com.novelrealm.mobile.core.data.cardprint.drafting.SceneSet
import com.novelrealm.mobile.core.data.cardprint.drafting.SceneText
import com.novelrealm.mobile.core.data.cardprint.export.CardExporter
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.quotecard.CardArchive
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardMediaRepository
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.CardShipment
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.PictureSource
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import com.novelrealm.mobile.core.data.quotecard.QuoteCardStore
import com.novelrealm.mobile.core.network.resolveImageUrl
import java.io.IOException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A card to print: [width] in pixels, which a shipment at full size ignores; [quoteId] finds the card the owner
 * designed on this device; [format] replaces the format of the card, for the tiles. [design] is the card the server
 * keeps, drawn on the photo at [photoUrl] when it has one.
 */
data class ThumbnailRequest(
    val passage: CardPassage,
    val width: Int,
    val signature: String?,
    val quoteId: Long? = null,
    val format: String? = null,
    val design: QuoteCard? = null,
    val photoUrl: String? = null,
)

/** A print includes the reader's signature, which disappears when the author leaves. */
internal data class ThumbnailKey(val locale: String, val card: QuoteCard, val request: ThumbnailRequest)

/**
 * Prints quote cards as their authors designed them. The owner's cards are the ones they saved on this device, else
 * the ones the server keeps, else a card on their last look; a visitor sees the server's card, else the default card
 * on the novel's cover. One card prints at a time, and the latest cards, covers and photos stay in memory.
 */
class QuoteThumbnails internal constructor(
    private val media: CardMediaRepository,
    private val store: QuoteCardStore?,
) {
    private val printing = Mutex()
    private var scenes: LocalizedScenes? = null
    private val cards = object : LruCache<ThumbnailKey, Bitmap>(CARD_CACHE_BYTES) {
        override fun sizeOf(key: ThumbnailKey, value: Bitmap) = value.byteCount
    }

    private val covers = LruCache<String, Bitmap>(COVER_CACHE_COUNT)

    suspend fun print(request: ThumbnailRequest): Bitmap? = printing.withLock {
        val set = scenes() ?: return null
        val card = design(request)
        val locale = media.resources.configuration.locales.toLanguageTags()
        val key = ThumbnailKey(locale, card, request)

        cards[key]?.let { return it }

        val text = SceneText(request.passage, request.signature)
        val pictures = pictures(request, card, full = false)

        media.prepare {
            set.show(pictures.first, pictures.second)
            set.print(card, text, request.width, request.format)
        }.also { cards.put(key, it) }
    }

    /** Every page of the card at its full size, and the words that travel beside them, ready to send. */
    suspend fun shipment(request: ThumbnailRequest): CardShipment? = printing.withLock {
        val set = scenes() ?: return null
        val card = design(request)
        val text = SceneText(request.passage, request.signature)
        val pictures = pictures(request, card, full = true)
        val pages = media.prepare {
            set.show(pictures.first, pictures.second)
            set.pages(card, text)
        }

        CardShipment(pages, request.passage.chapter, CardExporter.caption(card, text, set.wording))
    }

    /**
     * The ratio each card of [requests] prints at, null for a missing one, read without printing, so that its place
     * can wait for it.
     */
    suspend fun ratios(requests: List<ThumbnailRequest?>): List<CardRatio?> {
        val archive = archive()

        return requests.map { request -> request?.let { designIn(archive, it).ratio } }
    }

    /** The card the owner saved for the quote, else the server's, else a new card on their last look. */
    private suspend fun design(request: ThumbnailRequest): QuoteCard = designIn(archive(), request)

    private fun designIn(archive: CardArchive?, request: ThumbnailRequest): QuoteCard {
        val stored = request.quoteId?.let { archive?.cards?.get(QuoteCardStore.quoteKey(it)) }

        return thumbnailCard(stored ?: request.design, archive?.lastLook)
    }

    /**
     * The cover of the passage and the photo the card shows, when it has one: the one on this device, else the one the
     * server keeps; [full] for the pages sent at their full size.
     */
    private suspend fun pictures(request: ThumbnailRequest, card: QuoteCard, full: Boolean): Pair<Bitmap?, Bitmap?> {
        val onPhoto = card.picture.source == PictureSource.PHOTO
        val local = store?.takeIf { onPhoto }?.let { CardArtwork(media, it.photos).photo(card.picture)?.bitmap }
        val remote = request.photoUrl?.takeIf { onPhoto && local == null }?.let { picture(it, full) }

        return request.passage.cover?.let { picture(it, full) } to (local ?: remote)
    }

    private suspend fun archive(): CardArchive? = store?.let {
        try {
            media.prepare { it.open() }
        } catch (_: IOException) {
            null
        }
    }

    /**
     * A thumbnail is a few hundred pixels wide: a picture enlarged to 1920 pixels for it gave no detail, and cost a
     * decode of 50 to 90 ms on the printing path, 11 to 15 MB, and a collection. Only the full pages take one.
     */
    private suspend fun picture(url: String, full: Boolean): Bitmap? {
        val resolved = resolveImageUrl(url) ?: return null
        val key = if (full) "$resolved$FULL_SIZE" else resolved

        return covers.get(key) ?: media.image(resolved, enlarge = full)?.also { covers.put(key, it) }
    }

    /**
     * The scenes in the app's current language. The printer outlives a change of language, its ViewModel surviving the
     * recreation, so scenes worded in the former language are made again rather than kept.
     */
    private suspend fun scenes(): SceneSet? {
        val resources = media.resources
        val locale = resources.configuration.locales.toLanguageTags()

        scenes?.takeIf { it.locale == locale }?.let { return it.set }

        return try {
            media.prepare { SceneSet(resources) }.also { scenes = LocalizedScenes(locale, it) }
        } catch (_: IOException) {
            null
        }
    }

    private class LocalizedScenes(val locale: String, val set: SceneSet)

    companion object {
        private const val CARD_CACHE_BYTES = 16 * 1024 * 1024
        private const val FULL_SIZE = "#full"
        private const val COVER_CACHE_COUNT = 8

        /** The printer of a profile; [account] is the owner's, whose own cards apply, and null for a visitor. */
        fun create(media: CardMediaRepository, account: String?) =
            QuoteThumbnails(media, account?.let { media.cards(it) })
    }
}

/** The card a tile prints: the one the owner designed, else a new card on their last look, else on Voile. */
internal fun thumbnailCard(stored: QuoteCard?, lastLook: CardLook?): QuoteCard =
    stored ?: QuoteCard(look = lastLook ?: CardLook(CardTemplateId.VOILE))
