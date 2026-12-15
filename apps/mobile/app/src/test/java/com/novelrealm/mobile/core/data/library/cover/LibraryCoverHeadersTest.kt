package com.novelrealm.mobile.core.data.library.cover

import com.novelrealm.client.model.EditionResponse
import com.novelrealm.client.model.LibraryNovelEditionResponse
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.source.chikari.ChikariSource
import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import com.novelrealm.mobile.core.network.ApiResult
import java.io.File
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val CHIKARI = SiteDefinition(
    schema = 1,
    revision = 1,
    minAppEngine = 1,
    key = "chikari",
    name = "Chikari",
    language = "en",
    baseUrl = "https://chikari.moe",
    kotlin = "Chikari",
)

/** Novel [id] of the library, read in an edition of the site [source]. */
private fun readOn(id: Long, source: String) = LibraryNovelEditionResponse(
    edition = EditionResponse(address = "/novels/$id", chapterCount = null, id = id, language = "en",
        lastCheckedAt = null, novelId = id, source = source),
    novel = followedNovel(id),
)

class LibraryCoverHeadersTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun eachNovelTakesTheHeadersOfTheAddedSourceOfItsSiteAndTheOthersNone() = runTest {
        val filters = FilterDataCache(File(folder.root, "chikari.json"), backgroundScope)
        val chikari = ChikariSource(CHIKARI, OkHttpClient(), filters)
        val asked = mutableListOf<String>()
        val library = listOf(readOn(1, "chikari"), readOn(2, "chikari"), readOn(3, "novelbin"))
        val headers = LibraryCoverHeaders({ ApiResult.Success(library) }, { key ->
            asked += key
            chikari.takeIf { key == "chikari" }
        }, StandardTestDispatcher(testScheduler))

        val byNovel = headers.byNovel()

        assertEquals(setOf(1L, 2L), byNovel.keys)
        assertEquals("https://chikari.moe/", byNovel[2]?.get("Referer"))
        assertEquals(listOf("chikari", "novelbin"), asked)
    }

    @Test
    fun aLibraryTheServerDidNotGiveHasNoHeaders() = runTest {
        val headers = LibraryCoverHeaders({ ApiResult.Error(null, "Connection reset") }, { null },
            StandardTestDispatcher(testScheduler))

        assertEquals(emptyMap<Long, Map<String, String>>(), headers.byNovel())
    }
}
