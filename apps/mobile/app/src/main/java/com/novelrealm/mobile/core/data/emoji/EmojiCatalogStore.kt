package com.novelrealm.mobile.core.data.emoji

import android.content.Context
import android.graphics.Paint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val CATALOG_ASSET = "emoji/emoji.tsv"

/**
 * The emoji of the picker, read once from the assets and kept in memory. The emoji2 picker of AndroidX is a View
 * without search and is not among the app's dependencies, so the app carries Unicode's list and filters it with the
 * fonts of the device.
 */
class EmojiCatalogStore(private val context: Context, private val ioDispatcher: CoroutineDispatcher) {

    private val lock = Mutex()
    private var cached: EmojiCatalog? = null

    suspend fun catalog(): EmojiCatalog = lock.withLock {
        cached ?: withContext(ioDispatcher) { load() }.also { cached = it }
    }

    private fun load(): EmojiCatalog {
        val paint = Paint()

        return context.assets.open(CATALOG_ASSET).bufferedReader().useLines { lines ->
            EmojiCatalog.parse(lines, paint::hasGlyph)
        }
    }
}
