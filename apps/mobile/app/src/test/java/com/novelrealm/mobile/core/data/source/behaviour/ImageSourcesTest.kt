package com.novelrealm.mobile.core.data.source.behaviour

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val ATTRIBUTES = listOf("data-src", "data-lazy-src", "srcset", "src")

private fun image(html: String): Element =
    checkNotNull(Jsoup.parse(html, "https://site.test/novel/").selectFirst("img"))

class ImageSourcesTest {

    @Test
    fun theFirstAttributeOfTheListWinsAndIsMadeAbsolute() {
        val element = image("""<img data-lazy-src="/up/lazy.jpg" data-src="/up/real.jpg" src="data:image/gif,R0">""")

        assertEquals("https://site.test/up/real.jpg", imageOf(element, ATTRIBUTES))
    }

    @Test
    fun aSrcsetGivesItsLargestCandidate() {
        val srcset = listOf("a-110.jpg 110w", "a-350.jpg 350w", "a-175.jpg 175w")
            .joinToString { "https://site.test/$it" }
        val element = image("""<img srcset="$srcset">""")

        assertEquals("https://site.test/a-350.jpg", imageOf(element, ATTRIBUTES))
    }

    @Test
    fun aSrcsetWithoutDescriptorsGivesTheAddressThatSortsLast() {
        assertEquals("https://site.test/b.jpg", largestOfSrcSet("https://site.test/a.jpg, https://site.test/b.jpg"))
    }

    @Test
    fun anImageWithoutAnyOfTheAttributesHasNoAddress() {
        assertNull(imageOf(image("""<img alt="cover">"""), ATTRIBUTES))
    }
}
