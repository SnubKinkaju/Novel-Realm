package com.novelrealm.mobile.app.notify.display

import com.novelrealm.client.model.NotificationType

private const val SOMEONE = "Quelqu’un"
private const val NEW_CHAPTERS = "Nouveaux chapitres"
private const val SOMETHING_NEW = "Nouvelle notification"

/** The words of a notification in the shade: who did what as the title, then where. */
data class PushText(val title: String, val body: String?)

/** The verbs are those of the inbox, in the present where the past would choose a gender. */
internal fun pushTextOf(message: PushMessage): PushText {
    val actor = message.actorPseudo ?: SOMEONE

    return when (message.type) {
        NotificationType.COMMENT_REPLY -> PushText("$actor a répondu à votre commentaire", placeOf(message))
        NotificationType.MENTION -> PushText("$actor vous mentionne", placeOf(message))
        NotificationType.REACTION -> PushText(reactionOf(actor, message.eventCount), placeOf(message))
        NotificationType.NEW_CHAPTER -> PushText(message.novelTitle ?: NEW_CHAPTERS, chaptersOf(message))
        NotificationType.UNKNOWN_DEFAULT_OPEN_API -> PushText(SOMETHING_NEW, placeOf(message))
    }
}

/** "Titre · Ch. 12", or whichever of the two is known. */
private fun placeOf(message: PushMessage): String? =
    listOfNotNull(message.novelTitle, message.chapterNumber?.let { "Ch. $it" })
        .joinToString(" · ")
        .ifEmpty { null }

/** The words of the row of the inbox: the latest reactor, and how many others. */
private fun reactionOf(actor: String, count: Int): String = when {
    count > 2 -> "$actor et ${count - 1} autres ont réagi à votre commentaire"
    count == 2 -> "$actor et 1 autre ont réagi à votre commentaire"
    else -> "$actor a réagi à votre commentaire"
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
