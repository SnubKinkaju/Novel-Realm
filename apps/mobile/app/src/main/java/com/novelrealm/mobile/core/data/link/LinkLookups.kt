package com.novelrealm.mobile.core.data.link

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import com.novelrealm.mobile.core.data.serverlist.EditionCursor
import com.novelrealm.mobile.core.database.profile.DatabaseHandler

/** What the library update and a migration read of the links: where the server's chapters stand, and moved works. */
class LinkLookups(private val handler: DatabaseHandler) {

    /** The editions of the library novels the server told of a chapter, from the newest it told of. */
    suspend fun getLibraryCursors(): List<EditionCursor> = handler.await {
        novel_linkQueries.getLibraryCursors().awaitAsList().map { row ->
            EditionCursor(row.novel_id, row.server_edition_id, row.server_known_chapter_id)
        }
    }

    /** The server work of the novel a migration moved to [url] of the [family], which the target's report joins. */
    suspend fun getMovedFromWork(family: String, url: String): Long? = handler.await {
        novel_linkQueries.getMovedFromWork(family, url).awaitAsOneOrNull()
    }
}
