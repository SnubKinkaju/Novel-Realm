package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.client.model.SheetChapterRequest
import com.novelrealm.client.model.SheetReportRequest
import com.novelrealm.mobile.core.data.session.AccountKey
import java.io.File
import java.math.BigDecimal
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val READER = AccountKey("7")
private val OTHER = AccountKey("8")

/** The one call of the sheet of the novel at [address], with [chapters] chapters numbered n.50. */
private fun sheet(address: String, chapters: Int = 0): PendingSheet = listOf(SheetReportRequest(address,
    (1..chapters).map { SheetChapterRequest("$address/$it", number = BigDecimal("$it.50")) }, "en", "alpha", "A"))

private fun List<PendingSheet>.addresses() = map { it.first().address }

class PendingSheetStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.store() =
        PendingSheetStore(folder.root, backgroundScope, StandardTestDispatcher(testScheduler))

    @Test
    fun aLaterSheetOfAPageReplacesTheOneWaitingAndTheOldestGoPastTwenty() = runTest {
        val store = store().apply { onSessionStarted(READER) }

        store.keep(sheet("/novels/a", chapters = 1))
        store.keep(sheet("/novels/a", chapters = 2))

        assertEquals(listOf(2), store.sheets(READER).map { it.single().chapters.size })

        (1..20).forEach { store.keep(sheet("/novels/$it")) }

        assertEquals((1..20).map { "/novels/$it" }, store.sheets(READER).addresses())
    }

    @Test
    fun eachAccountKeepsItsOwnSheetsInAFileThatOutlivesTheProcess() = runTest {
        val first = store().apply { onSessionStarted(READER) }

        first.keep(sheet("/novels/a", chapters = 1))
        first.keep(sheet("/novels/b"), owner = OTHER)

        val next = store().apply { onSessionStarted(READER) }

        runCurrent()

        assertTrue(next.waiting.value)
        assertEquals(listOf("/novels/a"), next.sheets(READER).addresses())
        assertEquals(BigDecimal("1.50"), next.sheets(READER).single().single().chapters.single().number)
        assertEquals(listOf("/novels/b"), next.sheets(OTHER).addresses())
    }

    @Test
    fun aPageForgottenWhileNothingWaitsLeavesTheDiskAlone() = runTest {
        val store = store().apply { onSessionStarted(READER) }

        runCurrent()

        val written = File(folder.root, "${READER.name}.json").apply { writeText("{ cut") }

        store.forget("alpha" to "/novels/a")

        assertTrue(written.exists())
    }

    @Test
    fun forgettingTheLastSheetEndsTheWaitAndDeletingTheAccountItsFile() = runTest {
        val store = store().apply { onSessionStarted(READER) }

        store.keep(sheet("/novels/a"))

        assertTrue(store.waiting.value)

        store.forget("alpha" to "/novels/a")

        assertFalse(store.waiting.value)

        store.keep(sheet("/novels/b"))
        store.onAccountDeleted(READER)

        assertEquals(emptyList<PendingSheet>(), store.sheets(READER))
    }

    @Test
    fun signedOutASheetHasNoAccountToWaitFor() = runTest {
        val store = store()

        store.keep(sheet("/novels/a"))

        assertNull(store.account)
        assertFalse(store.waiting.value)
        assertEquals(0, folder.root.listFiles()?.size ?: 0)
    }
}
