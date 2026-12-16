package com.novelrealm.mobile.core.data.communitybook

import com.novelrealm.client.api.NovelApi
import com.novelrealm.mobile.core.data.communitypick.AwaitNovelLink
import com.novelrealm.mobile.core.data.communitypick.CommunityPickRepository
import com.novelrealm.mobile.core.data.communitypick.SharedShelves
import com.novelrealm.mobile.core.data.link.LinkReason
import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import com.novelrealm.mobile.core.database.write.NovelWriteLocks
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.safeApiCall

/** What the community's books are wired from: the database, the server's novels, the link lane and the sync. */
class CommunityBooksInput(
    val handler: DatabaseHandler,
    val locks: NovelWriteLocks,
    val novelApi: () -> NovelApi,
    val requestLink: suspend (novelId: Long, reason: LinkReason) -> Unit,
    val flush: suspend () -> Unit,
)

/**
 * The community's way into the phone's database, built once for the app: the resolver that opens the books of the
 * community's payloads, the pickers' reads, the server ids a community action on a novel of the phone awaits, and the
 * shelves a member may share.
 */
class CommunityBooks(input: CommunityBooksInput) {

    private val books = CommunityBookRepository(input.handler, input.locks)

    private val novels = ResolveNovelRef(books) { id -> safeApiCall { input.novelApi().findById(id) }.dataOrNull() }

    val opener = CommunityBookOpener(novels, ResolveChapterRef(books, novels))

    val picks = CommunityPickRepository(input.handler)

    val links = AwaitNovelLink(picks, { novelId -> input.requestLink(novelId, LinkReason.COMMUNITY) }, input.flush)

    val shelves = SharedShelves(picks, input.flush)
}
