package com.novelrealm.mobile.core.data.chaptertext

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.sitetext.chikariFirstChapter
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val NOVEL = 3L
private const val EDITION = 9L
private const val CHAPTER = 12L

class ChapterTextTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun theChapterOfTheServerKeepsItsTextAsItCame() {
        val content = chikariFirstChapter()
        val text = chapterDetailResponse(chapterResponse(CHAPTER, NOVEL, 2, "La vigie"), content).toChapterText()

        assertEquals(content, text.content)
        assertEquals("La vigie", text.title)
        assertEquals(2, text.chapterNumber)
        assertNull(text.editionId)
    }

    @Test
    fun aTextReadFromASiteKeepsTheEditionAndTheAddressOfItsChapter() {
        val listed = chapterResponse(CHAPTER, NOVEL, 2, "La vigie").copy(editionId = EDITION, address = "/n/2")

        val text = chapterText(listed, "Texte")

        assertEquals(EDITION, text.editionId)
        assertEquals("/n/2", text.address)
        assertEquals(listed.createdAt, text.createdAt)
    }

    @Test
    fun theJsonOfAChapterOfTheServerDecodesAsItsText() {
        val chapter = chapterDetailResponse(chapterResponse(CHAPTER, NOVEL, 2, "La vigie"), "Texte")

        val text = json.decodeFromString(ChapterText.serializer(),
            json.encodeToString(ChapterDetailResponse.serializer(), chapter))

        assertEquals(chapter.toChapterText(), text)
    }
}
