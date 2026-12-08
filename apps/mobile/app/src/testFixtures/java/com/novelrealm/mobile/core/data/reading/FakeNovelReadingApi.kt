package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.api.NovelReadingApi
import com.novelrealm.client.model.ChapterDirection
import com.novelrealm.client.model.ChapterDisplay
import com.novelrealm.client.model.ChapterListViewResponse
import com.novelrealm.client.model.ChapterMarksRequest
import com.novelrealm.client.model.ChapterReadFilter
import com.novelrealm.client.model.ChapterSort
import com.novelrealm.client.model.ChapterViewRequest
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.ResumeMode

class FakeNovelReadingApi : NovelReadingApi {

    private var account = ChapterViewRequest(
        false, ChapterDisplay.TITLE_AND_NUMBER, ChapterReadFilter.ALL, ChapterSort.NUMBER, ChapterDirection.ASC,
    )

    private var overrides = ChapterViewRequest(null, null, null, null, null)
    var onResume: () -> NovelResumeResponse = { NovelResumeResponse(null, ResumeMode.EMPTY, 0, null, 0) }
    var onRead: (ChapterMarksRequest) -> List<Long> = { it.enabledIds + it.disabledIds }
    var onBookmarks: (ChapterMarksRequest) -> List<Long> = { it.enabledIds + it.disabledIds }

    override suspend fun resume(novelId: Long) = onResume()

    override suspend fun setReadMarks(novelId: Long, chapterMarksRequest: ChapterMarksRequest) =
        onRead(chapterMarksRequest)

    override suspend fun setBookmarks(novelId: Long, chapterMarksRequest: ChapterMarksRequest) =
        onBookmarks(chapterMarksRequest)

    override suspend fun chapterList(novelId: Long) = ChapterListViewResponse(
        account = account, overrides = overrides,
        effective = ChapterViewRequest(
            overrides.bookmarkedOnly ?: account.bookmarkedOnly, overrides.displayMode ?: account.displayMode,
            overrides.readFilter ?: account.readFilter, overrides.sortBy ?: account.sortBy,
            overrides.sortDirection ?: account.sortDirection,
        ),
    )

    override suspend fun setAccountView(chapterViewRequest: ChapterViewRequest) {
        account = chapterViewRequest
    }

    override suspend fun setNovelView(novelId: Long, chapterViewRequest: ChapterViewRequest) {
        overrides = chapterViewRequest
    }
}
