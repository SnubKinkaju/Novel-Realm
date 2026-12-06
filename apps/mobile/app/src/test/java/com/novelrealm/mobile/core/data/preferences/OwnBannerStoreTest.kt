package com.novelrealm.mobile.core.data.preferences

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class OwnBannerStoreTest {
    @Test
    fun aNewBannerForgetsTheColourOfThePreviousOne() {
        val storage = InMemorySharedPreferences()
        val store = OwnBannerStore(storage)

        store.remember(7, "/banners/a.webp")
        store.sampled("/banners/a.webp", SEED)
        assertEquals(OwnBanner(7, "/banners/a.webp", SEED), OwnBannerStore(storage).banner.value)

        store.remember(7, "/banners/b.webp")
        assertEquals(OwnBanner(7, "/banners/b.webp", null), store.banner.value)
    }

    @Test
    fun aColourSampledFromAReplacedBannerIsIgnored() {
        val store = OwnBannerStore(InMemorySharedPreferences())
        store.remember(7, "/banners/b.webp")

        store.sampled("/banners/a.webp", SEED)

        assertEquals(OwnBanner(7, "/banners/b.webp", null), store.banner.value)
    }

    private companion object {
        const val SEED = 0xFF336699.toInt()
    }
}
