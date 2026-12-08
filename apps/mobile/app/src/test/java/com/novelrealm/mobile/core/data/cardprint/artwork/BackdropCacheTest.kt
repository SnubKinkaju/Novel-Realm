package com.novelrealm.mobile.core.data.cardprint.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BackdropCacheTest {
    @Test
    fun twoKeysOfTheSameSourceAreEqual() {
        val source = StringBuilder("cover")

        assertEquals(SourceIdentity(source), SourceIdentity(source))
        assertEquals(SourceIdentity(source).hashCode(), SourceIdentity(source).hashCode())
    }

    @Test
    fun twoSourcesWithTheSameContentAreDifferentKeys() {
        val first = SourceIdentity(StringBuilder("cover"))
        val second = SourceIdentity(StringBuilder("cover"))

        assertNotEquals(first, second)
    }
}
