package com.novelrealm.mobile.core.data.live

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart

/**
 * A [ChapterLiveApi] whose connections are the flows [onConnect] returns, which a test replaces to open, emit, fail or
 * end them. A connection no test set up stays open and silent. It counts the connections made and those still open.
 */
class FakeChapterLiveApi : ChapterLiveApi {

    var onConnect: (chapterId: Long) -> Flow<LiveSignal> = { flow { awaitCancellation() } }

    var connections = 0
        private set

    var openConnections = 0
        private set

    override fun connect(chapterId: Long): Flow<LiveSignal> = onConnect(chapterId)
        .onStart {
            connections++
            openConnections++
        }
        .onCompletion { openConnections-- }
}
