package com.novelrealm.mobile.feature.inbox.alerts

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText

internal data class NoticeHeadline(val text: UiText, val strong: List<UiText> = emptyList())

/** A notice headline is one translated sentence; the actor arguments are styled by range in the screen. */
internal fun NoticeGroup.headline(): NoticeHeadline {
    if (lead.kind == KIND_CHAPTER) return chapterHeadline()

    val actors = actors.mapNotNull { it.pseudo?.takeIf(String::isNotBlank) }
    val actor = UiText.Resource(R.string.inbox_notice_someone_name)
    val first = actors.firstOrNull()?.let { UiText.Raw(it) } ?: actor

    return when (lead.kind) {
        KIND_REPLY -> headline(R.string.inbox_notice_reply_headline, first)
        KIND_MENTION -> headline(R.string.inbox_notice_mention_headline, first)
        KIND_REACTION -> groupedHeadline(first, GroupedHeadlineResources(R.string.inbox_notice_reaction_one_headline,
            R.string.inbox_notice_reaction_two_headline, R.plurals.inbox_notice_reaction_many_headline))
        KIND_FOLLOWER -> groupedHeadline(first, GroupedHeadlineResources(R.string.inbox_notice_follower_one_headline,
            R.string.inbox_notice_follower_two_headline, R.plurals.inbox_notice_follower_many_headline))
        KIND_REQUEST -> headline(R.string.inbox_notice_request_headline, first)
        KIND_ACCEPTED -> headline(R.string.inbox_notice_accepted_headline, first)
        else -> NoticeHeadline(UiText.Resource(R.string.inbox_notice_generic_headline))
    }
}

private fun headline(id: Int, actor: UiText) = NoticeHeadline(UiText.Resource(id, listOf(actor)), listOf(actor))

private data class GroupedHeadlineResources(val one: Int, val two: Int, val many: Int)

private fun NoticeGroup.groupedHeadline(first: UiText, resources: GroupedHeadlineResources): NoticeHeadline {
    val names = actors.mapNotNull { it.pseudo?.takeIf(String::isNotBlank) }
    val second = names.getOrNull(1)?.let { UiText.Raw(it) }
    val others = people - 1

    return when {
        people <= 1 -> headline(resources.one, first)
        people == 2 && second != null ->
            NoticeHeadline(UiText.Resource(resources.two, listOf(first, second)), listOf(first, second))
        else -> NoticeHeadline(UiText.Plural(resources.many, others, listOf(first, others)), listOf(first))
    }
}

private fun NoticeGroup.chapterHeadline(): NoticeHeadline {
    val title = lead.novelTitle?.takeIf(String::isNotBlank)?.let { UiText.Raw(it) }
        ?: UiText.Resource(R.string.inbox_notice_novel_fallback)

    return NoticeHeadline(title, listOf(title))
}

