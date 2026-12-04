package com.novelrealm.mobile.core.data.live

/** The [lines] of a `text/event-stream` body, each ended by a line feed: an empty one ends an event. */
fun eventStream(vararg lines: String): String = lines.joinToString(separator = "\n", postfix = "\n")
