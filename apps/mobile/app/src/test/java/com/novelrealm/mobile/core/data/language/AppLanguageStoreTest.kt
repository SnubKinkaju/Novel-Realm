package com.novelrealm.mobile.core.data.language

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageStoreTest {
    @Test
    fun theFirstShippedSystemLanguageWinsWithEnglishAsTheFallback() {
        assertEquals("fr", supportedLanguage("de-DE,fr-CA,en-US"))
        assertEquals("en", supportedLanguage("en-GB,fr-FR"))
        assertEquals("en", supportedLanguage("de-DE,ja-JP"))
        assertEquals("en", supportedLanguage(""))
    }
}
