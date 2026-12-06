package com.novelrealm.mobile.core.ui.composer

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ComposerBarTest {

    @Test
    fun aQuickEmojiReplacesTheSelection() {
        val field = TextFieldValue("Superbe !", TextRange(8, 9))
        assertEquals(TextFieldValue("Superbe 🔥", TextRange(10)), field.insertAtSelection("🔥", 20))
    }

    @Test
    fun aQuickEmojiThatWouldPassTheLimitIsRefused() {
        assertNull(TextFieldValue("12345", TextRange(5)).insertAtSelection("🔥", 6))
    }
}
