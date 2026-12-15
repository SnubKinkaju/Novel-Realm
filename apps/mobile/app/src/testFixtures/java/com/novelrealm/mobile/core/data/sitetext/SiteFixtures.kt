package com.novelrealm.mobile.core.data.sitetext

import com.novelrealm.client.model.EditionResponse
import com.novelrealm.mobile.core.data.chaptercache.CacheClock
import com.novelrealm.mobile.core.data.chaptercache.CacheFolders
import com.novelrealm.mobile.core.data.chaptercache.ChapterCache
import com.novelrealm.mobile.core.data.chaptertext.ChapterTextSource
import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.catalogue.Source
import com.novelrealm.mobile.core.data.source.chikari.ChikariSource
import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.recorded
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import java.io.File
import kotlin.time.Duration
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/** The novel of the recorded answers of chikari.moe. */
const val CHIKARI_SLUG = "i-shall-seal-the-heavens"

/** The edition of the chapters the tests read. */
const val CHIKARI_EDITION = 9L

/** The request of the chapter list of [CHIKARI_SLUG], as Chikari sends it. */
const val CHIKARI_LIST = "/api/novels/$CHIKARI_SLUG/chapters?offset=0&limit=100"

/** The request of chapter 1 of [CHIKARI_SLUG]. */
const val CHIKARI_READ = "/api/novels/$CHIKARI_SLUG/chapters/1/read"

private val Chikari = SiteDefinition(
    schema = 1,
    revision = 1,
    minAppEngine = 1,
    key = "chikari",
    name = "Chikari",
    language = "en",
    baseUrl = "https://chikari.moe",
    kotlin = "Chikari",
)

/** chikari.moe as recorded under src/test/resources/extensions/chikari: its chapters 3, 2.5 and 1, 3 locked. */
fun recordedChikari(request: Request): SiteAnswer? = when (request.url.encodedPath) {
    "/api/novels/$CHIKARI_SLUG/chapters" -> SiteAnswer(recorded("chikari/chapters.json"))
    CHIKARI_READ -> SiteAnswer(recorded("chikari/read.json"))
    "/api/novels/$CHIKARI_SLUG/chapters/3/read" -> SiteAnswer(recorded("chikari/read-locked.json"))
    else -> null
}

/** The text of chapter 1 as chikari.moe serves it, and as the server stored it when it read the chapter there. */
fun chikariFirstChapter(): String =
    Json.parseToJsonElement(recorded("chikari/read.json")).jsonObject.getValue("body").jsonPrimitive.content

/**
 * The edition of novel [novelId] on chikari.moe, as the server lists a novel it read before the phones did: at the
 * path of its page, as the Chikari source names it.
 */
fun chikariEdition(novelId: Long) = EditionResponse(
    address = "/novels/$CHIKARI_SLUG",
    chapterCount = null,
    id = CHIKARI_EDITION,
    language = "en",
    lastCheckedAt = null,
    novelId = novelId,
    source = "chikari",
)

/** The source of chikari.moe over [client], its filters kept under [folder]. */
fun TestScope.chikariSource(client: OkHttpClient, folder: File): ChikariSource =
    ChikariSource(Chikari, client, FilterDataCache(File(folder, "chikari-filters.json"), backgroundScope))

/** A chapter cache under [folder] on the clock of the test, which saves its indexes at once. */
fun TestScope.chapterCache(folder: File, now: () -> Long = { 0L }): ChapterCache {
    val folders = CacheFolders(File(folder, "chapter-cache"), File(folder, "chapter-cache-index"))

    return ChapterCache(folders, backgroundScope, StandardTestDispatcher(testScheduler), CacheClock(now, Duration.ZERO))
}

/** The texts of chapters of chikari.moe: read there through [source] when there is one, else from [server]. */
fun TestScope.siteFirstTexts(
    source: Source?,
    server: ChapterTextSource,
    cache: ChapterCache,
    log: (String) -> Unit = {},
): SiteFirstChapterText {
    val lookup = SiteLookup(
        editions = { novelId -> listOf(chikariEdition(novelId)) },
        source = { key -> source?.takeIf { key == "chikari" } },
    )

    val sites = SiteChapterText(lookup, SiteChapterLists(cache), StandardTestDispatcher(testScheduler))

    return SiteFirstChapterText(sites, server, cache, log)
}
