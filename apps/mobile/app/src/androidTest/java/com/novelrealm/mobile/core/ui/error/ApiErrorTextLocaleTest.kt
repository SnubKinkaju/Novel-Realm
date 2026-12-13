package com.novelrealm.mobile.core.ui.error

import android.content.Context
import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.network.ApiResult
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ApiErrorTextLocaleTest {
    @Test
    fun namedContentAndQuantitiesResolveAgainAfterALanguageChange() {
        val english = localized(Locale.ENGLISH)
        val french = localized(Locale.FRENCH)
        val shelf = ApiResult.Error(409, "", reason = "SHELF_NAME_TAKEN", args = mapOf("name" to "100%")).toUiText()
        val wait = ApiResult.Error(429, "", reason = "TOO_MANY_ATTEMPTS", args = mapOf("minutes" to "1")).toUiText()

        assertEquals("You already have a shelf named “100%”.", shelf.resolve(english))
        assertEquals("Vous avez déjà une étagère nommée « 100% »", shelf.resolve(french))
        assertEquals("Too many attempts. Try again in 1 minute.", wait.resolve(english))
        assertEquals("Trop de tentatives. Réessayez dans 1 minute.", wait.resolve(french))
    }

    private fun localized(locale: Locale): Context {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val config = Configuration(context.resources.configuration).apply { setLocale(locale) }

        return context.createConfigurationContext(config)
    }
}
