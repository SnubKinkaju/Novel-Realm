package com.novelrealm.mobile.app.notify.display

import com.novelrealm.client.model.NotificationType

private const val SOMEONE = "Quelqu'un"
private const val NEW_CHAPTERS = "Nouveaux chapitres"
private const val SOMETHING_NEW = "Du nouveau pour toi"

/** The words of a notification in the shade: who did what as the title, then where. */
data class PushText(val title: String, val body: String?)

/** The verbs are those of the inbox, in the present where the past would choose a gender. */
internal fun pushTextOf(message: PushMessage): PushText {
    val actor = message.actorPseudo ?: SOMEONE

    return when (message.type) {
        NotificationType.COMMENT_REPLY -> PushText("$actor a répondu à ton message", placeOf(message))
        NotificationType.MENTION -> PushText("$actor te mentionne", placeOf(message))
        NotificationType.REACTION -> PushText(reactionOf(actor, message.eventCount), placeOf(message))
        NotificationType.NEW_CHAPTER -> PushText(message.novelTitle ?: NEW_CHAPTERS, chaptersOf(message))
        NotificationType.UNKNOWN_DEFAULT_OPEN_API -> PushText(SOMETHING_NEW, placeOf(message))
    }
}

/** "Titre · Chap. 12", or whichever of the two is known. */
private fun placeOf(message: PushMessage): String? =
    listOfNotNull(message.novelTitle, message.chapterNumber?.let { "Chap. $it" })
        .joinToString(" · ")
        .ifEmpty { null }

/** The reactions grouped on one message name the latest person, and count the others. */
private fun reactionOf(actor: String, count: Int): String = when {
    count > 2 -> "$actor et ${count - 1} autres ont réagi à ton message"
    count == 2 -> "$actor et 1 autre ont réagi à ton message"
    else -> "$actor a réagi à ton message"
}

private fun chaptersOf(message: PushMessage): String {
    val first = message.chapterNumber

    return when {
        message.eventCount > 1 && first != null -> "${message.eventCount} nouveaux chapitres, dès le chapitre $first"
        message.eventCount > 1 -> "${message.eventCount} nouveaux chapitres"
        first != null -> "Le chapitre $first est sorti"
        else -> "Un nouveau chapitre est sorti"
    }
}
