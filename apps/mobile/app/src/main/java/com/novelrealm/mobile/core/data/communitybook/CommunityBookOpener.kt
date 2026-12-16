package com.novelrealm.mobile.core.data.communitybook

/**
 * Where a book of the community opens: the inbox, the messages, the notifications, the Fil and the profiles hand it
 * their locators, and the phone's database answers with a local novel or chapter, which the navigation then opens.
 */
class CommunityBookOpener(private val novels: ResolveNovelRef, private val chapters: ResolveChapterRef) {

    suspend fun open(book: CommunityBook): OpenedBook? = when (book) {
        is CommunityNovel -> novels.await(book)?.let(OpenedBook::Novel)
        is SiteNovel -> OpenedBook.Novel(novels.await(book))
        is CommunityChapter -> chapters.await(book)
    }
}
