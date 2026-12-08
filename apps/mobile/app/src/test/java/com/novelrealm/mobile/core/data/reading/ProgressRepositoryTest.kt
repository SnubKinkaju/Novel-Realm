package com.novelrealm.mobile.core.data.reading

import com.novelrealm.mobile.core.data.offline.PendingProgress
import com.novelrealm.mobile.core.data.offline.PendingProgressStore
import com.novelrealm.mobile.core.data.session.AccountKey
import com.novelrealm.mobile.core.network.ApiErrorKind
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import java.io.IOException
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

private const val CHAPTER_ID = 5L
private const val NOT_FOUND = 404
private const val TOO_MANY = 429
private const val UNAVAILABLE = 503
private val READER = AccountKey("7")
private val OTHER = AccountKey("8")

class ProgressRepositoryTest {

    private val store = PendingProgressStore(InMemorySharedPreferences()).apply { onSessionStarted(READER) }
    private val api = FakeChapterProgressApi()
    private val repository = ProgressRepository(api, store)
    private val sent = mutableListOf<Long>()

    private fun unauthorized(): Nothing =
        throw HttpException(Response.error<Unit>(HTTP_UNAUTHORIZED, "".toResponseBody()))

    private fun failWith(code: Int): Nothing = throw HttpException(Response.error<Unit>(code, "".toResponseBody()))

    private fun finishedOffline() {
        store.finished(CHAPTER_ID)
        api.onFinish = { sent += it }
    }

    @Test
    fun aPositionTheServerCannotReachWaitsToBeSent() = runTest {
        api.onSavePosition = { _, _ -> throw IOException("offline") }

        repository.savePosition(CHAPTER_ID, 40)

        assertEquals(listOf(PendingProgress(CHAPTER_ID, percent = 40)), store.pending.value)
    }

    @Test
    fun aPositionSavedWhileTheServerFailsForNowWaitsToBeSent() = runTest {
        api.onSavePosition = { _, _ -> failWith(UNAVAILABLE) }

        repository.savePosition(CHAPTER_ID, 40)

        assertEquals(listOf(PendingProgress(CHAPTER_ID, percent = 40)), store.pending.value)
    }

    @Test
    fun aQueuedPositionOutlastsALimitOfTheServerAndGoesOnceItIsRefusedForGood() = runTest {
        store.positioned(CHAPTER_ID, 40)
        api.onSavePosition = { _, _ -> failWith(TOO_MANY) }

        val limited = repository.sendPending()
        val kept = store.pending.value
        api.onSavePosition = { _, _ -> failWith(NOT_FOUND) }

        assertFalse(limited)
        assertEquals(listOf(PendingProgress(CHAPTER_ID, percent = 40)), kept)
        assertTrue(repository.sendPending())
        assertTrue(store.pending.value.isEmpty())
    }

    @Test
    fun aPositionWhoseAnswerDoesNotDecodeIsNotKeptOffline() = runTest {
        api.onSavePosition = { _, _ -> throw SerializationException("older contract") }

        val result = repository.savePosition(CHAPTER_ID, 40)

        assertEquals(ApiErrorKind.Decode, (result as ApiResult.Error).kind)
        assertTrue(store.pending.value.isEmpty())
    }

    @Test
    fun signedOutNothingIsSentAndTheProgressWaitsForItsAccount() = runTest {
        finishedOffline()
        store.onSessionEnded()

        assertTrue(repository.sendPending())
        assertTrue(sent.isEmpty())

        store.onSessionStarted(READER)

        assertEquals(listOf(PendingProgress(CHAPTER_ID, finished = true)), store.pending.value)
    }

    @Test
    fun theNextAccountNeverSendsTheProgressOfThePrevious() = runTest {
        finishedOffline()
        store.onSessionEnded()
        store.onSessionStarted(OTHER)

        repository.sendPending()

        assertTrue(sent.isEmpty())
    }

    @Test
    fun aProgressRefusedForAnExpiredTokenWaitsForItsAccountToSignInAgain() = runTest {
        store.finished(CHAPTER_ID)
        api.onFinish = {
            store.onSessionEnded()
            unauthorized()
        }

        assertFalse(repository.sendPending())

        store.onSessionStarted(READER)

        assertEquals(listOf(PendingProgress(CHAPTER_ID, finished = true)), store.pending.value)
    }

    @Test
    fun aFinishSentAsTheTokenExpiresWaitsUnderTheAccountThatMadeIt() = runTest {
        api.onFinish = {
            store.onSessionEnded()
            unauthorized()
        }

        repository.finish(CHAPTER_ID)
        store.onSessionStarted(READER)

        assertEquals(listOf(PendingProgress(CHAPTER_ID, finished = true)), store.pending.value)
    }
}
