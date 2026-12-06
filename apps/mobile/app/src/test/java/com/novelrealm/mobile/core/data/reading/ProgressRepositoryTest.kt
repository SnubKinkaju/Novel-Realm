package com.novelrealm.mobile.core.data.reading

import com.novelrealm.mobile.core.data.offline.PendingProgress
import com.novelrealm.mobile.core.data.offline.PendingProgressStore
import com.novelrealm.mobile.core.network.ApiErrorKind
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import java.io.IOException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CHAPTER_ID = 5L

class ProgressRepositoryTest {

    private val store = PendingProgressStore(InMemorySharedPreferences())
    private val api = FakeChapterProgressApi()
    private val repository = ProgressRepository(api, store)

    @Test
    fun aPositionTheServerCannotReachWaitsToBeSent() = runTest {
        api.onSavePosition = { _, _ -> throw IOException("offline") }

        repository.savePosition(CHAPTER_ID, 40)

        assertEquals(listOf(PendingProgress(CHAPTER_ID, percent = 40)), store.pending.value)
    }

    @Test
    fun aPositionWhoseAnswerDoesNotDecodeIsNotKeptOffline() = runTest {
        api.onSavePosition = { _, _ -> throw SerializationException("older contract") }

        val result = repository.savePosition(CHAPTER_ID, 40)

        assertEquals(ApiErrorKind.Decode, (result as ApiResult.Error).kind)
        assertTrue(store.pending.value.isEmpty())
    }
}
