package com.novelrealm.mobile.core.data.live

import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.Source
import okio.Timeout
import okio.buffer
import org.junit.Assert.assertEquals
import org.junit.Test

private val BLOCK_EVENT = eventStream("event: discussion", """data: {"kind":"PASSAGE_COMMENT","blockIndex":3}""", "")

class ServerSentEventParserTest {

    @Test
    fun aBlankLineEndsTheEventItsFieldsDescribe() = runTest {
        val events = read(BLOCK_EVENT + eventStream("event: discussion", """data: {"kind":"CHAPTER_COMMENT"}""", ""))

        assertEquals(
            listOf(
                ServerSentEvent("discussion", """{"kind":"PASSAGE_COMMENT","blockIndex":3}"""),
                ServerSentEvent("discussion", """{"kind":"CHAPTER_COMMENT"}"""),
            ),
            events,
        )
    }

    @Test
    fun theDataLinesOfOneEventJoinWithLineBreaks() = runTest {
        val events = read(eventStream("data: first", "data:second", "data", ""))

        assertEquals(listOf(ServerSentEvent("message", "first\nsecond\n")), events)
    }

    @Test
    fun commentsSuchAsTheHeartbeatAndUnknownFieldsAreIgnored() = runTest {
        val heartbeatAndUnknownFields = eventStream(":ping", "", ": keep-alive", "id: 12", "retry: 100")

        val events = read(heartbeatAndUnknownFields + BLOCK_EVENT + eventStream(":ping", ""))

        assertEquals(listOf(ServerSentEvent("discussion", """{"kind":"PASSAGE_COMMENT","blockIndex":3}""")), events)
    }

    @Test
    fun aLineCutAcrossSeveralReadsArrivesWhole() = runTest {
        val events = mutableListOf<ServerSentEvent>()

        PieceByPieceSource(BLOCK_EVENT.replace("\n", "\r\n"), pieceBytes = 3).buffer()
            .readServerSentEvents { events += it }

        assertEquals(listOf(ServerSentEvent("discussion", """{"kind":"PASSAGE_COMMENT","blockIndex":3}""")), events)
    }

    @Test
    fun anEventTheEndOfTheStreamCutsOffIsDropped() = runTest {
        val events = read(BLOCK_EVENT + eventStream("event: discussion") + """data: {"kind":""")

        assertEquals(1, events.size)
    }

    private suspend fun read(stream: String): List<ServerSentEvent> {
        val events = mutableListOf<ServerSentEvent>()

        Buffer().writeUtf8(stream).readServerSentEvents { events += it }

        return events
    }
}

/** Delivers [text] a few bytes at a time, as a slow network delivers a stream. */
private class PieceByPieceSource(text: String, private val pieceBytes: Long) : Source {

    private val remaining = Buffer().writeUtf8(text)

    override fun read(sink: Buffer, byteCount: Long): Long =
        if (remaining.size == 0L) -1 else remaining.read(sink, minOf(byteCount, pieceBytes))

    override fun timeout(): Timeout = Timeout.NONE

    override fun close() = Unit
}
