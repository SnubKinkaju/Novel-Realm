package com.novelrealm.mobile.feature.novel.source

import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceNovelUiStateTest {

    @Test
    fun aFinishedPublicationIsACompletedNovelAndTheRestClaimsNothing() {
        assertEquals(NovelStatus.ONGOING, SNovel.Status.ONGOING.novelStatus())
        assertEquals(NovelStatus.COMPLETED, SNovel.Status.COMPLETED.novelStatus())
        assertEquals(NovelStatus.COMPLETED, SNovel.Status.PUBLISHING_FINISHED.novelStatus())
        assertEquals(NovelStatus.UNKNOWN_DEFAULT_OPEN_API, SNovel.Status.ON_HIATUS.novelStatus())
    }

    @Test
    fun onlyANovelWhoseSiteGaveItsDetailsAndSomeChaptersIsReported() {
        val answered = SourceNovelUiState(SNovel("/novels/a", "A"), detailsLoading = false,
            chapters = listOf(SChapter("/novels/a/1", "Chapter 1")), chaptersLoading = false)

        assertTrue(answered.reportable)
        assertFalse(answered.copy(chapters = emptyList(), chaptersError = IOException("blocked")).reportable)
        assertFalse(answered.copy(chapters = emptyList()).reportable)
        assertFalse(answered.copy(detailsError = IOException("blocked")).reportable)
        assertFalse(answered.copy(reporting = true).reportable)
    }
}
