package com.novelrealm.mobile.core.data.language

import android.content.Context
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], qualifiers = "fr", application = ScreenshotApplication::class)
class AppLocaleTest {
    private val initial = Locale.getDefault()

    @After
    fun restoreDefault() {
        Locale.setDefault(initial)
    }

    @Test
    fun goingBackToTheSystemLanguageBelowAndroid13ResetsTheDefaultLocale() {
        val context: Context = RuntimeEnvironment.getApplication()

        AppLocale.choose(context, "en")
        AppLocale.applyDefault(context)
        assertEquals("en", Locale.getDefault().language)

        AppLocale.choose(context, null)
        AppLocale.wrap(context)
        assertEquals("fr", Locale.getDefault().language)
    }
}
