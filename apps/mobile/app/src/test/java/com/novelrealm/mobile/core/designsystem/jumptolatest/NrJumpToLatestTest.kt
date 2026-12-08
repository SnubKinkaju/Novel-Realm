package com.novelrealm.mobile.core.designsystem.jumptolatest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NrJumpToLatestTest {
    @Test
    fun theJumpButtonCountsNewMessagesUpToNinetyNine() {
        assertNull(jumpCount(0))
        assertEquals("4", jumpCount(4))
        assertEquals("99", jumpCount(99))
        assertEquals("99+", jumpCount(100))
    }

    @Test
    fun theJumpButtonSaysOneNewMessageInTheSingular() {
        assertEquals("Aller au dernier message", jumpDescription(0))
        assertEquals("1 nouveau message, aller au dernier", jumpDescription(1))
        assertEquals("3 nouveaux messages, aller au dernier", jumpDescription(3))
    }
}
