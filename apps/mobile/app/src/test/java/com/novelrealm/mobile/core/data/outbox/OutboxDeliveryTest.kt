package com.novelrealm.mobile.core.data.outbox

import com.novelrealm.client.api.SocialPublicationApi
import com.novelrealm.client.model.CreateSocialPostRequest
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.data.communitypick.AwaitNovelLink
import com.novelrealm.mobile.core.data.communitypick.CommunityPickRepository
import com.novelrealm.mobile.core.data.communitypick.SeededNovel
import com.novelrealm.mobile.core.data.communitypick.linkChapter
import com.novelrealm.mobile.core.data.communitypick.linkNovel
import com.novelrealm.mobile.core.data.communitypick.readNovel
import com.novelrealm.mobile.core.data.composer.ComposerRepository
import com.novelrealm.mobile.core.data.composer.DraftBook
import com.novelrealm.mobile.core.data.composer.PostDraft
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.data.publication.socialPost
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.testing.unusedApi
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class OutboxDeliveryTest {

    /** What the sending of a post did, in order: the sync flushed, the link lane asked, the post published. */
    private val steps = mutableListOf<String>()
    private val requests = mutableListOf<CreateSocialPostRequest>()
    private val phases = mutableListOf<OutboxPhase>()

    private val publication = object : SocialPublicationApi by unusedApi<SocialPublicationApi>() {
        override suspend fun publish(idempotencyKey: String, createSocialPostRequest: CreateSocialPostRequest):
            SocialPostResponse {
            steps += "post"
            requests += createSocialPostRequest

            return socialPost(1, text = createSocialPostRequest.text)
        }
    }

    private val track = object : OutboxTrack {
        override fun holds() = true

        override fun phase(phase: OutboxPhase) {
            phases += phase
        }

        override fun uploaded(draft: PostDraft) = Unit

        override fun published(post: SocialPostResponse) = Unit
    }

    /** Sends [draft], the link lane giving [tides] the server's work 30 and its chapter 3 the id 303 when [links]. */
    private suspend fun send(fixture: DatabaseFixture, tides: SeededNovel, draft: PostDraft, links: Boolean = true) {
        val await = AwaitNovelLink(CommunityPickRepository(fixture.handler), { novelId ->
            steps += "link"

            if (links) {
                fixture.linkNovel(novelId, 30, 33)
                fixture.linkChapter(tides.chapter(3).id, 303)
            }
        }, { steps += "flush" }, budget = 1.seconds)

        val servers = OutboxServers(ComposerRepository(unusedApi(), unusedApi()),
            SocialPublicationRepository(unusedApi(), unusedApi(), publication, unusedApi(), unusedApi()),
            OutboxSteps(links = await::await))

        OutboxDelivery(draft, servers, track).run()
    }

    private fun book(tides: SeededNovel) = DraftBook("Les Marées", localNovelId = tides.novel.id,
        localChapterId = tides.chapter(3).id, chapterNumber = 3)

    @Test
    fun aPostOnANovelOfThePhoneFlushesTheSyncThenLinksItThenPublishesByTheServersIds() = runTest {
        val fixture = DatabaseFixture.open()
        val tides = fixture.readNovel("Les Marées", 5, read = 3)

        send(fixture, tides, PostDraft(text = "Le phare", book = book(tides)))

        assertEquals(listOf("flush", "link", "post"), steps)
        assertEquals(listOf(30L, 303L), requests.map { it.novelId } + requests.map { it.chapterId })
    }

    @Test
    fun aDraftOnANovelTheServerCannotLinkWaitsForARetryAndPublishesNothing() = runTest {
        val fixture = DatabaseFixture.open()
        val tides = fixture.readNovel("Les Marées", 5, read = 3)

        send(fixture, tides, PostDraft(text = "Le phare", book = book(tides)), links = false)

        assertEquals(listOf("flush", "link"), steps)
        assertEquals(listOf<OutboxPhase>(OutboxPhase.Failed(PostFailure.Unlinked)), phases)
        assertEquals(emptyList<CreateSocialPostRequest>(), requests)
    }

    @Test
    fun aPostOnTheWholeNovelOrWithoutBookNamesNoChapter() = runTest {
        val fixture = DatabaseFixture.open()
        val tides = fixture.readNovel("Les Marées", 5, read = 3)

        send(fixture, tides, PostDraft(text = "Tout le roman", book = book(tides).copy(wholeNovel = true)))
        send(fixture, tides, PostDraft(text = "Sans livre"))

        assertEquals(listOf("flush", "link", "post", "post"), steps)
        assertEquals(listOf(30L to null, null to null), requests.map { it.novelId to it.chapterId })
    }
}
