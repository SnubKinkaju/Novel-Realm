package com.novelrealm.mobile.core.data.syncrun

import com.novelrealm.mobile.core.data.category.CategoryRepository
import com.novelrealm.mobile.core.data.category.NewCategory
import com.novelrealm.mobile.core.data.category.NovelCategoryRepository
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.chapter.ChapterUpdate
import com.novelrealm.mobile.core.data.chapter.PositionRepository
import com.novelrealm.mobile.core.data.history.HistoryRepository
import com.novelrealm.mobile.core.data.history.HistoryUpdate
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.novel.NovelUpdate
import com.novelrealm.mobile.core.database.chapters
import kotlin.random.Random
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val DEVICES = 3
private const val STEPS = 120
private const val SEEDS = 6
private const val CHAPTERS = 4
private val TITLES = listOf("River", "Mountain")
private val SHELVES = listOf("Fantasy", "Old", "Later")

/**
 * Devices that change the same novels in any order, syncing whenever, end with the same state as the server once each
 * synced after the last change: the property the conflict rules exist for, over random runs. The changes include the
 * clears of the history and the renames that merge two categories, whose rows the server changes without the batch
 * naming them.
 */
class SyncConvergenceGateTest {

    @Test
    fun devicesChangingTheSameNovelsConvergeOnTheServersState() = runTest {
        repeat(SEEDS) { seed ->
            val states = run(Random(seed))

            assertEquals("seed $seed", listOf(true), states.map { it.endsWith("|server true") }.distinct())
            assertEquals("seed $seed", 1, states.distinct().size)
        }
    }

    private suspend fun run(random: Random): List<String> {
        val server = FakeSyncServer()
        val devices = List(DEVICES) { SyncDevice.open(server) }

        TITLES.forEach { devices[0].addNovel(it, chapters = CHAPTERS) }
        devices.forEach { it.sync() }
        // The chapters come from the site on each device, as the sync names only those the member marked.
        devices.drop(1).forEach { device ->
            TITLES.forEach { title -> device.fixture.chapters(device.novelRow(title).id, CHAPTERS) }
        }

        repeat(STEPS) {
            val device = devices.random(random)

            if (random.nextInt(4) == 0) device.sync() else change(device, random)
        }

        repeat(2) { devices.forEach { device -> device.sync() } }

        val serverNotes = server.novels.values.map { it.notes?.value.orEmpty() }.sorted().joinToString(",")

        return devices.map { device -> state(device) + "|server " + (notes(device) == serverNotes) }
    }

    private suspend fun change(device: SyncDevice, random: Random) {
        val title = TITLES.random(random)
        val novel = device.novelRow(title)
        val chapter = device.chapterRows(title).random(random)
        val handler = device.fixture.handler

        when (random.nextInt(9)) {
            0 -> NovelRepository(handler).update(NovelUpdate(novel.id) {
                favoriteAt = Instant.fromEpochMilliseconds(random.nextLong(1, 1_000)).takeIf { random.nextBoolean() }
            })
            1 -> NovelRepository(handler).update(NovelUpdate(novel.id) { notes = "note ${random.nextInt(100)}" })
            2 -> ChapterRepository(handler).update(ChapterUpdate(chapter.id) { read = random.nextBoolean() })
            3 -> ChapterRepository(handler).update(ChapterUpdate(chapter.id) { bookmark = random.nextBoolean() })
            4 -> PositionRepository(handler).setPosition(chapter.id, ChapterPosition(random.nextLong(50), 0))
            5 -> HistoryRepository(handler).upsertHistory(
                HistoryUpdate(chapter.id, Instant.fromEpochMilliseconds(device.server.now()), 1_000),
            )
            6 -> if (random.nextBoolean()) {
                HistoryRepository(handler).deleteAllHistory()
            } else {
                HistoryRepository(handler).resetHistoryByNovelId(novel.id)
            }
            else -> changeShelves(device, novel.id, random)
        }
    }

    /** Creates or renames a category, its name one of a few so that two of one name merge, or files the novel. */
    private suspend fun changeShelves(device: SyncDevice, novelId: Long, random: Random) {
        val categories = CategoryRepository(device.fixture.handler)
        val live = categories.getAll().filter { it.id > 0 }
        val name = SHELVES.random(random)

        when {
            live.isEmpty() || random.nextInt(3) == 0 -> categories.insert(NewCategory(name, live.size.toLong()))
            random.nextBoolean() -> categories.updateName(live.random(random).id, name)
            else -> NovelCategoryRepository(device.fixture.handler)
                .setNovelCategories(novelId, live.filter { random.nextBoolean() }.map { it.id })
        }
    }

    private fun notes(device: SyncDevice): String? =
        device.text("SELECT group_concat(user_notes, ',') FROM (SELECT user_notes FROM novel ORDER BY user_notes)")

    private fun state(device: SyncDevice): String = device.text(
        "SELECT group_concat(line, ';') FROM (SELECT novel.remote_url || ':' || " +
            "coalesce(novel.user_favorite_at, '-') || ':' || novel.user_notes || ':' || chapter.remote_url || ':' || " +
            "chapter.user_read || ':' || " +
            "chapter.user_bookmark || ':' || coalesce(chapter_position.block, '-') || ':' || " +
            "coalesce(history.read_at, '-') AS line FROM chapter " +
            "JOIN novel ON novel.id = chapter.novel_id LEFT JOIN chapter_position ON chapter_position.chapter_id = " +
            "chapter.id LEFT JOIN history ON history.chapter_id = chapter.id ORDER BY line)",
    ).orEmpty() + "|" + device.text(
        "SELECT group_concat(line, ';') FROM (SELECT category.uuid || ':' || category.name || ':' || " +
            "(category.deleted_at IS NULL) || ':' || coalesce((SELECT group_concat(url) FROM " +
            "(SELECT novel.remote_url AS url FROM novel_category JOIN novel ON novel.id = novel_category.novel_id " +
            "WHERE novel_category.category_id = category.id AND novel_category.member = 1 AND " +
            "category.deleted_at IS NULL ORDER BY url)), '-') AS line FROM category " +
            "WHERE category.id > 0 ORDER BY line)",
    ).orEmpty()
}
