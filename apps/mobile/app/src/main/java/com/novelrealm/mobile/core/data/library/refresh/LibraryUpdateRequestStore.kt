package com.novelrealm.mobile.core.data.library.refresh

import java.math.BigDecimal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A chapter an update found, as its notification names it. */
data class FoundChapter(val id: Long, val number: Int, val sourceNumber: BigDecimal?, val title: String)

/**
 * A novel an update found new chapters for, in the order of their numbers: [foundHere] when this device read them on
 * the site, rather than the server holding them from another member's check.
 */
data class UpdatedNovel(val novelId: Long, val title: String, val chapters: List<FoundChapter>, val foundHere: Boolean)

/** Why an update could not check a novel, as Mihon's errors of the library update. */
sealed interface UpdateError {
    /** No source of the app reads the site of the edition. */
    data object SourceNotFound : UpdateError

    /** The site listed no chapter. */
    data object NoChapters : UpdateError

    /** The server did not take what the site listed. */
    data object NotReported : UpdateError

    /** The site failed: [cause] says how. */
    data class Site(val cause: Throwable) : UpdateError
}

/** A novel an update could not check, with the site of its edition. */
data class UpdateFailure(val novelId: Long, val title: String, val source: String, val error: UpdateError)

/** What an update did: the novels with new chapters, those it could not check, and how many it checked and skipped. */
data class LibraryUpdateResult(
    val updated: List<UpdatedNovel> = emptyList(),
    val failures: List<UpdateFailure> = emptyList(),
    val checked: Int = 0,
    val skipped: Int = 0,
)

/** The update going, if any, the one asked and not started yet, and the count of the updates finished. */
data class LibraryUpdateStatus(
    val running: LibraryUpdateScope? = null,
    val pending: LibraryUpdateScope? = null,
    val finished: Int = 0,
) {
    val busy: Boolean get() = running != null || pending != null
}

/**
 * The requests of an update of the library, which the screens send and the worker of the app runs, as Mihon's
 * `LibraryUpdateJob.startNow`: one update at a time, the pull of the library, its menu and the schedule alike. A
 * request waits in [LibraryUpdateStatus.pending] until the worker starts it.
 */
class LibraryUpdateRequestStore {

    private val current = MutableStateFlow(LibraryUpdateStatus())

    val state: StateFlow<LibraryUpdateStatus> = current.asStateFlow()

    /** Asks for an update of [scope]; false when one is going or asked already, which the screen says. */
    @Synchronized
    fun request(scope: LibraryUpdateScope): Boolean {
        if (current.value.busy) return false

        current.value = current.value.copy(pending = scope)

        return true
    }

    @Synchronized
    fun started(scope: LibraryUpdateScope) {
        current.value = current.value.copy(running = scope, pending = null)
    }

    @Synchronized
    fun finished() {
        current.value = LibraryUpdateStatus(finished = current.value.finished + 1)
    }
}
