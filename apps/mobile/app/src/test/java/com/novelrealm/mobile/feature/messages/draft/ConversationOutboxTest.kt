package com.novelrealm.mobile.feature.messages.draft

import androidx.lifecycle.SavedStateHandle
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.novelrealm.client.api.DirectMessageApi
import com.novelrealm.client.api.MessageReportApi
import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.MessageKind
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.core.data.messages.MessageRepository
import com.novelrealm.mobile.feature.messages.conversation.ConversationUiState
import com.novelrealm.mobile.feature.messages.thread.ConversationUpdates
import java.io.IOException
import kotlinx.coroutines.test.runTest
import com.novelrealm.mobile.core.data.messages.MessageUuidSerializer
import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit

private val wireJson = Json { serializersModule = SerializersModule { contextual(UUID::class, MessageUuidSerializer) } }

class ConversationOutboxTest {
    private val chat = DirectConversationResponse(false, 8, null, DirectMemberResponse(null, 2, "Margaux"), false,
        false, ConversationStatus.ACTIVE, 0)
    private val book = MessageShareResponse(null, null, null, null, 5, "Le Nom du vent", null, null, false, false)
    private var state = ConversationUiState(chat = chat)
    private val server = FailingServer()
    private val outbox = ConversationOutbox(ConversationUpdates({ state }) { state = it(state) }, repository(),
        SavedStateHandle())

    @Test
    fun aCardWithTextGoesAsTwoMessagesTheCardFirst() = runTest {
        state = state.copy(draft = MessageDraft("Lisez-le", MessageKind.NOVEL, share = book))

        outbox.send()

        assertEquals(listOf(MessageKind.NOVEL, MessageKind.TEXT), state.pending.map { it.draft.kind })
        assertEquals(2, server.bodies.size)
        assertTrue(server.bodies.first().contains(""""kind":"NOVEL""""))
        assertTrue(server.bodies.last().contains("Lisez-le"))
        assertEquals(MessageDraft(), state.draft)
    }

    @Test
    fun withoutNetworkMessagesWaitAndGoAgainWhenItReturns() = runTest {
        state = state.copy(draft = MessageDraft("Hello"))

        outbox.send()
        assertTrue(state.pending.single().waiting)

        outbox.online()

        assertEquals(2, server.bodies.size)
        assertEquals(server.bodies.first(), server.bodies.last())
    }

    @Test
    fun aServerRefusalFailsTheMessageAndAForbiddenOneClosesTheField() = runTest {
        server.code = 500
        state = state.copy(draft = MessageDraft("Hello"))

        outbox.send()
        assertTrue(state.pending.single().failed)
        assertEquals(1, state.notices.size)

        server.code = 403
        outbox.retry(state.pending.single().clientId)
        assertTrue(state.refused)
    }

    private fun repository(): MessageRepository {
        val retrofit = Retrofit.Builder().baseUrl("http://localhost/")
            .client(OkHttpClient.Builder().addInterceptor(server).build())
            .addConverterFactory(wireJson.asConverterFactory("application/json".toMediaType()))
            .build()

        return MessageRepository(retrofit.create(DirectMessageApi::class.java),
            retrofit.create(MessageReportApi::class.java))
    }

    /** Records each body, then fails without a network, or with [code] when it is set. */
    private class FailingServer : Interceptor {
        val bodies = mutableListOf<String>()
        var code: Int? = null

        override fun intercept(chain: Interceptor.Chain): Response {
            bodies += Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()

            val status = code ?: throw IOException("offline")

            return Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(status)
                .message("stub").body("{}".toResponseBody("application/json".toMediaType())).build()
        }
    }
}
