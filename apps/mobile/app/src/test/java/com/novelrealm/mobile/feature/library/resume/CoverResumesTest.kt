package com.novelrealm.mobile.feature.library.resume

import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.ResumeChapter
import com.novelrealm.client.model.ResumeMode
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoverResumesTest {
    private val chapter = ResumeChapter(70, 7, 42)

    private fun reading(mode: ResumeMode, target: ResumeChapter?) =
        ApiResult.Success(NovelResumeResponse(null, mode, 0, target, 12))

    @Test
    fun partiallyReadFirstChaptersHaveAButtonAndFinishedOrUnopenedBooksDoNot() = runTest {
        val targets = mutableMapOf<Long, ResumeChapter?>()
        val modes = mapOf(1L to ResumeMode.RESUME, 2L to ResumeMode.START,
            3L to ResumeMode.REREAD, 4L to ResumeMode.EMPTY)
        val resumes = CoverResumes(this, { id -> reading(modes.getValue(id), chapter) }) { id, target ->
            targets[id] = target
        }

        resumes.show(modes.keys)
        runCurrent()

        assertEquals(mapOf(1L to chapter, 2L to null, 3L to null, 4L to null), targets)
        assertEquals(UiText.Resource(R.string.library_resume_cover_description, listOf("Dune", 7, 42)),
            coverPlayLabel("Dune", chapter))
    }

    @Test
    fun scrollingRequestsOnlyNewVisibleBooksAndRefreshUsesTheLatestPosition() = runTest {
        val calls = mutableListOf<Long>()
        val targets = mutableMapOf<Long, ResumeChapter?>()
        var position = chapter
        val resumes = CoverResumes(this, { id -> calls.add(id); reading(ResumeMode.RESUME, position) }) { id, target ->
            targets[id] = target
        }

        resumes.show(setOf(1, 2))
        runCurrent()
        resumes.show(setOf(2, 45))
        runCurrent()
        resumes.show(setOf(1, 45))
        runCurrent()
        assertEquals(listOf(1L, 2L, 45L), calls)

        position = chapter.copy(scrollPosition = 76)
        resumes.refresh()
        runCurrent()
        assertEquals(position, targets[45])
    }

    @Test
    fun aFlingNeverCancelsTheRequestUnderWayAndAsksTheNewCoversAfterIt() = runTest {
        val calls = mutableListOf<Long>()
        val targets = mutableMapOf<Long, ResumeChapter?>()
        val first = CompletableDeferred<Unit>()
        val resumes = CoverResumes(this, { id ->
            calls.add(id)

            if (id == 1L) first.await()

            reading(ResumeMode.RESUME, chapter)
        }) { id, target -> targets[id] = target }

        resumes.show(setOf(1))
        runCurrent()
        resumes.show(setOf(1, 2))
        resumes.show(setOf(2, 3))
        runCurrent()
        first.complete(Unit)
        runCurrent()

        assertEquals(listOf(1L, 2L, 3L), calls)
        assertEquals(setOf(1L, 2L, 3L), targets.keys)
    }

    @Test
    fun changingAnEntirelyReadBookToInProgressRestoresTheButton() = runTest {
        val changes = mutableListOf<ResumeChapter?>()
        var mode = ResumeMode.REREAD
        val resumes = CoverResumes(this, { reading(mode, chapter) }) { _, target -> changes.add(target) }
        resumes.show(setOf(9))
        runCurrent()
        mode = ResumeMode.RESUME
        resumes.refresh()
        runCurrent()

        assertEquals(listOf(null, chapter), changes)
    }
}
