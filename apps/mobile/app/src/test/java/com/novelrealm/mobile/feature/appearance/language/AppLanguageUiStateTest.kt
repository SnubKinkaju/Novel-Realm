package com.novelrealm.mobile.feature.appearance.language

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageUiStateTest {

    @Test
    fun aLanguageIsNamedInItselfWithItsNameInTheCurrentLanguageUnder() {
        assertEquals(LanguageName("Français", "French"), languageName("fr", Locale.ENGLISH))
        assertEquals(LanguageName("English", "Anglais"), languageName("en", Locale.FRENCH))
    }

    @Test
    fun theCurrentLanguageShowsItsNameOnce() {
        assertEquals(LanguageName("Français", null), languageName("fr", Locale.FRENCH))
    }
}
