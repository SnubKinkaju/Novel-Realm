package com.novelrealm.mobile.core.designsystem.jumptolatest

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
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
        assertEquals(UiText.Resource(R.string.kit_jump_latest_description), jumpDescription(0))
        assertEquals(UiText.Plural(R.plurals.kit_jump_message_count, 1, listOf("1")), jumpDescription(1))
        assertEquals(UiText.Plural(R.plurals.kit_jump_message_count, 3, listOf("3")), jumpDescription(3))
    }
}
