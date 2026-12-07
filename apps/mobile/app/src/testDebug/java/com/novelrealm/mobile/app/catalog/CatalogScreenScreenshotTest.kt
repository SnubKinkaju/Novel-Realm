package com.novelrealm.mobile.app.catalog

import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import java.text.Normalizer
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The components of the kit, as the debug catalog shows them: its two index pages, then each family but one. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class CatalogScreenScreenshotTest(private val page: String) {
    @get:Rule val screenshots = ScreenshotRule()

    @Test
    fun eachPageOfTheCatalogKeepsItsLook() {
        screenshots.capture("catalog/${fileName(page)}") { CatalogScreen(page, {}, appearance = this) }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun pages(): List<Array<Any>> = (listOf("overview", "families") + families.map { it.route })
            .filterNot { it == RANDOM_FACE }
            .map { arrayOf(it) }

        // Its empty state draws a face EmptyScreen picks at random, which no two runs agree on.
        private const val RANDOM_FACE = "mihon-states"

        /** The route as a file name: "Thèmes de l’application" becomes "themes-de-l-application". */
        private fun fileName(route: String): String = Normalizer.normalize(route, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
    }
}
