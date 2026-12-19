package com.novelrealm.mobile.core.ui.mention

import com.novelrealm.client.model.MentionResponse

internal data class MentionSpan(val start: Int, val end: Int, val userId: Long) {

    fun overlaps(other: MentionSpan): Boolean = start < other.end && other.start < end
}

/**
 * Every occurrence of each `@handle` in [body], without overlap, in reading order.
 *
 * The handle is the pseudo as written at publication, never the current one: after a rename, the old name is what the
 * message says. Longer handles are placed first so that "@Jean-Pierre" is not eaten by "@Jean". A plain `indexOf`
 * rather than a regular expression, since a pseudo may hold any character a regex would interpret.
 */
internal fun findMentionSpans(body: String, mentions: List<MentionResponse>): List<MentionSpan> =
    mentions
        .filter { it.handle.isNotBlank() && it.pseudo.isNotBlank() }
        .sortedByDescending { it.handle.length }
        .fold(emptyList<MentionSpan>()) { taken, mention ->
            taken + occurrences(body, mention).filter { span -> taken.none(span::overlaps) }
        }
        .sortedBy { it.start }

private fun occurrences(body: String, mention: MentionResponse): List<MentionSpan> {
    val needle = "@${mention.handle}"
    val firstIndex = body.indexOf(needle).takeIf { it >= 0 }

    return generateSequence(firstIndex) { previous ->
        body.indexOf(needle, previous + needle.length).takeIf { it >= 0 }
    }
        .map { start -> MentionSpan(start, start + needle.length, mention.userId) }
        .toList()
}
