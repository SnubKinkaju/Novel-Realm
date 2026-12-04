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
    {"content":[{"id":5,"type":"MENTION","actorId":2,"actorPseudo":"Bob","actorAvatarUrl":null,"novelId":1,
    "novelTitle":"Roman","novelCoverUrl":null,"chapterId":10,"chapterNumber":3,"chapterTitle":"Trois",
    "commentKind":"PASSAGE_COMMENT","commentId":8,"blockIndex":4,"excerpt":"Salut","read":false,
    "createdAt":"2026-12-01T10:00:00Z"}],"page":0,"size":20,"totalElements":1,"totalPages":1}
""".trimIndent()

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

    // The generated model marks its enums contextual; with no serializer registered, the enum's own one must decode.
    @Test
    fun theEnumsOfANotificationDecodeFromTheJsonOfTheServer() {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        val notification = json.decodeFromString<PageResponseNotificationResponse>(SERVER_PAGE).content.single()

        assertEquals(NotificationType.MENTION, notification.type)
        assertEquals(SourceKind.PASSAGE_COMMENT, notification.commentKind)
    }
}
