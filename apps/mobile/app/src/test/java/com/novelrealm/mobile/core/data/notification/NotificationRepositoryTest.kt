package com.novelrealm.mobile.core.data.notification

import com.novelrealm.client.model.NotificationType
import com.novelrealm.client.model.PageResponseNotificationResponse
import com.novelrealm.client.model.SourceKind
import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

private val SERVER_PAGE = """
    {"content":[{"id":5,"seq":12,"type":"MENTION","actorId":2,"actorPseudo":"Bob","actorAvatarUrl":null,"novelId":1,
    "novelTitle":"Roman","novelCoverUrl":null,"chapterId":10,"chapterNumber":3,"chapterTitle":"Trois",
    "commentKind":"PASSAGE_COMMENT","commentId":8,"blockIndex":4,"excerpt":"Salut","read":false,
    "createdAt":"2026-12-01T10:00:00Z","eventCount":1}],"page":0,"size":20,"totalElements":1,"totalPages":1}
""".trimIndent()

// The settings of the Json of the app (di/AppContainer).
private val JSON = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

class NotificationRepositoryTest {

    @Test
    fun theListAsksForTheFilterAndThePageGiven() = runTest {
        val requests = mutableListOf<Pair<Boolean, Int>>()
        val notificationApi = FakeNotificationApi().apply {
            onList = { unreadOnly, page ->
                requests += unreadOnly to page
                notificationPage(listOf(notification(id = 1)))
            }
        }

        val result = NotificationRepository(notificationApi).list(unreadOnly = true, page = 2)

        assertEquals(listOf(true to 2), requests)
        assertEquals(ApiResult.Success(notificationPage(listOf(notification(id = 1)))), result)
    }

    @Test
    fun theCatchUpAsksTheUnreadAfterItsSeqAPageAtATime() = runTest {
        val queries = mutableListOf<NotificationQuery>()
        val notificationApi = FakeNotificationApi().apply {
            onQuery = { query ->
                queries += query
                notificationPage(listOf(notification(id = 13)))
            }
        }

        val result = NotificationRepository(notificationApi).unreadAfter(12)

        val expected = NotificationQuery(unreadOnly = true, after = 12, page = 0, size = CATCH_UP_PAGE_SIZE)

        assertEquals(listOf(expected), queries)
        assertEquals(ApiResult.Success(listOf(notification(id = 13))), result)
    }

    @Test
    fun theLatestSeqIsThatOfTheNewestNotificationOrZero() = runTest {
        val notificationApi = FakeNotificationApi()
        val repository = NotificationRepository(notificationApi)

        assertEquals(ApiResult.Success(0L), repository.latestSeq())

        notificationApi.onQuery = { notificationPage(listOf(notification(id = 40).copy(seq = 41))) }
        assertEquals(ApiResult.Success(41L), repository.latestSeq())
    }

    // The generated model marks its enums contextual; with no serializer registered, the enum's own one must decode.
    @Test
    fun theEnumsOfANotificationDecodeFromTheJsonOfTheServer() {
        val notification = JSON.decodeFromString<PageResponseNotificationResponse>(SERVER_PAGE).content.single()

        assertEquals(NotificationType.MENTION, notification.type)
        assertEquals(SourceKind.PASSAGE_COMMENT, notification.commentKind)
    }

    // An installed app keeps its inbox when a newer server sends a type it does not know yet.
    @Test
    fun aTypeANewerServerAddsDecodesAsUnknownInsteadOfFailingThePage() {
        val page = SERVER_PAGE.replace("\"MENTION\"", "\"BADGE_EARNED\"")

        val notification = JSON.decodeFromString<PageResponseNotificationResponse>(page).content.single()

        assertEquals(NotificationType.UNKNOWN_DEFAULT_OPEN_API, notification.type)
    }
}
