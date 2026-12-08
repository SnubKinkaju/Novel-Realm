package com.novelrealm.mobile.feature.profile.quotes.grid

import com.novelrealm.mobile.core.data.account.memberMessage
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.profile.quotes.panel.QuoteTile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The spoiler marks the owner sets from the grid: the tiles of a quote change at once, and back on a failure. */
internal class QuoteSpoilers(
    private val scope: CoroutineScope,
    private val quotes: QuoteRepository,
    private val grid: QuoteGrid,
) {
    /** The owner marks a quote as a spoiler, or takes the mark back. */
    fun mark(tile: QuoteTile, spoiler: Boolean) {
        val quote = tile.quoteId ?: return

        marked(quote, spoiler)
        scope.launch {
            val result = quotes.markSpoiler(quote, spoiler)

            if (result is ApiResult.Error) {
                marked(quote, !spoiler)
                grid.change { it.copy(message = result.memberMessage()) }
            }
        }
    }

    private fun marked(quote: Long, spoiler: Boolean) {
        val mark = { tile: QuoteTile -> if (tile.quoteId == quote) tile.copy(spoiler = spoiler) else tile }

        grid.saved.change { items -> items.map(mark) }
        grid.published.change { items -> items.map(mark) }
        grid.change { it.copy(pinned = it.pinned?.let(mark)) }
    }
}
