package com.novelrealm.mobile.core.data.live

import com.novelrealm.client.model.SourceKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onStart
import kotlin.time.TimeSource

/**
 * The repository over a fake stream. Its shared connection runs in [scope]: the main dispatcher by default, which the
 * test rule replaces, and the background scope of `runTest` for a test that follows the stream in virtual time, with
 * the [timeSource] of that test when how long a connection held matters.
 */
fun chapterLiveRepository(
    liveApi: ChapterLiveApi = FakeChapterLiveApi(),
    scope: CoroutineScope = MainScope(),
    timeSource: TimeSource = TimeSource.Monotonic,
): ChapterLiveRepository = ChapterLiveRepository(liveApi, scope, timeSource)

/** The [lines] of a `text/event-stream` body, each ended by a line feed: an empty one ends an event. */
fun eventStream(vararg lines: String): String = lines.joinToString(separator = "\n", postfix = "\n")

/** A `discussion` event of the stream, as the server writes it. */
fun discussionEvent(kind: SourceKind, blockIndex: Int? = null): LiveSignal.Received {
    val data = """{"kind":"${kind.name}","blockIndex":$blockIndex}"""

    return LiveSignal.Received(ServerSentEvent(name = "discussion", data = data))
}

/** A connection that opens, then relays what a test emits into [server] until it is closed. */
fun openedConnection(server: MutableSharedFlow<LiveSignal>): Flow<LiveSignal> =
    server.onStart { emit(LiveSignal.Opened) }
