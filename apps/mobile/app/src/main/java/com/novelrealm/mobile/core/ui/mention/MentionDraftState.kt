package com.novelrealm.mobile.core.ui.mention

private const val MENTION_TRIGGER = '@'

/** Past this length, what follows the `@` is no longer a pseudo being typed. */
private const val MAX_QUERY_LENGTH = 30

/**
 * The `@…` token being typed at the end of [draft], or null.
 *
 * An `@` opens a mention only at the start of a word, so "email@example.com" opens no suggestion. The token may hold
 * spaces, since pseudos do, but not a line break: going to the next line means moving on.
 */
fun activeMentionQuery(draft: String): String? {
    val triggerIndex = draft.lastIndexOf(MENTION_TRIGGER)
    val opensWord = triggerIndex == 0 || (triggerIndex > 0 && draft[triggerIndex - 1].isWhitespace())

    val token = draft.substring(triggerIndex + 1)

    return token.takeIf { opensWord && token.length <= MAX_QUERY_LENGTH && '\n' !in token }
}

fun applyMention(draft: String, pseudo: String): String {
    val triggerIndex = draft.lastIndexOf(MENTION_TRIGGER)

    return if (triggerIndex == -1) draft else draft.substring(0, triggerIndex) + MENTION_TRIGGER + pseudo + " "
}
