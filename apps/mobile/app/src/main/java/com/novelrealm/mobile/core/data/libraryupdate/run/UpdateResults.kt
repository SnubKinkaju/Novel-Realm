package com.novelrealm.mobile.core.data.libraryupdate.run

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.novel.Novel

/** A novel the update found new chapters for, from its site, from the server, or both. */
data class UpdatedNovel(val novel: Novel, val chapters: List<Chapter>)

/** Why the update could not check a novel. */
sealed interface UpdateError {
    data object SourceNotFound : UpdateError

    data object NoChapters : UpdateError

    data class Site(val cause: Throwable) : UpdateError
}

/** A novel the update could not check, with the name of its source for the file of the failures. */
data class UpdateFailure(val novel: Novel, val source: String, val error: UpdateError)

/** What the progress notification shows while the sources are checked. */
fun interface UpdateProgress {
    fun show(updating: List<String>, done: Int, total: Int)
}

data class ManualUpdateSummary(val checked: Int, val failed: Int, val newChapters: Int)

data class ManualUpdate(
    val categoryId: Long?,
    val queued: Int,
    val skipped: Int,
    val summary: ManualUpdateSummary? = null,
) {
    fun finished(report: UpdateReport): ManualUpdate {
        val chapters = report.updated.sumOf { it.chapters.size }
        val result = ManualUpdateSummary(report.checked, report.failures.size, chapters)
        // A novel removed from the library during the run is skipped by the runner too.
        val unvisited = (queued - result.checked - result.failed).coerceAtLeast(0)

        return copy(skipped = skipped + unvisited, summary = result)
    }
}

/** A successful check counts even when the source has no new chapters. */
data class UpdateReport(val updated: List<UpdatedNovel>, val failures: List<UpdateFailure>, val checked: Int)
