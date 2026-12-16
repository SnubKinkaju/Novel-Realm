package com.novelrealm.mobile.core.data.migration.migrate

import app.cash.sqldelight.async.coroutines.awaitAsList
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.chapter.ChapterUpdate
import com.novelrealm.mobile.core.data.history.HistoryRepository
import com.novelrealm.mobile.core.data.history.HistoryUpdate
import com.novelrealm.mobile.core.data.novel.NovelMove
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.novel.NovelUpdate
import com.novelrealm.mobile.core.data.source.online.HttpSource
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.SEED_TIME
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.novel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TARGET_SITE = "novelbin"

/** The migration record pulled from another device: what the member did on the old novel after the move follows it. */
class MovedNovelCarryTest {

    @Test
    fun theMarksAndReadingsMadeOnTheOldNovelAfterTheMoveGoToTheTargetOnce() = runTest {
        val fixture = DatabaseFixture.open()
        val targetSource = HttpSource.generateId(TARGET_SITE)
        val chapters = ChapterRepository(fixture.handler)
        val novels = NovelRepository(fixture.handler)

        fixture.handler.write {
            database.sourceQueries.upsert(targetSource, TARGET_SITE, TARGET_SITE, "NovelBin", "en")
        }

        val old = fixture.novel("Old")
        val oldChapters = fixture.chapters(old.id, 3)
        val target = fixture.novel("Old", sourceId = targetSource)
        val targetChapters = fixture.chapters(target.id, 3)

        chapters.update(ChapterUpdate(oldChapters[0].id) { bookmark = true })
        novels.update(NovelUpdate(old.id) { movedTo = NovelMove(TARGET_SITE, old.url) })
        novels.update(NovelUpdate(target.id) { chapterListCompleteAt = SEED_TIME })
        chapters.update(ChapterUpdate(oldChapters[1].id) { read = true })
        HistoryRepository(fixture.handler).upsertHistory(HistoryUpdate(oldChapters[1].id, SEED_TIME, 60_000))

        val carry = MovedNovelCarry(fixture.handler)

        carry.carry()
        chapters.update(ChapterUpdate(targetChapters[0].id) { read = false })
        carry.carry()

        val marks = chapters.getChaptersByNovelId(target.id).sortedBy { it.chapterNumber }
            .map { listOf(it.read, it.bookmark) }
        val readings = fixture.handler.await {
            historyQueries.getStampedReadings(target.id).awaitAsList().sortedBy { it.chapterNumber }.map { it.readAt }
        }

        assertEquals(listOf(listOf(false, false), listOf(true, false), listOf(false, false)), marks)
        assertEquals(listOf(null, SEED_TIME, null), readings)
    }
}
