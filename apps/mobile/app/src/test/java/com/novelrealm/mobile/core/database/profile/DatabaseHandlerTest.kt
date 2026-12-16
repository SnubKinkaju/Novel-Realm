package com.novelrealm.mobile.core.database.profile

import app.cash.sqldelight.async.coroutines.awaitAsOne
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.chapter.ChapterUpdate
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.novel.NovelUpdate
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.novel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CLOCK_WRITE = "INSERT INTO meta"

class DatabaseHandlerTest {

    @Test
    fun aTransactionPersistsTheClockOnceWhateverItStamps() = runTest {
        val fixture = DatabaseFixture.open()
        val chapters = fixture.chapters(fixture.novel().id, 3)
        val before = fixture.driver.statementsOf(CLOCK_WRITE)

        fixture.handler.write {
            chapters.forEach { database.chapterQueries.setRead(true, stamp, listOf(it.id)) }
        }

        assertEquals(before + 1, fixture.driver.statementsOf(CLOCK_WRITE))
        assertEquals(
            fixture.profiles.current().hlc.last().toString(),
            fixture.database.metaQueries.getValue(MetaKeys.LAST_HLC).awaitAsOne(),
        )
    }

    @Test
    fun oneStampServesTheWholeTransaction() = runTest {
        val fixture = DatabaseFixture.open()
        val stamps = fixture.handler.write { listOf(stamp, stamp, stamp) }

        assertEquals(1, stamps.toSet().size)
    }

    @Test
    fun theSyncHearsOfAWriteOnlyOnceItCommitted() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val signals = fixture.dirtySignals

        val failed = runCatching { fixture.handler.write { stamp.also { error("rolled back") } } }

        NovelRepository(fixture.handler).update(NovelUpdate(novel.id) { fetchInterval = 3 })

        assertTrue(failed.isFailure)
        assertEquals(signals, fixture.dirtySignals)
    }

    @Test
    fun aWriteOfTheMembersStateTellsTheSync() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()
        val signals = fixture.dirtySignals

        ChapterRepository(fixture.handler).update(ChapterUpdate(chapter.id) { bookmark = true })

        assertEquals(signals + 1, fixture.dirtySignals)
    }
}
