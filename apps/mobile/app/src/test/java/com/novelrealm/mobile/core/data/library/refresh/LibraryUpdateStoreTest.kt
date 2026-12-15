package com.novelrealm.mobile.core.data.library.refresh

import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val MONDAY: LocalDate = LocalDate.parse("2026-12-07")

class LibraryUpdateStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun eachMemberReadsBackOnlyWhatTheirUpdatesKept() = runTest {
        val store = LibraryUpdateStore({ folder.root }, StandardTestDispatcher(testScheduler))
        val kept = mapOf(10L to EditionUpdateRecord(held = 12, nextUpdate = 1_000, interval = 7))

        store.write(7L, kept)

        assertEquals(listOf(kept, emptyMap()), listOf(store.read(7L), store.read(8L)))
    }

    @Test
    fun aFileThatDoesNotReadCostsOnlyTheSchedule() = runTest {
        File(folder.root, "7.json").writeText("{not json")

        val store = LibraryUpdateStore({ folder.root }, StandardTestDispatcher(testScheduler))

        assertEquals(emptyMap<Long, EditionUpdateRecord>(), store.read(7L))
    }

    @Test
    fun theReleaseDaysAreKeptOnceEachNewestFirstUpToForty() {
        val days = (0L..44L).map { MONDAY.minusDays(it) }
        val state = EditionUpdateRecord().withReleases(days + MONDAY, found = MONDAY)

        assertEquals(40, state.uploadDays.size)
        assertEquals(MONDAY.toEpochDay(), state.uploadDays.first())
        assertEquals(listOf(MONDAY), state.history(chapterCount = 3).fetchDays)
    }
}
