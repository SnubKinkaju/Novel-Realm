package com.novelrealm.mobile.core.data.messagecache

import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMessageResponse
import com.novelrealm.client.model.UnreadResponse
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val KEPT_MESSAGES = 30
private const val KEPT_CONVERSATIONS = 20
private const val INBOX = "inbox.json"
private const val CONVERSATION = "conversation-"

/** The first page of the inbox as it last loaded, so the list draws before the network answers. */
@Serializable
data class CachedInbox(val rows: List<DirectConversationResponse>, val next: String? = null,
    val unread: UnreadResponse? = null)

/** A conversation and its latest messages as they last loaded. */
@Serializable
data class CachedConversation(val chat: DirectConversationResponse, val messages: List<DirectMessageResponse>,
    val before: Long? = null)

/**
 * The messages of the signed-in member kept on the device, one folder per account so another account never reads
 * them: the inbox, and the latest page of the conversations opened most recently.
 */
class MessagingCacheStore(private val root: File, private val account: () -> Long?, private val json: Json,
    private val dispatcher: CoroutineDispatcher) {

    suspend fun inbox(): CachedInbox? = read(INBOX)

    suspend fun saveInbox(inbox: CachedInbox) = write(INBOX, json.encodeToString(CachedInbox.serializer(), inbox))

    suspend fun conversation(id: Long): CachedConversation? = read("$CONVERSATION$id.json")

    suspend fun saveConversation(page: CachedConversation) {
        val kept = page.copy(messages = page.messages.takeLast(KEPT_MESSAGES))
        write("$CONVERSATION${page.chat.id}.json", json.encodeToString(CachedConversation.serializer(), kept))
        withContext(dispatcher) { folder()?.let(::trimConversations) }
    }

    private fun folder(): File? = account()?.let { File(root, it.toString()) }

    private fun trimConversations(folder: File) {
        val pages = folder.listFiles { file -> file.name.startsWith(CONVERSATION) }.orEmpty()

        pages.sortedByDescending { it.lastModified() }.drop(KEPT_CONVERSATIONS).forEach { it.delete() }
    }

    private suspend inline fun <reified T> read(name: String): T? = withContext(dispatcher) {
        val file = folder()?.let { File(it, name) }?.takeIf { it.isFile } ?: return@withContext null

        try {
            json.decodeFromString<T>(file.readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }

    private suspend fun write(name: String, text: String) = withContext(dispatcher) {
        val folder = folder() ?: return@withContext

        try {
            folder.mkdirs()
            File(folder, name).writeText(text)
        } catch (_: IOException) {
            // A cache that cannot be written only costs the next cold start its instant list.
        }
    }
}
