package com.novelrealm.mobile.core.data.live

import kotlinx.coroutines.flow.Flow

/** What one connection to a live stream delivers: first that the server accepted it, then its events. */
sealed interface LiveSignal {

    data object Opened : LiveSignal

    data class Received(val event: ServerSentEvent) : LiveSignal
}

/** The server answered the stream with a status that another attempt would get again, such as 401 or 404. */
class LiveStreamRefusedException(val status: Int) : Exception("The live stream was refused with HTTP $status")

/**
 * The stream `GET /api/chapters/{chapterId}/live`, where the generated client would stand if it could stream: one
 * connection per collection, which the end of the collection closes.
 */
fun interface ChapterLiveApi {

    /**
     * Opens the stream of [chapterId]. The flow completes when the server ends the stream, fails with an
     * [java.io.IOException] when the network or a transient server error cuts it, and with a
     * [LiveStreamRefusedException] when the server refuses it.
     */
    fun connect(chapterId: Long): Flow<LiveSignal>
}
