package com.novelrealm.mobile.core.data.communitybook

import com.novelrealm.client.model.NovelRefResponse

/**
 * The novel of the phone a novel of the community names (plan 2.11), purely local when the payload located it: by the
 * edition the link lane linked, else by its site family and its address, else made from the locator. A locator in an
 * edition the member does not read opens that edition, whose text the passages of the payload belong to. Only a bare
 * server id, which no payload should carry any more, asks the server for its locator through [locate]. A novel named
 * by its site and its address alone is found or made there, with no server id.
 */
class ResolveNovelRef(
    private val books: CommunityBookRepository,
    private val locate: suspend (serverNovelId: Long) -> NovelRefResponse?,
) {

    /** The local id of [novel]'s novel, or null when it carries no locator and the server could not give one. */
    suspend fun await(novel: CommunityNovel): Long? {
        novel.ref?.let { return await(it) }

        return books.novelOfWork(novel.serverNovelId) ?: locate(novel.serverNovelId)?.let { await(it) }
    }

    suspend fun await(ref: NovelRefResponse): Long = books.novelOfEdition(ref.editionId) ?: books.novelOf(ref)

    /** The local id of the novel stored at [novel]'s address, made there when the phone lacks it. */
    suspend fun await(novel: SiteNovel): Long = books.novelAt(novel)
}
