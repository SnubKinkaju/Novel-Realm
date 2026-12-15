package com.novelrealm.mobile.core.data.source.index

import com.novelrealm.mobile.core.data.source.definition.ContentRating
import com.novelrealm.mobile.core.data.source.index.ExtensionFileException.TooNew
import com.novelrealm.mobile.core.data.source.index.ExtensionFileException.Unreadable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private fun site(schema: Int = 1, minAppEngine: Int = 1, rating: String = "mixed") =
    """{"schema":$schema,"revision":3,"minAppEngine":$minAppEngine,"key":"chikari","name":"Chikari",""".plus(
        """"language":"en","baseUrl":"https://chikari.moe","kotlin":"Chikari","contentRating":"$rating",""",
    ).plus(""""comesLater":{"anything":[1,2]}}""").encodeToByteArray()

private fun failureOf(block: () -> Unit): Throwable? = runCatching(block).exceptionOrNull()

class ExtensionDecoderTest {

    @Test
    fun aKeyTheAppDoesNotKnowIsSkipped() {
        val site = ExtensionDecoder.site(site())

        assertEquals("chikari", site.key)
        assertEquals(3, site.revision)
        assertEquals(ContentRating.MIXED, site.contentRating)
    }

    @Test
    fun aValueTheAppDoesNotKnowFallsBackToItsDefault() {
        assertEquals(ContentRating.SAFE, ExtensionDecoder.site(site(rating = "spicy")).contentRating)
    }

    @Test
    fun aFileOfANewerSchemaIsRefused() {
        assertTrue(failureOf { ExtensionDecoder.site(site(schema = AppEngine.FILE_SCHEMA + 1)) } is TooNew)
    }

    @Test
    fun aFileForANewerEngineIsRefused() {
        assertTrue(failureOf { ExtensionDecoder.site(site(minAppEngine = AppEngine.VERSION + 1)) } is TooNew)
    }

    @Test
    fun aFileForANewerAppIsRefusedEvenWhenItsShapeChanged() {
        val reshaped = """{"schema":2,"minAppEngine":1,"sites":"elsewhere"}""".encodeToByteArray()

        assertTrue(failureOf { ExtensionDecoder.index(reshaped) } is TooNew)
    }

    @Test
    fun aFileThatIsNotJsonOrLacksAFieldIsUnreadable() {
        assertTrue(failureOf { ExtensionDecoder.site("<html>".encodeToByteArray()) } is Unreadable)
        assertTrue(failureOf { ExtensionDecoder.site("""{"schema":1,"minAppEngine":1}""".toByteArray()) } is Unreadable)
    }
}
