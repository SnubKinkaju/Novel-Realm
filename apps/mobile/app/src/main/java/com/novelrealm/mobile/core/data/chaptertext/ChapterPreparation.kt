package com.novelrealm.mobile.core.data.chaptertext

/**
 * What makes a chapter ready to open beyond its text, off the main thread: its words shaped with the reader's type, and
 * once the server knows the chapter, the marks under its paragraphs fetched and its paragraphs hashed, which the marks
 * and the passage it opens on land by.
 */
interface ChapterPreparation {

    /** Shapes the words of [content], the text of the local chapter [chapterId], from the paragraph [block]. */
    fun shapeText(chapterId: Long, content: String, block: Int)

    suspend fun fetchMarks(serverChapterId: Long)

    suspend fun hashText(serverChapterId: Long, content: String)
}
