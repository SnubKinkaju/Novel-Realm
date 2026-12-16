package com.novelrealm.mobile.core.data.novel

import app.cash.sqldelight.async.coroutines.awaitAsOne
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.SEED_TIME
import com.novelrealm.mobile.core.database.networkNovel
import com.novelrealm.mobile.core.database.novel
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.novelrealm.mobile.core.database.Novel as NovelRow

class NovelRepositoryTest {

    private suspend fun DatabaseFixture.row(id: Long): NovelRow = database.novelQueries.getNovelById(id).awaitAsOne()

    @Test
    fun theFunnelStampsAndMarksOnlyTheGroupsItSets() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel(favorite = false)
        val repository = NovelRepository(fixture.handler)

        repository.update(NovelUpdate(novel.id) {
            favoriteAt = SEED_TIME
            notes = "Reread in winter"
        })

        val row = fixture.row(novel.id)
        val stamp = fixture.profiles.current().hlc.last()

        assertEquals(stamp, row.user_favorite_modified_at)
        assertEquals(stamp, row.user_notes_modified_at)
        assertEquals(0L, row.user_chapter_flags_modified_at)
        assertEquals(0L, row.user_moved_modified_at)
        assertEquals(0L, row.user_cover_modified_at)
        assertTrue(row.sync_dirty)
        assertEquals(1L, row.sync_version)
        assertEquals("Reread in winter", row.user_notes)
    }

    @Test
    fun theBookkeepingOfTheDeviceMarksNothingForTheSync() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel(favorite = false)

        NovelRepository(fixture.handler).update(NovelUpdate(novel.id) {
            fetchInterval = 7
            lastOpenedAt = SEED_TIME
        })

        val row = fixture.row(novel.id)

        assertFalse(row.sync_dirty)
        assertEquals(7L, row.state_chapter_fetch_interval)
        assertEquals(SEED_TIME, row.state_last_opened_at)
    }

    @Test
    fun aWriteDuringAPushKeepsTheRowMarked() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val repository = NovelRepository(fixture.handler)
        val collected = fixture.row(novel.id).sync_version

        repository.update(NovelUpdate(novel.id) { notes = "Changed meanwhile" })
        fixture.database.novelQueries.clearDirty(novel.id, collected)

        assertTrue(fixture.row(novel.id).sync_dirty)

        fixture.database.novelQueries.clearDirty(novel.id, fixture.row(novel.id).sync_version)

        assertFalse(fixture.row(novel.id).sync_dirty)
    }

    @Test
    fun aListedNovelRefreshesTheDetailsOfABrowsedOneOnly() = runTest {
        val fixture = DatabaseFixture.open()
        val repository = NovelRepository(fixture.handler)
        val browsed = fixture.novel("Browsed", favorite = false)
        val kept = fixture.novel("Kept")

        val listed = repository.insertNetworkNovel(listOf(
            networkNovel("Browsed").copy(title = "Browsed Again", thumbnailUrl = "https://example.org/b.png"),
            networkNovel("Kept").copy(title = "Kept Renamed", thumbnailUrl = "https://example.org/k.png"),
        ))

        assertEquals(listOf(browsed.id, kept.id), listed.map { it.id })
        assertEquals("Browsed Again", repository.getNovelById(browsed.id).title)
        assertEquals("Kept", repository.getNovelById(kept.id).title)
        assertNull(repository.getNovelById(kept.id).thumbnailUrl)
    }

    @Test
    fun aNovelIsFoundByItsAddressOnItsSource() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val repository = NovelRepository(fixture.handler)

        assertEquals(novel, repository.getNovelByUrlAndSourceId(novel.url, novel.source))
        assertNull(repository.getNovelByUrlAndSourceId(novel.url, novel.source + 1))
    }

    @Test
    fun theSitesDetailsReplaceTheStoredOnes() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel(favorite = false)
        val repository = NovelRepository(fixture.handler)
        val modified = Instant.fromEpochMilliseconds(5)

        repository.updateRemote(NovelRemoteUpdate(
            id = novel.id,
            title = "A Wider River",
            author = "Someone",
            artist = null,
            description = "Water.",
            genre = listOf("Drama", "Slice of life"),
            altTitles = listOf("Un fleuve"),
            status = 2,
            thumbnailUrl = "https://example.org/r.png",
            updateStrategy = novel.updateStrategy,
            memo = novel.memo,
            initialized = true,
            coverLastModified = modified,
        ))

        val updated = repository.getNovelById(novel.id)

        assertEquals("A Wider River", updated.title)
        assertEquals(listOf("Drama", "Slice of life"), updated.genre)
        assertEquals(listOf("Un fleuve"), updated.altTitles)
        assertEquals(modified, updated.coverLastModified)
        assertTrue(updated.initialized)
        assertFalse(fixture.row(novel.id).sync_dirty)
    }
}
