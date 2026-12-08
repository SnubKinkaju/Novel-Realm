package com.novelrealm.mobile.core.data.carddesign

import com.novelrealm.mobile.core.data.quotecard.CardArchive
import com.novelrealm.mobile.core.data.quotecard.CardMediaRepository
import com.novelrealm.mobile.core.data.quotecard.CardPush
import com.novelrealm.mobile.core.data.quotecard.QuoteCardStore
import com.novelrealm.mobile.core.data.session.SessionStore
import java.io.IOException

/** The cards La Forge keeps on this device for the signed-in member, none while signed out. */
class StoredCards(private val media: CardMediaRepository, private val session: SessionStore) : CardDesignDevice {
    override suspend fun archive(): CardArchive? = store()?.let { store -> written { store.open() } }

    override suspend fun pushed(key: String, push: CardPush) {
        store()?.let { store -> written { store.pushed(key, push) } }
    }

    override suspend fun photo(id: String): ByteArray? {
        val file = store()?.let { store -> media.prepare { store.photos.file(id) } } ?: return null

        return media.jpeg(file)
    }

    private fun store(): QuoteCardStore? = session.userId()?.let { media.cards("id/$it") }

    private suspend fun <T> written(block: () -> T): T? = try {
        media.prepare(block)
    } catch (_: IOException) {
        null
    }
}
