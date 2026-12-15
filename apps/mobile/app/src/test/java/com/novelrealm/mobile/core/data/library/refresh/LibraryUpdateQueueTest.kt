package com.novelrealm.mobile.core.data.library.refresh

import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.data.library.editionIdOf
import com.novelrealm.mobile.core.data.library.followedEdition
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

private const val ACCOUNT = 7L
private const val READING = 4L
private const val DONE = 5L
private val WINDOW_END: Instant = Instant.parse("2026-12-15T23:59:59Z")

class LibraryUpdateQueueTest {

    private val aube = followedEdition(1, "Aube").copy(categoryIds = listOf(READING))
    private val brume = followedEdition(2, "Brume").copy(categoryIds = listOf(READING, DONE))
    private val cendre = followedEdition(3, "Cendre")
    private val library = listOf(cendre, brume, aube)
    private val noSkips = LibraryUpdateSettings(entryRestrictions = emptySet())

    private fun queued(scope: LibraryUpdateScope, settings: LibraryUpdateSettings = noSkips) =
        libraryUpdateQueue(library, scope, QueueContext(settings, ACCOUNT)).queued.map { it.title }

    @Test
    fun aShelfUpdatesItsNovelsAndTheDefaultShelfThoseOnNoneByTitle() {
        assertEquals(listOf("Aube", "Brume"), queued(LibraryUpdateScope.Shelf(READING)))
        assertEquals(listOf("Cendre"), queued(LibraryUpdateScope.Unshelved))
        assertEquals(listOf("Aube", "Brume", "Cendre"), queued(LibraryUpdateScope.Library))
    }

    @Test
    fun theWholeLibraryTakesTheIncludedShelvesOfTheMemberWithoutTheExcludedOnes() {
        val included = noSkips.withShelves(ACCOUNT, setOf(READING), setOf(DONE))
        val others = noSkips.withShelves(8L, setOf(DONE), emptySet())

        assertEquals(listOf("Aube"), queued(LibraryUpdateScope.Library, included))
        assertEquals(listOf("Aube", "Brume", "Cendre"), queued(LibraryUpdateScope.Library, others))
        assertEquals(listOf("Brume"), queued(LibraryUpdateScope.Shelf(DONE), included))
    }

    @Test
    fun theSmartUpdateSkipsAsMihonDoes() {
        val completed = aube.copy(status = NovelStatus.COMPLETED)
        val unread = brume.copy(readChapters = 8)
        val unstarted = cendre.copy(readChapters = 0)
        val later = followedEdition(4, "Dune")
        val context = QueueContext(LibraryUpdateSettings(), ACCOUNT,
            mapOf(editionIdOf(4) to WINDOW_END.plusSeconds(1)), WINDOW_END)

        val queue = libraryUpdateQueue(listOf(completed, unread, unstarted, later, followedEdition(5, "Écume")),
            LibraryUpdateScope.Library, context)

        val unstartedOnly = libraryUpdateQueue(listOf(unstarted), LibraryUpdateScope.Library,
            QueueContext(LibraryUpdateSettings(entryRestrictions = setOf(EntryRestriction.NOT_STARTED)), ACCOUNT))

        assertEquals(listOf("Écume"), queue.queued.map { it.title })
        assertEquals(mapOf("Aube" to SkipReason.COMPLETED, "Brume" to SkipReason.NOT_CAUGHT_UP,
            "Cendre" to SkipReason.NOT_CAUGHT_UP, "Dune" to SkipReason.OUTSIDE_RELEASE_PERIOD),
            queue.skipped.associate { it.first.title to it.second })
        assertEquals(listOf(SkipReason.NOT_STARTED), unstartedOnly.skipped.map { it.second })
    }

    @Test
    fun theKeyOfAScopeTravelsThroughWorkManagerAndBack() {
        val scopes = listOf(LibraryUpdateScope.Library, LibraryUpdateScope.Unshelved, LibraryUpdateScope.Shelf(READING))

        assertEquals(scopes, scopes.map { LibraryUpdateScope.of(it.key) })
    }
}
