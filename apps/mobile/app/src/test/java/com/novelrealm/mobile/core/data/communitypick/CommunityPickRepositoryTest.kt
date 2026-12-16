package com.novelrealm.mobile.core.data.communitypick

import com.novelrealm.mobile.core.database.DatabaseFixture
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class CommunityPickRepositoryTest {

    @Test
    fun theReadsOfThePickersListThePhonesNovelsChaptersAndShelves() = runTest {
        val fixture = DatabaseFixture.open()
        val picks = CommunityPickRepository(fixture.handler)
        val tides = fixture.readNovel("Les Marées", 3, read = 2)
        val kept = fixture.readNovel("Gardé", 1)
        fixture.readNovel("Parcouru", 1, favorite = false)
        fixture.shelf("À lire", listOf(kept.novel.id), serverId = 4)

        val novels = picks.novels("")

        assertEquals(listOf(tides.novel.id, kept.novel.id), novels.map { it.novelId })
        assertEquals(tides.chapter(2).id, novels.first().lastRead?.chapterId)
        assertEquals(listOf(kept.novel.id), picks.novels("gar").map { it.novelId })
        assertEquals((3 downTo 1).map { tides.chapter(it).id }, picks.chapters(tides.novel.id).map { it.chapterId })
        assertEquals(listOf(PickShelf(1, "À lire", 0, 4, 1)), picks.shelves().map { it.copy(categoryId = 1,
            position = 0) })
    }

    @Test
    fun aShelfWithoutItsServerIdFlushesTheSyncOnceAndIsLeftOut() = runTest {
        val fixture = DatabaseFixture.open()
        var flushes = 0
        fixture.shelf("Synchronisée", emptyList(), serverId = 4)
        fixture.shelf("Nouvelle", emptyList())

        val shelves = SharedShelves(CommunityPickRepository(fixture.handler)) { flushes++ }.await()

        assertEquals(listOf("Synchronisée"), shelves.map { it.name })
        assertEquals(1, flushes)
    }
}
