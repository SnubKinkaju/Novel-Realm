package com.novelrealm.mobile.feature.reader.session

import com.novelrealm.mobile.core.data.chaptertext.CommunityLink
import com.novelrealm.mobile.core.data.chaptertext.ReaderRepository
import com.novelrealm.mobile.feature.reader.page.Community
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach

/** The community of the chapter read: where it stands, and the server's ids it goes by once it is ready. */
data class ChapterCommunity(val community: Community, val link: CommunityLink = CommunityLink())

/**
 * The community of a chapter waits for the server's id of the chapter, which the link lane writes in `chapter_link`:
 * its marks, reactions, comments and quotes show then, and their skeleton meanwhile. Opening a chapter of a novel the
 * server does not know yet asks the link lane for it before any other novel, once per novel. Signed out, or once the
 * server refused the novel, the community stays off and the text reads alike.
 */
class ReaderCommunityGate(private val repository: ReaderRepository, private val signedIn: StateFlow<Boolean>) {

    private val requested = mutableSetOf<Long>()

    fun observe(chapterId: Long, novelId: Long): Flow<ChapterCommunity> =
        combine(repository.subscribeLink(chapterId, novelId), signedIn) { link, signed ->
            when {
                !signed -> ChapterCommunity(Community.OFF)
                link.serverChapterId != null && link.serverNovelId != null -> ChapterCommunity(Community.READY, link)
                link.refused -> ChapterCommunity(Community.OFF)
                else -> ChapterCommunity(Community.CONNECTING)
            }
        }.distinctUntilChanged().onEach {
            if (it.community == Community.CONNECTING && requested.add(novelId)) repository.requestLink(novelId)
        }
}
