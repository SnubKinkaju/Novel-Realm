package com.novelrealm.mobile.feature.socialfeed.timeline

import com.novelrealm.mobile.R
import com.novelrealm.client.api.PostModerationApi
import com.novelrealm.client.api.SocialFeedApi
import com.novelrealm.client.api.SocialPublicationApi
import com.novelrealm.client.model.CursorPageResponseSocialPostResponse
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.data.account.MemberApiFixture
import com.novelrealm.mobile.core.data.composer.ComposerRepository
import com.novelrealm.mobile.core.data.composer.PostDraftStore
import com.novelrealm.mobile.core.data.outbox.OutboxServers
import com.novelrealm.mobile.core.data.outbox.PostOutboxRepository
import com.novelrealm.mobile.core.data.publication.SocialFeedRepository
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.data.publication.socialPost
import com.novelrealm.mobile.core.data.publication.withoutPublication
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.unusedApi
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FeedViewModelTest {
    @get:Rule val dispatcher = MainDispatcherRule()
    @get:Rule val folder = TemporaryFolder()

    private val withdrawn = mutableListOf<Long>()
    private var remaining: SocialPostResponse? = null
    private val hidden = mutableListOf<Long>()

    @Test
    fun liftingALocalMarkCarriesTheRevealIntoThePostWithoutFetchingItAgain() {
        val post = socialPost(2, text = "Ending").copy(spoiler = true)
        val model = loaded(post)

        model.onAction(FeedAction.Reveal(post))

        assertEquals(post, model.uiState.value.revealed[post.id])
    }

    @Test
    fun undoRestoresAHiddenPostToTheFeed() {
        val post = socialPost(2)
        val kept = socialPost(1)
        val model = loaded(post, kept)

        model.onAction(FeedAction.Hide(post))

        assertEquals(listOf(post.id), hidden)
        assertEquals(listOf(kept), model.uiState.value.visible)

        val notice = model.uiState.value.shownNotices.single()

        assertEquals(UiText.Resource(R.string.common_undo), notice.actionLabel)
        model.onAction(FeedAction.Noticed(notice.id, NrNoticeResult.Performed))

        assertEquals(emptyList<Long>(), hidden)
        assertEquals(listOf(post, kept), model.uiState.value.visible)
        assertEquals(emptyList<Any>(), model.uiState.value.shownNotices)
    }

    @Test
    fun mutingAnAuthorImmediatelyRemovesTheirPostsWithoutASuccessNotice() {
        val post = socialPost(2)
        val model = loaded(post)

        model.onAction(FeedAction.Mute(post))

        assertEquals(setOf(post.author.id), model.uiState.value.silenced)
        assertEquals(emptyList<Any>(), model.uiState.value.visible)
        assertEquals(emptyList<Any>(), model.uiState.value.shownNotices)
    }

    @Test
    fun confirmingABlockRemovesTheAuthorsPostsWithoutAnotherNotice() {
        val first = socialPost(2)
        val second = socialPost(1)
        val kept = socialPost(3).copy(author = first.author.copy(id = 9))
        val model = loaded(first, kept, second)

        model.onAction(FeedAction.AskBlock(first))

        assertEquals(first, model.uiState.value.blocking)

        model.onAction(FeedAction.Block)

        assertEquals(null, model.uiState.value.blocking)
        assertEquals(listOf(kept), model.uiState.value.visible)
        assertEquals(emptyList<Any>(), model.uiState.value.shownNotices)
    }

    @Test
    fun retriesTheOlderPageWhileArrivalsWaitAboveTheVisiblePosts() {
        val first = socialPost(2)
        val arrival = first.copy(id = 3)
        val older = first.copy(id = 1)
        val cursors = mutableListOf<String?>()
        val model = model { cursor ->
            cursors += cursor

            when (cursors.size) {
                1 -> CursorPageResponseSocialPostResponse(listOf(first), "tail")
                2 -> CursorPageResponseSocialPostResponse(listOf(arrival, first), "tail")
                3 -> throw IOException("offline")
                else -> CursorPageResponseSocialPostResponse(listOf(older), null)
            }
        }

        model.onAction(FeedAction.Refresh)
        model.onAction(FeedAction.Poll)
        model.onAction(FeedAction.More)
        model.onAction(FeedAction.Poll)
        model.onAction(FeedAction.Retry)

        assertEquals(listOf(null, null, "tail", "tail"), cursors)
        assertEquals(listOf(arrival), model.uiState.value.pending)
        assertEquals(listOf(first, older), model.uiState.value.posts)
    }

    @Test
    fun aRetriedRefreshKeepsWithdrawalsMadeDuringTheLoadAndWhileOffline() {
        val first = socialPost(3, text = "Keep the discussion").copy(mine = true, replyCount = 1)
        val second = socialPost(2, text = "Remove entirely").copy(mine = true)
        val last = socialPost(1)
        val waiting = CompletableDeferred<CursorPageResponseSocialPostResponse>()
        var calls = 0
        val model = model {
            when (++calls) {
                1 -> CursorPageResponseSocialPostResponse(listOf(first, second, last), null)
                2 -> CursorPageResponseSocialPostResponse(listOf(first, second), "tail")
                3 -> waiting.await()
                else -> CursorPageResponseSocialPostResponse(listOf(last), null)
            }
        }

        model.onAction(FeedAction.Refresh)
        model.onAction(FeedAction.Refresh)
        model.withdraw(first)
        waiting.completeExceptionally(IOException("offline"))
        model.withdraw(second)
        model.onAction(FeedAction.Retry)

        assertEquals(4, calls)
        assertEquals(listOf(first.withoutPublication(), last), model.uiState.value.visible)
    }

    @Test
    fun withdrawingKeepsTheDiscussionEvenWhenItsFirstReplyArrivedDuringUndo() {
        val original = socialPost(5, text = "My words").copy(mine = true)
        val page = CursorPageResponseSocialPostResponse(listOf(original), null)
        val delayed = CompletableDeferred<CursorPageResponseSocialPostResponse>()
        var calls = 0
        val model = model { if (++calls == 1) page else delayed.await() }

        model.onAction(FeedAction.Refresh)
        model.onAction(FeedAction.Poll)
        model.onAction(FeedAction.Delete(original))

        val marker = original.withoutPublication().copy(replyCount = 1)
        remaining = marker

        model.onAction(FeedAction.Noticed(model.uiState.value.shownNotices.single().id, NrNoticeResult.Dismissed))
        delayed.complete(page)

        assertEquals(listOf(marker), model.uiState.value.visible)
        assertEquals(listOf(5L), withdrawn)
    }

    @Test
    fun aDeletedPostLeavesAtOnceAndReachesTheServerOnlyOnceItsUndoIsDismissed() {
        val kept = socialPost(4).copy(mine = true)
        val gone = socialPost(5).copy(mine = true)
        val model = loaded(gone, kept)

        model.onAction(FeedAction.Delete(gone))

        val undone = model.uiState.value.shownNotices.single()
        model.onAction(FeedAction.Noticed(undone.id, NrNoticeResult.Performed))
        model.onAction(FeedAction.Delete(gone))

        val removed = model.uiState.value.visible
        model.onAction(FeedAction.Noticed(model.uiState.value.shownNotices.single().id, NrNoticeResult.Dismissed))

        assertEquals(UiText.Resource(R.string.common_undo), undone.actionLabel)
        assertEquals(listOf(kept), removed)
        assertEquals(listOf(5L), withdrawn)
        assertEquals(emptyList<Any>(), model.uiState.value.shownNotices)
    }

    @Test
    fun aPullOrATapOnTheTabBringsTheArrivalsInAndAFailedRefreshSaysSoOnce() {
        val first = socialPost(2)
        val arrival = first.copy(id = 3, publishedAt = "2026-12-05T12:00:05Z")
        var calls = 0
        val model = model {
            calls++

            when (calls) {
                1 -> CursorPageResponseSocialPostResponse(listOf(first), null)
                3, 4 -> throw IOException("offline")
                else -> CursorPageResponseSocialPostResponse(listOf(arrival, first), null)
            }
        }

        model.onAction(FeedAction.Refresh)
        model.onAction(FeedAction.Poll)

        val waiting = model.uiState.value.pending
        model.onAction(FeedAction.Pull)
        model.onAction(FeedAction.Poll)

        assertEquals(listOf(arrival), waiting)
        assertEquals(listOf(arrival, first), model.uiState.value.posts)
        assertEquals(listOf(UiText.Resource(R.string.feed_refresh_failed_message)),
            model.uiState.value.notices.map { it.message })
        assertEquals(false, model.uiState.value.pulling)

        val retry = model.uiState.value.shownNotices.single()
        model.onAction(FeedAction.Noticed(retry.id, NrNoticeResult.Performed))

        assertEquals(UiText.Resource(R.string.common_retry), retry.actionLabel)
        assertEquals(5, calls)
        assertEquals(null, model.uiState.value.error)
        assertEquals(emptyList<Any>(), model.uiState.value.shownNotices)
    }

    @Test
    fun theOlderPageLoadsAndFailsAtTheEndOfTheListWithoutANotice() {
        val first = socialPost(2)
        val older = first.copy(id = 1)
        val seen = mutableListOf<OlderPage>()
        var calls = 0
        lateinit var feed: FeedViewModel
        feed = model { cursor ->
            calls++
            seen += feed.uiState.value.older

            when {
                cursor == null -> CursorPageResponseSocialPostResponse(listOf(first), "tail")
                calls == 2 -> throw IOException("offline")
                else -> CursorPageResponseSocialPostResponse(listOf(older), null)
            }
        }

        feed.onAction(FeedAction.Refresh)
        feed.onAction(FeedAction.More)

        val failed = feed.uiState.value
        feed.onAction(FeedAction.Retry)

        assertEquals(listOf(OlderPage.Idle, OlderPage.Loading, OlderPage.Loading), seen)
        assertEquals(OlderPage.Failed, failed.older)
        assertEquals(emptyList<Any>(), failed.notices)
        assertEquals(OlderPage.Idle, feed.uiState.value.older)
        assertEquals(listOf(first, older), feed.uiState.value.posts)
    }

    private fun FeedViewModel.withdraw(post: SocialPostResponse) {
        onAction(FeedAction.Delete(post))
        onAction(FeedAction.Noticed(uiState.value.deleting.single().notice.id, NrNoticeResult.Dismissed))
    }

    private fun loaded(vararg posts: SocialPostResponse) =
        model { CursorPageResponseSocialPostResponse(posts.toList(), null) }.apply { onAction(FeedAction.Refresh) }

    private fun model(page: suspend (String?) -> CursorPageResponseSocialPostResponse): FeedViewModel {
        val feed = object : SocialFeedApi by unusedApi<SocialFeedApi>() {
            override suspend fun feed(scope: SocialFeedApi.ScopeFeed?, cursor: String?, limit: Int?) = page(cursor)

            override suspend fun post(id: Long): SocialPostResponse = remaining ?: throw IOException("offline")
        }

        val publication = object : SocialPublicationApi by unusedApi<SocialPublicationApi>() {
            override suspend fun withdraw(id: Long) { withdrawn += id }
        }

        val moderation = object : PostModerationApi by unusedApi<PostModerationApi>() {
            override suspend fun hide(id: Long) { hidden += id }

            override suspend fun unhide(id: Long) { hidden.remove(id) }
        }

        val scope = CoroutineScope(dispatcher.dispatcher)
        val publications = SocialPublicationRepository(feed, unusedApi(), publication, unusedApi(), moderation)
        val outbox = PostOutboxRepository(scope, PostDraftStore(folder.root, { null }, "outbox"),
            OutboxServers(ComposerRepository(unusedApi(), unusedApi()), publications))
        val members = MemberApiFixture()

        return FeedViewModel(SocialFeedRepository(feed, community = false), publications, members.relationships,
            members.members, outbox)
    }
}
