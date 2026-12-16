package com.novelrealm.mobile.core.data.cover

import com.novelrealm.mobile.core.database.networkNovel
import java.io.File
import java.security.MessageDigest
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val COVER = "https://alpha.example.org/covers/river.jpg"

private val IMAGE = byteArrayOf(1, 2, 3, 4)

class CoverCacheTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val cache by lazy { CoverCache { folder.root } }

    private val novel = networkNovel().copy(id = 1, thumbnailUrl = COVER,
        favoriteAt = Instant.fromEpochMilliseconds(1))

    @Test
    fun aLibraryCoverIsNamedAfterTheMd5OfItsAddress() {
        val file = cache.getCoverFile(COVER)

        assertEquals(File(folder.root, "covers/${md5(COVER)}"), file)
        assertNull(cache.getCoverFile(null))
    }

    @Test
    fun aCustomCoverIsKeptUnderTheSha256OfItsImageOnce() {
        val hash = cache.setCustomCoverToCache(IMAGE.inputStream())
        val again = cache.setCustomCoverToCache(IMAGE.inputStream())

        assertEquals(sha256(IMAGE), hash)
        assertEquals(hash, again)
        assertTrue(checkNotNull(cache.getCustomCoverFile(hash)).readBytes().contentEquals(IMAGE))
        assertEquals(listOf(hash), File(folder.root, "covers/custom").list()?.toList())
        assertTrue(cache.hasCustomCover(novel.copy(customCover = hash)))
        assertFalse(cache.hasCustomCover(novel))
    }

    @Test
    fun aNovelLeavingTheLibraryLeavesItsCoverButKeepsItsCustomCover() {
        val hash = cache.setCustomCoverToCache(IMAGE.inputStream())
        val withCustom = novel.copy(customCover = hash)

        checkNotNull(cache.getCoverFile(COVER)).writeBytes(IMAGE)

        assertEquals(1, withCustom.removeCovers(cache))
        assertFalse(checkNotNull(cache.getCoverFile(COVER)).exists())
        assertTrue(cache.hasCustomCover(withCustom))
        assertEquals(0, withCustom.removeCovers(cache))
    }

    @Test
    fun deletingWithTheCustomCoverDeletesBoth() {
        val hash = cache.setCustomCoverToCache(IMAGE.inputStream())

        checkNotNull(cache.getCoverFile(COVER)).writeBytes(IMAGE)

        assertEquals(2, cache.deleteFromCache(novel.copy(customCover = hash), deleteCustomCover = true))
        assertFalse(checkNotNull(cache.getCustomCoverFile(hash)).exists())
    }
}

private fun md5(text: String): String = digest("MD5", text.toByteArray())

private fun sha256(bytes: ByteArray): String = digest("SHA-256", bytes)

private fun digest(algorithm: String, bytes: ByteArray): String =
    MessageDigest.getInstance(algorithm).digest(bytes).joinToString("") { "%02x".format(it) }
