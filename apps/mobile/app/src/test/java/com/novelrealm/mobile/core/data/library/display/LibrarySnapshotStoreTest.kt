package com.novelrealm.mobile.core.data.library.display

import com.novelrealm.client.model.LibraryBrowseResponse
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.PageResponseLibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.data.library.followedNovel
import java.io.File
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LibrarySnapshotStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private var signedIn: Long? = 7
    private val row = LibraryItemResponse("date", listOf(3), "member", followedNovel(4), 1, ReadingStatus.READING, 3)
    private val summary = ShelfSummaryResponse(1, emptyList(), "order", 0, 2)
    private val tab = LibraryTabSnapshot(
        LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 3, status = ReadingStatus.PAUSED),
        LibraryBrowseResponse(PageResponseLibraryItemResponse(listOf(row), 0, 30, 1, 1), 1, mapOf("PAUSED" to 1L)),
    )

    private fun store() = LibrarySnapshotStore({ folder.root }, { signedIn }, UnconfinedTestDispatcher())

    @Test
    fun everyTabComesBackWithTheShelvesForItsReaderOnly() = runTest {
        store().writeShelves(7, summary, setOf("3", "4"))
        store().writeTab(7, "3", tab)
        store().writeTab(7, "4", tab.copy(criteria = tab.criteria.copy(categoryId = 4)))

        assertEquals(setOf("3", "4"), store().read(7)?.tabs?.keys)
        assertEquals(tab, store().read(7)?.tabs?.get("3"))
        assertNull(store().read(8))
        assertNull(store().read(null))
    }

    @Test
    fun theShelvesForgetTheTabsOfDeletedShelvesAndAnotherAccountWritesNothing() = runTest {
        store().writeShelves(7, summary, setOf("3", "4"))
        store().writeTab(7, "3", tab)
        store().writeTab(7, "4", tab)
        store().writeShelves(7, summary, setOf("3"))
        signedIn = 8
        store().writeTab(7, "5", tab)

        assertEquals(setOf("3"), LibrarySnapshotStore({ folder.root }, { 7 }).read(7)?.tabs?.keys)
        assertNull(LibrarySnapshotStore({ null }, { 7 }, UnconfinedTestDispatcher()).read(7))
    }

    @Test
    fun forgottenTabsLeaveTheDeviceAndTheNextAccountReplacesTheLibraryOfTheFirst() = runTest {
        store().writeShelves(7, summary, setOf("3", "4"))
        store().writeTab(7, "3", tab)
        store().writeTab(7, "4", tab)
        store().forgetTabs(7, setOf("4"))

        val kept = store().read(7)?.tabs?.keys
        signedIn = 8
        store().writeShelves(8, summary, setOf("3"))

        assertEquals(setOf("3"), kept)
        assertEquals(listOf("8"), folder.root.list()?.toList())
    }

    @Test
    fun aPreloadServesOnlyTheReaderItWasMadeFor() = runTest {
        store().writeShelves(7, summary, setOf("3"))
        store().writeTab(7, "3", tab)

        val store = store()
        store.preload(this)
        signedIn = 8

        assertNull(store.read(8))
        assertEquals(tab, store.read(7)?.tabs?.get("3"))
    }

    @Test
    fun aPreloadServesTheFirstReadOfItsReaderOnce() = runTest {
        store().writeShelves(7, summary, setOf("3"))
        store().writeTab(7, "3", tab)

        val store = store()
        store.preload(this)
        File(folder.root, "7").deleteRecursively()

        assertEquals(tab, store.read(7)?.tabs?.get("3"))
        assertNull(store.read(7))
    }

    @Test
    fun anUnreadableFileIsIgnored() = runTest {
        store().writeShelves(7, summary, setOf("3"))
        File(folder.root, "7/tab-3.json").writeText("{\"criteria\":")

        assertEquals(emptyMap<String, LibraryTabSnapshot>(), store().read(7)?.tabs)
        File(folder.root, "7/shelves.json").writeText("[")
        assertNull(store().read(7))
    }
}
