package com.novelrealm.mobile.core.database.trace

import androidx.tracing.Trace
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * The sections a Perfetto trace or Macrobenchmark's TraceSectionMetric reads beside the openings of core/ui/opening:
 * the first state of each screen's view model, each write of the member, the open of the database and each chunk of
 * a pull. :baselineprofile names them the same; a renamed section is renamed there too.
 */
enum class TraceSection(val label: String) {
    LibraryFirst("first:library"),
    NovelFirst("first:novel"),
    ReaderFirst("first:reader"),
    HistoryFirst("first:history"),
    UpdatesFirst("first:updates"),
    Favorite("write:favorite"),
    ReadOne("write:readOne"),
    ReadMany("write:readMany"),
    DatabaseOpen("db:open"),
    SyncChunk("sync:applyChunk"),
}

// Asynchronous sections: a suspended write resumes on another thread. Each run has a cookie of its own, so that two
// writes of one kind at once stay two sections.
private val cookies = AtomicInteger()

// The JVM of the unit tests has no android.os.Trace: the sections are then left out.
private val traceable: Boolean by lazy { runCatching { Trace.isEnabled() }.isSuccess }

private fun begin(section: TraceSection): Int? {
    if (!traceable || !Trace.isEnabled()) return null

    return cookies.incrementAndGet().also { Trace.beginAsyncSection(section.label, it) }
}

private fun end(section: TraceSection, cookie: Int?) {
    if (cookie != null) Trace.endAsyncSection(section.label, cookie)
}

/** Runs [block] inside [section]. */
suspend fun <T> traced(section: TraceSection, block: suspend () -> T): T {
    val cookie = begin(section)

    return try {
        block()
    } finally {
        end(section, cookie)
    }
}

/**
 * Traces [section] from the collection of this flow to its first value that [ready] accepts: the first state of a
 * screen that draws its content, not the empty one it starts from.
 */
fun <T> Flow<T>.tracedUntilFirst(section: TraceSection, ready: (T) -> Boolean = { true }): Flow<T> = flow {
    var cookie = begin(section)

    try {
        collect { value ->
            if (cookie != null && ready(value)) {
                end(section, cookie)
                cookie = null
            }

            emit(value)
        }
    } finally {
        end(section, cookie)
    }
}
