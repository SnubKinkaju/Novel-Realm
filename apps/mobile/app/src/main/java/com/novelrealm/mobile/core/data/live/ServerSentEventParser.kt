package com.novelrealm.mobile.core.data.live

import okio.BufferedSource

private const val DEFAULT_EVENT_NAME = "message"
private const val COMMENT_PREFIX = ':'
private const val FIELD_SEPARATOR = ':'
private const val EVENT_FIELD = "event"
private const val DATA_FIELD = "data"
private const val DATA_LINE_SEPARATOR = "\n"

/** An event of a `text/event-stream` body: its name, `message` when the server gives none, and its data. */
data class ServerSentEvent(val name: String, val data: String)

/**
 * Turns the lines of a `text/event-stream` body into events, as the HTML specification reads them: a field per line,
 * `event:` naming the event and each `data:` adding a line to its data, a line starting with `:` being a comment, such
 * as the heartbeat of the server, and a blank line ending the event. The fields `id` and `retry` are ignored: the
 * client refetches rather than replays, and keeps its own reconnection delays.
 */
class ServerSentEventParser {

    private var name: String? = null
    private var dataLines: List<String> = emptyList()

    /** Reads one line, without its line ending; answers the event this line completes, if any. */
    fun accept(line: String): ServerSentEvent? {
        if (line.isEmpty()) return dispatch()

        if (line.first() != COMMENT_PREFIX) readField(line)

        return null
    }

    private fun readField(line: String) {
        val separator = line.indexOf(FIELD_SEPARATOR)
        val field = if (separator < 0) line else line.substring(0, separator)
        val value = if (separator < 0) "" else line.substring(separator + 1).removePrefix(" ")

        when (field) {
            EVENT_FIELD -> name = value
            DATA_FIELD -> dataLines = dataLines + value
        }
    }

    // An event without data is dropped, as a browser drops it.
    private fun dispatch(): ServerSentEvent? {
        val data = dataLines.takeIf { it.isNotEmpty() }?.joinToString(DATA_LINE_SEPARATOR)
        val event = data?.let { ServerSentEvent(name ?: DEFAULT_EVENT_NAME, it) }

        name = null
        dataLines = emptyList()

        return event
    }
}

/**
 * Hands each event of [this] stream to [onEvent] as soon as its blank line arrives, until the stream ends. A line comes
 * whole whatever the pieces the network delivers it in; an event the end of the stream cuts off is dropped.
 */
suspend fun BufferedSource.readServerSentEvents(onEvent: suspend (ServerSentEvent) -> Unit) {
    val parser = ServerSentEventParser()
    var line = readUtf8Line()

    while (line != null) {
        parser.accept(line)?.let { event -> onEvent(event) }
        line = readUtf8Line()
    }
}
