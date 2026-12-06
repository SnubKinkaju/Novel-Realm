package com.novelrealm.mobile.core.data.composer

import com.novelrealm.client.api.SocialPublicationApi
import com.novelrealm.client.model.CreateSocialPostRequest
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.data.publication.socialPost
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.unusedApi
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.HttpException
import retrofit2.Response

class PostOutboxRepositoryTest {
    @get:Rule
    val dispatcher = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private var account: String? = "A"
    private val signedIn = MutableStateFlow(true)
    private var offline = true
    private var gate: CompletableDeferred<Unit>? = null
    private var expiring = false
    private var reading: (() -> Unit)? = null
    private var signingOut: Thread? = null

    /** Each post the server received, with the account signed in when it arrived. */
    private val received = mutableListOf<Pair<String?, String?>>()

    private val publication = object : SocialPublicationApi by unusedApi<SocialPublicationApi>() {
        override suspend fun publish(idempotencyKey: String, createSocialPostRequest: CreateSocialPostRequest):
            SocialPostResponse {
            gate?.await()
            received += account to createSocialPostRequest.text

            if (expiring) expire()

            if (offline) throw IOException("offline")

            return socialPost(received.size.toLong(), text = createSocialPostRequest.text)
        }
    }

    private val scope = CoroutineScope(dispatcher.dispatcher)
    private val publications = SocialPublicationRepository(unusedApi(), unusedApi(), publication, unusedApi(),
        unusedApi(), scope)
    private val outbox by lazy {
        PostOutboxRepository(scope, PostDraftStore(folder.root, { account }, "outbox"),
            OutboxServers(ComposerRepository(unusedApi(), unusedApi()), publications), signedIn)
    }

    @Test
    fun aFailedPostIsNeitherShownNorSentNorReclaimedUnderTheNextAccount() {
        outbox.send(PostDraft(text = "Le texte de A"))

        switchAccount("B")

        val shown = outbox.status.value
        outbox.retry()

        val reclaimed = outbox.reclaim()
        outbox.abandon()

        assertEquals(OutboxState.Idle, shown)
        assertNull(reclaimed)
        assertEquals(listOf("A" to "Le texte de A"), received)
        assertEquals("Le texte de A", slotOf("A").load()?.text)
    }

    @Test
    fun aFailedPostComesBackToItsAuthorAfterAnotherAccount() {
        val draft = PostDraft(text = "Le texte de A")
        outbox.send(draft)

        switchAccount("B")
        switchAccount("A")

        val restored = outbox.status.value
        offline = false
        outbox.retry()

        assertEquals(OutboxState.Failed(draft, "Publication interrompue."), restored)
        assertEquals(listOf("A" to "Le texte de A", "A" to "Le texte de A"), received)
        assertNull(slotOf("A").load())
    }

    @Test
    fun aPostCutBySignOutStaysWithItsAuthorAndNeverGoesUnderTheNext() {
        offline = false
        gate = CompletableDeferred()
        outbox.send(PostDraft(text = "Le texte de A"))

        switchAccount("B")
        gate?.complete(Unit)
        dispatcher.dispatcher.scheduler.advanceUntilIdle()

        assertEquals(OutboxState.Idle, outbox.status.value)
        assertEquals(emptyList<Pair<String?, String?>>(), received)
        assertEquals("Le texte de A", slotOf("A").load()?.text)
    }

    @Test
    fun aSentPostIsNotShownToTheNextAccount() {
        offline = false
        outbox.send(PostDraft(text = "Le texte de A"))

        val sent = outbox.status.value
        switchAccount("B")

        assertEquals(OutboxState.Sent(socialPost(1, text = "Le texte de A")), sent)
        assertEquals(OutboxState.Idle, outbox.status.value)
    }

    @Test
    fun anOutboxBuiltSignedOutOffersTheFailedPostWhenItsAuthorSignsIn() {
        val draft = PostDraft(text = "Le texte de A")
        slotOf("A").save(draft)
        account = null
        signedIn.value = false

        val signedOut = outbox.status.value
        signIn("A")

        assertEquals(OutboxState.Idle, signedOut)
        assertEquals(OutboxState.Failed(draft, "Publication interrompue."), outbox.status.value)
    }

    @Test
    fun aSessionExpiredByThePublishItselfKeepsThePostForItsAuthor() {
        val draft = PostDraft(text = "Le texte de A")
        offline = false
        expiring = true
        outbox.send(draft)

        val expired = outbox.status.value
        signIn("A")

        val restored = outbox.status.value
        outbox.retry()

        assertEquals(OutboxState.Idle, expired)
        assertEquals(OutboxState.Failed(draft, "Publication interrompue."), restored)
        assertEquals(listOf("A" to "Le texte de A", "A" to "Le texte de A"), received)
        assertNull(slotOf("A").load())
    }

    @Test
    fun aSignInSeenLateByTheOutboxNeverShowsThePostOnceItsAuthorSignedOut() {
        slotOf("A").save(PostDraft(text = "Le texte de A"))
        account = null
        signedIn.value = false

        val late = PostOutboxRepository(scope, PostDraftStore(folder.root, { signOutWhileRead() }, "outbox"),
            OutboxServers(ComposerRepository(unusedApi(), unusedApi()), publications), signedIn)
        account = "A"
        reading = { account = null; late.onSessionEnded() }
        signedIn.value = true
        signingOut?.join()
        account = "B"

        assertEquals(OutboxState.Idle, late.status.value)
    }

    /**
     * Returns the account, while [reading] signs it out on another thread, as a sign-out between the read and its
     * use.
     */
    private fun signOutWhileRead(): String? {
        val read = account
        val signOut = reading ?: return read

        reading = null
        signingOut = Thread(signOut).apply { start(); join(SIGN_OUT_WAIT_MILLIS) }

        return read
    }

    /** What the session store does on a sign-out, then on the sign-in of [next], in the same process. */
    private fun switchAccount(next: String) {
        account = null
        signedIn.value = false
        outbox.onSessionEnded()
        dispatcher.dispatcher.scheduler.advanceUntilIdle()

        signIn(next)
    }

    private fun signIn(next: String) {
        account = next
        signedIn.value = true
        dispatcher.dispatcher.scheduler.advanceUntilIdle()
    }

    /** What the network layer does when the server refuses the token of the call under way: the session ends first. */
    private fun expire(): Nothing {
        expiring = false
        account = null
        signedIn.value = false
        outbox.onSessionEnded()

        throw HttpException(Response.error<Unit>(HTTP_UNAUTHORIZED, "".toResponseBody()))
    }

    private fun slotOf(owner: String) = PostDraftStore(folder.root, { owner }, "outbox")

    private companion object {
        const val HTTP_UNAUTHORIZED = 401
        const val SIGN_OUT_WAIT_MILLIS = 300L
    }
}
