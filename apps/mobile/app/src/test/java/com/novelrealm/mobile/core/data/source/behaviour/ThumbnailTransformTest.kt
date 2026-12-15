package com.novelrealm.mobile.core.data.source.behaviour

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Test

private fun rule(text: String): ThumbnailTransform =
    ThumbnailTransform.of(Json.decodeFromString(JsonElement.serializer(), text))

class ThumbnailTransformTest {

    @Test
    fun theNamedTransformsChangeTheAddress() {
        val resized = "https://site.test/up/cover-175x238.jpg"

        assertEquals("https://site.test/up/cover.jpg", rule("\"stripWordPressSize\"").apply(resized))
        assertEquals("https://site.test/cover.jpg", rule("\"forceHttps\"").apply("http://site.test/cover.jpg"))
        assertEquals("https://site.test/cover.jpg", rule("\"trim\"").apply("  https://site.test/cover.jpg "))
    }

    @Test
    fun aReplaceRuleRewritesWhatItsRegexMatches() {
        val transform = rule("""{"replaceRegex": "/thumbs/", "with": "/full/"}""")

        assertEquals("https://site.test/full/cover.jpg", transform.apply("https://site.test/thumbs/cover.jpg"))
    }

    @Test
    fun theTransformsApplyInTurn() {
        val transforms = listOf(rule("\"trim\""), rule("\"stripWordPressSize\""), rule("\"forceHttps\""))

        assertEquals("https://site.test/cover.png", transforms.applyTo(" http://site.test/cover-80x120.png "))
    }

    @Test(expected = IllegalArgumentException::class)
    fun aNameThisBuildDoesNotKnowIsRefused() {
        rule("\"unwrapImageProxy\"")
    }

    @Test(expected = IllegalArgumentException::class)
    fun aReplaceRuleWithoutItsRegexIsRefused() {
        rule("""{"with": "/full/"}""")
    }
}
