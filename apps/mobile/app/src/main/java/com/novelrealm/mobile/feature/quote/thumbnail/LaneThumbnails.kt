package com.novelrealm.mobile.feature.quote.thumbnail

import android.graphics.Bitmap
import android.util.LruCache
import com.novelrealm.mobile.core.data.cardprint.drafting.SceneSet
import com.novelrealm.mobile.core.data.cardprint.drafting.SceneText
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import kotlin.math.roundToInt

private const val THUMB_HEIGHT = 160
private const val CACHE_BYTES = 8 * 1024 * 1024

/** One look of the template strip, printed with the reader's text, cover and tint. */
internal data class LaneThumb(val look: CardLook, val bitmap: Bitmap?, val saved: Boolean)

private data class ThumbKey(val card: QuoteCard, val cover: Int, val photo: Int)

/** Prints the strip of the template tool, keeping the prints of the looks that did not change. */
internal class LaneThumbnails(private val scenes: SceneSet) {
    private val prints = object : LruCache<ThumbKey, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: ThumbKey, value: Bitmap) = value.byteCount
    }

    fun strip(card: QuoteCard, text: SceneText, saved: List<CardLook>): List<LaneThumb> {
        val looks = SceneSet.looks(card.look, saved)
        val templates = looks.size - saved.size

        return looks.mapIndexed { index, look ->
            LaneThumb(look, print(card.copy(look = look), text), index >= templates)
        }
    }

    private fun print(card: QuoteCard, text: SceneText): Bitmap {
        val pictures = scenes.pictures
        val key = ThumbKey(card, System.identityHashCode(pictures.cover), System.identityHashCode(pictures.photo))
        val format = scenes.catalogue.formats.getValue(card.ratio.key)
        val width = (THUMB_HEIGHT * format.width.toFloat() / format.height).roundToInt()

        return prints[key] ?: scenes.print(card, text, width).also { prints.put(key, it) }
    }
}
