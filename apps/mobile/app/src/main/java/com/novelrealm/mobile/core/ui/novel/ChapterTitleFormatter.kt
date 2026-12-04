package com.novelrealm.mobile.core.ui.novel

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse

private const val UNTITLED_CHAPTER_PREFIX = "Chapitre "

/** The title to show: a chapter's title is sometimes blank, and every screen falls back the same way. */
val ChapterResponse.displayTitle: String
    get() = displayTitle(title, chapterNumber)

val ChapterDetailResponse.displayTitle: String
    get() = displayTitle(title, chapterNumber)

private fun displayTitle(title: String, chapterNumber: Int): String =
    title.takeIf { it.isNotBlank() } ?: "$UNTITLED_CHAPTER_PREFIX$chapterNumber"
