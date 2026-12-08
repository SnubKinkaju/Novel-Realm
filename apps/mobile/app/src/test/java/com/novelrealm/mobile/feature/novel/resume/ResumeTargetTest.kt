package com.novelrealm.mobile.feature.novel.resume

import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.ResumeChapter
import com.novelrealm.client.model.ResumeMode
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import org.junit.Assert.assertEquals
import org.junit.Test

private val Chapters = (1..3).map { number -> chapterResponse(id = number * 10L, novelId = 1L, chapterNumber = number) }

class ResumeTargetTest {

    private fun target(mode: ResumeMode, index: Int, percent: Int = 0) = resumeTargetOf(
        Chapters, NovelResumeResponse(null, mode, 0, ResumeChapter(Chapters[index].id, index + 1, percent),
            Chapters.size),
    )

    @Test
    fun aFirstVisitStartsAtTheFirstChapter() {
        assertEquals(ResumeTarget(Chapters[0], "Commencer"), target(ResumeMode.START, 0))
    }

    @Test
    fun theServerCanResumeALaterChapter() {
        assertEquals(ResumeTarget(Chapters[2], "Reprendre ch. 3"), target(ResumeMode.RESUME, 2))
        assertEquals(ResumeTarget(Chapters[2], "Reprendre ch. 3 · 42 %"), target(ResumeMode.RESUME, 2, 42))
    }

    @Test
    fun rereadingOpensTheFirstChapterAtTheTop() {
        assertEquals(ResumeTarget(Chapters[0], "Relire depuis le début", fromTop = true), target(ResumeMode.REREAD, 0))
    }

    @Test
    fun theChapterIsPreparedWhereTheResumeBarOpensIt() {
        val resumed = NovelResumeResponse(null, ResumeMode.RESUME, 0, ResumeChapter(Chapters[2].id, 3, 42),
            Chapters.size)
        val reread = resumed.copy(mode = ResumeMode.REREAD)

        assertEquals(ResumeOpening(Chapters[2].id, 42), resumeTargetOf(Chapters, resumed)?.opening(resumed))
        assertEquals(ResumeOpening(Chapters[2].id, 0), resumeTargetOf(Chapters, reread)?.opening(reread))
    }
}
