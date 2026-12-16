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

/** What one run of the update found: the novels with new chapters, and those it could not check. */
data class UpdateReport(val updated: List<UpdatedNovel>, val failures: List<UpdateFailure>)
