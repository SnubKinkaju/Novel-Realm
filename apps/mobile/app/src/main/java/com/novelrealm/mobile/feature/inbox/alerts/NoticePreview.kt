package com.novelrealm.mobile.feature.inbox.alerts

import com.novelrealm.client.model.SocialNoticeResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText

/** What a row shows under its headline: the text acted on, the spoiler line in its place, or nothing. */
internal sealed interface NoticePreview {
    data class Text(val text: UiText) : NoticePreview
    data object Masked : NoticePreview
    data object None : NoticePreview
}

internal fun SocialNoticeResponse.preview(): NoticePreview = when {
    kind == KIND_CHAPTER -> NoticePreview.Text(chapters())
    kind !in COMMENT_KINDS -> NoticePreview.None
    excerpt.isNullOrBlank() -> if (chapterId != null) NoticePreview.Masked else NoticePreview.None
    else -> NoticePreview.Text(UiText.Raw(excerpt))
}

private fun SocialNoticeResponse.chapters(): UiText = when {
    eventCount > 1 -> UiText.Plural(R.plurals.inbox_notice_new_chapters, eventCount)
    chapterNumber != null -> UiText.Resource(R.string.inbox_notice_chapter_number, listOf(chapterNumber))
    else -> UiText.Resource(R.string.inbox_notice_new_chapter)
}

/** Independent place and time parts; the short chapter label is localized at composition. */
internal fun SocialNoticeResponse.metaLine(time: String): List<UiText> = buildList {
    if (kind in COMMENT_KINDS) {
        novelTitle?.takeIf(String::isNotBlank)?.let { add(UiText.Raw(it)) }
        chapterNumber?.let { add(UiText.Resource(R.string.inbox_notice_chapter_short, listOf(it))) }
    }

    time.takeIf(String::isNotBlank)?.let { add(UiText.Raw(it)) }
}
