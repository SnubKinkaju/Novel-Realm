package com.novelrealm.mobile.core.data.download

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.offline.AccountFolders
import com.novelrealm.mobile.core.data.offline.ChapterFiles
import com.novelrealm.mobile.core.data.offline.DownloadIndex
import com.novelrealm.mobile.core.data.offline.DownloadedShelf
import com.novelrealm.mobile.core.data.offline.scan
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.coroutines.CoroutineContext

private const val NOVEL = 3L
private const val READER = 7L
private const val OTHER = 8L
private const val OK = 200
private const val UNAUTHORIZED = 401
private const val MID_BATCH_MILLIS = 4_000L
private const val SETTLE_MILLIS = 1_000L

/** The downloads belong to the account signed in: the next member never sees them, and their owner finds them again. */
class DownloadRepositoryAccountTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true }
    private val tokens = TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() }
    private val session = SessionStore(tokens)
    private val requests = mutableListOf<String>()

    /** Answers `GET /api/chapters/{id}` as the API does: with the chapter under a token, with a 401 without one. */
    private val server = Interceptor { chain ->
        val id = chain.request().url.pathSegments.last().toLong()
        val token = tokens.getToken()
        val chapter = chapterDetailResponse(chapterResponse(id, NOVEL, id.toInt()), "Texte $id")

        requests += "${token ?: "no-token"} $id"

        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(if (token == null) UNAUTHORIZED else OK)
            .message("stub")
            .body(json.encodeToString(ChapterDetailResponse.serializer(), chapter).toResponseBody(
                "application/json".toMediaType()))
            .build()
    }

    private fun TestScope.downloads(
        scope: CoroutineScope,
        disk: CoroutineDispatcher = StandardTestDispatcher(testScheduler),
    ): DownloadRepository {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val client = OkHttpClient.Builder().addInterceptor(server).build()
        val fetcher = ChapterFetcher(client, "http://localhost/".toHttpUrl(), json, dispatcher)
        val folders = AccountFolders(folder.root)
        val files = ChapterFiles(folders.chapters(null), json)
        val shelf = DownloadedShelf(files, DownloadIndex(files::scan), disk, folders)
        val store = DownloadQueueStore(null, null, folders::queue)

        return DownloadRepository(shelf, fetcher, store, DownloadSettingsStore(InMemorySharedPreferences()), scope)
            .also { session.register(it.session) }
    }

    /** The switches of account run in the background scope, which [TestScope.advanceUntilIdle] does not wait for. */
    private fun TestScope.settle() {
        advanceTimeBy(SETTLE_MILLIS)
        runCurrent()
    }

    private fun signIn(userId: Long) = session.onAuthenticated("token-$userId", "Membre $userId", userId)

    private fun request(count: Long) =
        DownloadRequest(novelDetailResponse(NOVEL), (1L..count).map { chapterResponse(it, NOVEL, it.toInt()) })

    @Test
    fun theNextAccountNeverSeesTheDownloadsWhichComeBackWithTheirAccount() = runTest {
        val downloads = downloads(backgroundScope)

        signIn(READER)
        settle()
        downloads.enqueue(request(2L)).join()
        downloads.run { null }
        downloads.enqueue(request(5L)).join()
        downloads.pause()
        session.onLoggedOut()
        signIn(OTHER)
        settle()

        assertTrue(downloads.downloaded.value.isEmpty())
        assertTrue(downloads.queue.value.items.isEmpty())

        session.onLoggedOut()
        signIn(READER)
        settle()

        assertEquals(setOf(1L, 2L), downloads.downloaded.value[NOVEL])
        assertEquals(listOf(3L, 4L, 5L), downloads.queue.value.items.map { it.chapterId })
    }

    @Test
    fun aRunCutBySignOutNeverAsksWithoutATokenNorSpendsAnAttempt() = runTest {
        val downloads = downloads(backgroundScope)

        signIn(READER)
        settle()
        downloads.enqueue(request(100L)).join()

        val run = async { downloads.run { null } }

        advanceTimeBy(MID_BATCH_MILLIS)
        session.onLoggedOut()

        assertEquals(DownloadRun.DONE, run.await())

        settle()
        signIn(READER)
        settle()

        val left = downloads.queue.value.items

        assertTrue(requests.none { it.startsWith("no-token") })
        assertTrue(left.isNotEmpty())
        assertTrue(left.all { it.state == DownloadPhase.QUEUED && it.attempts == 0 })
        assertEquals(100, left.size + downloads.downloaded.value[NOVEL].orEmpty().size)
    }

    @Test
    fun aRunStartingAsTheSessionEndsNeverAsksWithoutATokenNorSpendsAnAttempt() = runTest {
        val disk = HookedDispatcher(StandardTestDispatcher(testScheduler))
        val downloads = downloads(backgroundScope, disk)

        signIn(READER)
        settle()
        downloads.enqueue(request(3L)).join()
        disk.onNext = { session.onLoggedOut() }

        assertEquals(DownloadRun.DONE, downloads.run { null })

        settle()
        signIn(READER)
        settle()

        val left = downloads.queue.value.items

        assertTrue(requests.isEmpty())
        assertEquals(3, left.size)
        assertTrue(left.all { it.state == DownloadPhase.QUEUED && it.attempts == 0 })
    }

    @Test
    fun theFirstQueueOfTheDeviceOutlivesASignOutThatFollowsIt() = runTest {
        val downloads = downloads(backgroundScope)

        signIn(READER)
        settle()
        downloads.enqueue(request(2L)).join()
        settle()
        session.onLoggedOut()
        settle()
        signIn(READER)
        settle()

        assertEquals(listOf(1L, 2L), downloads.queue.value.items.map { it.chapterId })
    }

    @Test
    fun signedOutNothingIsQueuedNorDownloaded() = runTest {
        val downloads = downloads(backgroundScope)

        downloads.enqueue(request(3L)).join()

        assertEquals(DownloadRun.DONE, downloads.run { null })
        assertTrue(downloads.queue.value.items.isEmpty())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun theDownloadsOfTheVersionsBeforeAccountsGoToTheFirstAccountThatSignsIn() = runTest {
        val legacy = File(folder.root, "downloads/$NOVEL")
        val chapter = chapterDetailResponse(chapterResponse(1L, NOVEL, 1), "Texte 1")

        legacy.mkdirs()
        File(legacy, "1.json").writeText(json.encodeToString(ChapterDetailResponse.serializer(), chapter))

        val downloads = downloads(backgroundScope)

        signIn(READER)
        settle()

        assertEquals(setOf(1L), downloads.downloaded.value[NOVEL])

        session.onLoggedOut()
        signIn(OTHER)
        settle()

        assertTrue(downloads.downloaded.value.isEmpty())
    }

    @Test
    fun aDeletedAccountLeavesNoDownloadOnTheDevice() = runTest {
        val downloads = downloads(backgroundScope)

        signIn(READER)
        settle()
        downloads.enqueue(request(2L)).join()
        downloads.run { null }
        session.onAccountDeleted()
        settle()

        assertFalse(File(folder.root, "downloads/accounts/$READER").exists())
        assertFalse(File(folder.root, "download-queues/$READER.journal").exists())
    }
}

/** Runs [onNext] once, at its next dispatch: for a run of the queue, its first read of the disk, after its checks. */
private class HookedDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
    @Volatile var onNext: (() -> Unit)? = null

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        val hook = onNext

        onNext = null
        hook?.invoke()
        delegate.dispatch(context, block)
    }
}
