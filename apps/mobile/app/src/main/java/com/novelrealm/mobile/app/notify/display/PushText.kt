package com.novelrealm.mobile.app.notify.display

import com.novelrealm.client.model.NotificationType
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText

/** The words of a notification in the shade: who did what as the title, then where. */
data class PushText(val title: UiText, val body: UiText?)

/** The verbs stay in the present so the actor’s gender does not change the message. */
internal fun pushTextOf(message: PushMessage): PushText {
    val actor = message.actorPseudo?.let(UiText::Raw) ?: UiText.Resource(R.string.notification_someone_label)
    val place = placeOf(message)

    return when (message.type) {
        NotificationType.COMMENT_REPLY -> PushText(UiText.Resource(R.string.notification_reply_title,
            listOf(actor)), place)
        NotificationType.MENTION -> PushText(UiText.Resource(R.string.notification_mention_title,
            listOf(actor)), place)
        NotificationType.REACTION -> PushText(reactionOf(actor, message.eventCount), place)
        NotificationType.NEW_CHAPTER -> PushText(message.novelTitle?.let(UiText::Raw)
            ?: UiText.Resource(R.string.notification_new_chapters_title), chaptersOf(message))
        NotificationType.UNKNOWN_DEFAULT_OPEN_API -> PushText(
            UiText.Resource(R.string.notification_unknown_title), place)
    }
}

/** Keeps the novel title as content while localizing the chapter label. */
private fun placeOf(message: PushMessage): UiText? {
    val title = message.novelTitle?.let(UiText::Raw)
    val chapter = message.chapterNumber?.let {
        UiText.Resource(R.string.notification_chapter_number_short, listOf(UiText.Raw(it.toString())))
    }

    return when {
        title != null && chapter != null -> UiText.Resource(R.string.notification_place_message, listOf(title, chapter))
        title != null -> title
        else -> chapter
    }
}

/** The words of the row of the inbox: the latest reactor, and how many others. */
private fun reactionOf(actor: UiText, count: Int): UiText = if (count > 1) {
    val others = count - 1
    UiText.Plural(R.plurals.notification_reaction_others_title, others, listOf(actor, others))
} else UiText.Resource(R.string.notification_reaction_one_title, listOf(actor))

private fun chaptersOf(message: PushMessage): UiText {
    val first = message.chapterNumber

    return when {
        message.eventCount > 1 && first != null -> UiText.Plural(R.plurals.notification_chapters_from_message,
            message.eventCount, listOf(message.eventCount, UiText.Raw(first.toString())))
        message.eventCount > 1 -> UiText.Plural(R.plurals.notification_chapters_count_message,
            message.eventCount)
        first != null -> UiText.Resource(R.string.notification_chapter_released_message,
            listOf(UiText.Raw(first.toString())))
        else -> UiText.Resource(R.string.notification_chapter_new_message)
    }
}
