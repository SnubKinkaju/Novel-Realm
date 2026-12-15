// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.data.library.refresh

import com.novelrealm.client.model.LibraryEditionResponse
import com.novelrealm.client.model.NovelStatus
import java.time.Instant

/** The shelf of the novels on none, as Mihon's default category. */
private const val NO_SHELF = 0L

/** What one update reads: the whole library as its settings say, one shelf, or the novels on no shelf. */
sealed interface LibraryUpdateScope {
    /** The key WorkManager carries: Mihon's -1 for the whole library, 0 for no shelf, else the id of the shelf. */
    val key: Long

    data object Library : LibraryUpdateScope {
        override val key: Long = -1
    }

    data class Shelf(val id: Long) : LibraryUpdateScope {
        override val key: Long get() = id
    }

    data object Unshelved : LibraryUpdateScope {
        override val key: Long = NO_SHELF
    }

    companion object {
        fun of(key: Long): LibraryUpdateScope = when {
            key < 0 -> Library
            key == NO_SHELF -> Unshelved
            else -> Shelf(key)
        }
    }
}

/** Why an update skips a novel, as Mihon's skipped reasons. */
enum class SkipReason { COMPLETED, NOT_CAUGHT_UP, NOT_STARTED, OUTSIDE_RELEASE_PERIOD }

/** The novels an update checks, by title, and those it skips with the reason. */
data class LibraryUpdateQueue(
    val queued: List<LibraryEditionResponse>,
    val skipped: List<Pair<LibraryEditionResponse, SkipReason>> = emptyList(),
)

/**
 * What the queue reads besides the library: the settings, the [account] whose shelves they name, the next day each
 * edition is expected to release on, and the end of the window of days the update counts as now.
 */
data class QueueContext(
    val settings: LibraryUpdateSettings,
    val account: Long,
    val nextUpdates: Map<Long, Instant?> = emptyMap(),
    val windowEnd: Instant = Instant.MAX,
)

/**
 * The novels of [library] an update of [scope] checks, as Mihon's `addMangaToQueue`: a shelf, or the shelves the
 * settings include and do not exclude, then the skips of the smart update, by title.
 */
fun libraryUpdateQueue(library: List<LibraryEditionResponse>, scope: LibraryUpdateScope,
    context: QueueContext): LibraryUpdateQueue {
    val inScope = library.filter { it.inScope(scope, context) }
    val skipped = inScope.mapNotNull { novel -> novel.skipReason(context)?.let { novel to it } }
    val skippedIds = skipped.mapTo(HashSet()) { it.first.novelId }

    return LibraryUpdateQueue(inScope.filter { it.novelId !in skippedIds }.sortedBy { it.title }, skipped)
}

private fun LibraryEditionResponse.inScope(scope: LibraryUpdateScope, context: QueueContext): Boolean {
    val shelves = categoryIds.ifEmpty { listOf(NO_SHELF) }

    return when (scope) {
        is LibraryUpdateScope.Shelf, LibraryUpdateScope.Unshelved -> scope.key in shelves
        LibraryUpdateScope.Library -> {
            val included = context.settings.included(context.account)
            val excluded = context.settings.excluded(context.account)

            (included.isEmpty() || shelves.any { it in included }) && shelves.none { it in excluded }
        }
    }
}

private fun LibraryEditionResponse.skipReason(context: QueueContext): SkipReason? {
    val restrictions = context.settings.entryRestrictions
    val next = context.nextUpdates[edition.id]

    return when {
        EntryRestriction.COMPLETED in restrictions && status == NovelStatus.COMPLETED -> SkipReason.COMPLETED
        EntryRestriction.HAS_UNREAD in restrictions && totalChapters != readChapters -> SkipReason.NOT_CAUGHT_UP
        EntryRestriction.NOT_STARTED in restrictions && totalChapters > 0 && readChapters == 0L ->
            SkipReason.NOT_STARTED
        EntryRestriction.OUTSIDE_RELEASE_PERIOD in restrictions && next != null && next > context.windowEnd ->
            SkipReason.OUTSIDE_RELEASE_PERIOD
        else -> null
    }
}
