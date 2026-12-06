package com.novelrealm.mobile.feature.inbox.alerts

import com.novelrealm.client.model.SocialNoticeResponse

private const val SOMEONE = "Quelqu’un"
private const val SOMETHING_NEW = "Nouvelle notification"

/** A piece of a headline: the names are [strong], the action is not. */
internal data class HeadlinePart(val text: String, val strong: Boolean = false)

/** What a row shows under its headline: the text acted on, the spoiler line in its place, or nothing. */
internal sealed interface NoticePreview {
    data class Text(val text: String) : NoticePreview
    data object Masked : NoticePreview
    data object None : NoticePreview
}

/** « Léa et 3 autres ont réagi à votre commentaire »: who, in bold, then what, in the « vous » of the app. */
internal fun NoticeGroup.headline(): List<HeadlinePart> {
    if (lead.kind == KIND_CHAPTER) return listOf(HeadlinePart(lead.novelTitle ?: "Roman", strong = true))

    val plural = people > 1
    val action = when (lead.kind) {
        KIND_REPLY -> " a répondu à votre commentaire"
        KIND_MENTION -> " vous mentionne"
        KIND_REACTION -> if (plural) " ont réagi à votre commentaire" else " a réagi à votre commentaire"
        KIND_FOLLOWER -> if (plural) " vous suivent" else " vous suit"
        KIND_REQUEST -> " souhaite vous suivre"
        KIND_ACCEPTED -> " a accepté votre demande d’abonnement"
        else -> null
    }

    return if (action == null) listOf(HeadlinePart(SOMETHING_NEW)) else names() + HeadlinePart(action)
}

/** One name, two names, or the latest name and how many others. */
private fun NoticeGroup.names(): List<HeadlinePart> {
    val named = actors.mapNotNull { it.pseudo?.takeIf(String::isNotBlank) }
    val first = HeadlinePart(named.firstOrNull() ?: SOMEONE, strong = true)
    val others = people - 1

    return when {
        others <= 0 -> listOf(first)
        others == 1 && named.size > 1 -> listOf(first, HeadlinePart(" et "), HeadlinePart(named[1], strong = true))
        else -> listOf(first, HeadlinePart(" et "), HeadlinePart(if (others == 1) "1 autre" else "$others autres",
            strong = true))
    }
}

internal fun SocialNoticeResponse.preview(): NoticePreview = when {
    kind == KIND_CHAPTER -> NoticePreview.Text(chapters())
    kind !in COMMENT_KINDS -> NoticePreview.None
    excerpt.isNullOrBlank() -> if (chapterId != null) NoticePreview.Masked else NoticePreview.None
    else -> NoticePreview.Text(excerpt.orEmpty())
}

private fun SocialNoticeResponse.chapters(): String = when {
    eventCount > 1 -> "$eventCount nouveaux chapitres"
    chapterNumber != null -> "Chapitre $chapterNumber"
    else -> "Nouveau chapitre"
}

/** « Les Marées d'Ardent · Ch. 10 · il y a 2 h »: where a comment was, then when. */
internal fun SocialNoticeResponse.metaLine(time: String): String {
    val place = if (kind in COMMENT_KINDS) listOfNotNull(novelTitle, chapterNumber?.let { "Ch. $it" }) else emptyList()

    return (place + time).filter(String::isNotBlank).joinToString(" · ")
}
