package com.novelrealm.mobile.feature.settings.storage

import android.content.Context
import android.content.res.Configuration
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileSizeTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    private fun speaking(locale: Locale): Context =
        app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(locale) })

    @Test
    fun theUnitsFollowTheLanguageOfTheApp() {
        val french = speaking(Locale.FRANCE).fileSize(683_000_000)
        val english = speaking(Locale.US).fileSize(683_000_000)

        assertTrue(french, french.startsWith("683") && french.endsWith("Mo"))
        assertTrue(english, english.startsWith("683") && english.endsWith("MB"))
    }

    @Test
    fun aFrenchSizeUnderTenKeepsOneDecimalAfterAComma() {
        val size = speaking(Locale.FRANCE).fileSize(2_100_000_000)

        assertTrue(size, size.startsWith("2,1") && size.endsWith("Go"))
    }

    @Test
    fun aNegativeSizeIsShownAsNothingUsed() {
        val french = speaking(Locale.FRANCE)

        assertEquals(french.fileSize(0), french.fileSize(-1))
    }
}
