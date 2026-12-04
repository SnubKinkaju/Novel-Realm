package com.novelrealm.mobile.core.network

import com.novelrealm.mobile.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val EXTERNAL_COVER = "https://covers.example.org/dune.jpg"

class ImageUrlFormatterTest {

    @Test
    fun missingPathHasNoUrl() {
        assertNull(resolveImageUrl(null))
        assertNull(resolveImageUrl(" "))
    }

    @Test
    fun absoluteUrlIsKept() {
        assertEquals(EXTERNAL_COVER, resolveImageUrl(EXTERNAL_COVER))
        assertEquals("http://covers.example.org/a.png", resolveImageUrl("http://covers.example.org/a.png"))
    }

    @Test
    fun uploadPathGetsTheBaseOfTheApi() {
        val expected = BuildConfig.BASE_URL.trimEnd('/') + "/uploads/avatar.png"

        assertEquals(expected, resolveImageUrl("/uploads/avatar.png"))
        assertEquals(expected, resolveImageUrl("uploads/avatar.png"))
    }
}
