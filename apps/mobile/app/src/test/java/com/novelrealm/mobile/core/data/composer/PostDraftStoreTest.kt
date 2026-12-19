package com.novelrealm.mobile.core.data.composer

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PostDraftStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var account: String? = "7"
    private val store by lazy { PostDraftStore(folder.root, { account }, "draft") }

    @Test
    fun erasingAnAccountAfterSignOutRemovesItsDraftQueueAndImagesOnly() {
        val queue = PostDraftStore(folder.root, { account }, "outbox")
        val images = folder.newFolder("images")
        val picture = File(images, "mine.jpg").apply { createNewFile() }
        val other = File(images, "theirs.jpg").apply { createNewFile() }
        val draft = PostDraft(images = listOf(DraftImage(picture.path, 10, 10)))
        store.save(draft)
        queue.saveQueue(listOf(draft), "7")
        account = "70"
        store.save(PostDraft(images = listOf(DraftImage(other.path, 10, 10))))
        account = null

        store.erase("7")
        queue.erase("7")

        assertFalse(picture.exists())
        assertTrue(queue.loadQueue("7").isEmpty())
        account = "7"
        assertNull(store.load())
        account = "70"
        assertEquals(other.path, store.load()?.images?.single()?.path)
        assertTrue(other.exists())
    }

    @Test
    fun aDraftComesBackForItsAccountOnly() {
        val book = DraftBook("Les Marées d'Ardent", localNovelId = 3, chapterNumber = 12)
        val draft = PostDraft(text = "Brouillon", book = book)

        store.save(draft)

        val restored = store.load()
        account = "8"

        assertEquals(draft, restored)
        assertNull(store.load())
    }

    @Test
    fun anEmptiedDraftIsForgottenWithItsImages() {
        val picture = folder.newFile("picture.jpg")
        store.save(PostDraft(images = listOf(DraftImage(picture.path, 10, 10))))

        store.save(PostDraft(book = DraftBook("Les Marées d'Ardent", localNovelId = 3)))

        assertNull(store.load())
        assertFalse(picture.exists())
    }

    @Test
    fun theOutboxKeepsTheImagesOfADraftItTookOver() {
        val picture = folder.newFile("taken.jpg")
        val draft = PostDraft(images = listOf(DraftImage(picture.path, 10, 10)))
        store.save(draft)

        store.discard(draft, keepImages = true)

        assertNull(store.load())
        assertTrue(File(picture.path).exists())
    }
}
