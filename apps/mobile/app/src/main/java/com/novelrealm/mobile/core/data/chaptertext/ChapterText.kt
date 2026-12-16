package com.novelrealm.mobile.core.data.chaptertext

import com.novelrealm.mobile.core.data.chapter.Chapter

/**
 * The text of a chapter of the phone's database as the reader shows it: [id] is the local id of the chapter, and
 * [chapterNumber] the number the phone recognized in its name, -1 when it read none.
 */
data class ChapterText(
    val id: Long,
    val novelId: Long,
    val chapterNumber: Double,
    val title: String,
    val content: String,
)

/** [this] chapter with the text [content], read from its download, the cache or its site. */
fun Chapter.withText(content: String): ChapterText = ChapterText(id, novelId, chapterNumber, name, content)
