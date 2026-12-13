package com.novelrealm.mobile.feature.novel.selection

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText

fun markReadUpToLabel(chapterNumber: Int): UiText =
    UiText.Resource(R.string.novel_mark_read_up_to_label, listOf(chapterNumber))

fun readFailure(chapterNumbers: List<Int>, read: Boolean): UiText = UiText.Plural(
    if (read) R.plurals.novel_mark_read_failed_message else R.plurals.novel_mark_unread_failed_message,
    chapterNumbers.size, listOf(chapterNumbers.singleOrNull() ?: chapterNumbers.size),
)

fun bookmarkFailure(chapterNumbers: List<Int>): UiText = UiText.Plural(
    R.plurals.novel_bookmark_failed_message, chapterNumbers.size,
    listOf(chapterNumbers.singleOrNull() ?: chapterNumbers.size),
)
