package com.novelrealm.mobile.feature.profile.quotes.grid

import com.novelrealm.mobile.core.data.cardprint.thumbnail.QuoteThumbnails
import com.novelrealm.mobile.core.data.cardprint.thumbnail.ThumbnailRequest
import com.novelrealm.mobile.feature.profile.quotes.panel.ProfileQuotesAction
import com.novelrealm.mobile.feature.profile.quotes.panel.cardKey
import com.novelrealm.mobile.feature.profile.quotes.panel.reprinting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Every tile of the grid has the same shape, the pinned one included, whatever format the owner chose for the card
 * itself.
 */
private const val TILE_FORMAT = "portrait"

/**
 * The printed cards of the grid: each prints when its tile shows and is forgotten when it leaves. [signature] signs
 * them; [owner] prints the owner's own cards, as saved on this device.
 */
internal class QuotePrints(
    private val scope: CoroutineScope,
    private val thumbnails: QuoteThumbnails,
    private val grid: QuoteGrid,
    private val signature: String?,
    private val owner: Boolean,
) {
    private val prints = mutableMapOf<String, Job>()
    private val shown = mutableMapOf<String, ProfileQuotesAction.Print>()

    fun print(action: ProfileQuotesAction.Print) {
        val key = cardKey(action.tile, action.pinned)
        val state = grid.state.value
        val known = key in prints || key in state.cards || key in state.unprinted

        shown[key] = action

        if (action.tile.spoilerHidden || known) return

        val tile = action.tile
        val request = ThumbnailRequest(tile.passage, action.width, signature, tile.quoteId.takeIf { owner },
            TILE_FORMAT, tile.design, tile.photoUrl)
        prints[key] = scope.launch {
            val card = thumbnails.print(request)

            grid.change {
                if (card == null) it.copy(unprinted = it.unprinted + key) else it.copy(cards = it.cards + (key to card))
            }
        }
    }

    fun forget(key: String) {
        shown.remove(key)
        prints.remove(key)?.cancel()
        grid.change { it.copy(cards = it.cards - key) }
    }

    /** The card of [quote] changed on this device: its tiles on screen print again, the old prints dropped. */
    fun reprint(quote: Long) {
        val stale = shown.filterValues { it.tile.quoteId == quote }

        stale.keys.forEach { prints.remove(it)?.cancel() }
        grid.change { it.reprinting(stale.keys) }
        stale.values.forEach(::print)
    }
}
