package com.novelrealm.mobile.core.data.communitybook

/**
 * The chapter of the phone a chapter of the community names (plan 2.11): by the chapter the link lane linked, else in
 * the novel [novels] resolves, at the chapter's address, made provisional there when the phone lacks it. A chapter
 * the payload does not locate, as a post veiled by the spoiler gate, opens its novel instead.
 */
class ResolveChapterRef(private val books: CommunityBookRepository, private val novels: ResolveNovelRef) {

    /** Where [chapter] opens on the phone; null when even its novel cannot be found. */
    suspend fun await(chapter: CommunityChapter): OpenedBook? =
        books.chapterOfServer(chapter.serverChapterId)?.let(chapter::openedAt) ?: inNovel(chapter)

    private suspend fun inNovel(chapter: CommunityChapter): OpenedBook? {
        val novelId = novels.await(chapter.novel) ?: return null
        val opened = chapter.ref?.let { books.chapterOf(novelId, it) }?.let(chapter::openedAt)

        return opened ?: OpenedBook.Novel(novelId)
    }
}
