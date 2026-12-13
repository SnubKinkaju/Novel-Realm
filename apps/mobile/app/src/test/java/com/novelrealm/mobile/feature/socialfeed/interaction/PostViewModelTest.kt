package com.novelrealm.mobile.feature.socialfeed.interaction

import com.novelrealm.client.api.MemberSafetyApi
import com.novelrealm.client.api.PostConversationApi
import com.novelrealm.client.api.SocialFeedApi
import com.novelrealm.client.api.SocialPublicationApi
import com.novelrealm.client.model.CursorPageResponseSocialReplyResponse
import com.novelrealm.client.model.ReportReason
import com.novelrealm.client.model.SocialActorResponse
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.client.model.SocialReplyRequest
import com.novelrealm.client.model.SocialReplyResponse
import com.novelrealm.client.model.SocialReportRequest
import com.novelrealm.mobile.core.data.account.FakeProfileApi
import com.novelrealm.mobile.core.data.account.MemberApiFixture
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.data.publication.socialPost
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.unusedApi
import java.io.IOException
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PostViewModelTest {
    @get:Rule
    val dispatcher = MainDispatcherRule()

    private val actor = SocialActorResponse(null, 1, "Reader")
    private val post = socialPost(7, text = "A chapter").copy(author = actor, replyCount = 1)
    private val reply = SocialReplyResponse(actor, "draft", 15, true, post.publishedAt, true)
    private val calls = mutableListOf<PostAction>()
    private var offline = true
    private var laterPage = false
    private var stored = false
    private val removedReplies = mutableListOf<Long>()
    private val reportedReplies = mutableListOf<Pair<Long, ReportReason?>>()

    private val feed = object : SocialFeedApi by unusedApi<SocialFeedApi>() {
        override suspend fun reveal(id: Long): SocialPostResponse {
            calls += PostAction.Read(id, true)

            if (offline) throw IOException("offline")

            return post.copy(reacted = stored)
        }
    }

    private val conversation = object : PostConversationApi by unusedApi<PostConversationApi>() {
        override suspend fun react(id: Long, reveal: Boolean?): SocialPostResponse {
            stored = true

            throw IOException("offline")
        }

        override suspend fun replies(id: Long, reveal: Boolean?, cursor: String?, limit: Int?):
            CursorPageResponseSocialReplyResponse {
            calls += PostAction.Replies(id, reveal == true, cursor)

            return when {
                offline -> throw IOException("offline")
                laterPage && cursor == null -> CursorPageResponseSocialReplyResponse(listOf(reply), "older")
                laterPage -> CursorPageResponseSocialReplyResponse(listOf(reply.copy(id = 9)), null)
                else -> CursorPageResponseSocialReplyResponse(if (stored) listOf(reply) else emptyList(), null)
            }
        }

        override suspend fun removeReply(id: Long, replyId: Long) {
            removedReplies += replyId
        }

        override suspend fun reply(id: Long, socialReplyRequest: SocialReplyRequest, reveal: Boolean?):
            SocialReplyResponse {
            calls += PostAction.Reply(id, reveal == true, socialReplyRequest.body)
            stored = true

            throw IOException("offline")
        }
    }

    private val safety = object : MemberSafetyApi by unusedApi<MemberSafetyApi>() {
        override suspend fun reportReply(id: Long, replyId: Long, socialReportRequest: SocialReportRequest) {
            reportedReplies += replyId to socialReportRequest.reasonCode
        }
    }

    private val members = MemberApiFixture()
    private val posts = SocialPublicationRepository(feed, conversation, unusedApi<SocialPublicationApi>(), safety,
        unusedApi())
    private val model = PostViewModel(posts, members.members, members.relationships)

    @Test
    fun retriesRevealAndLaterRepliesWithTheirOriginalArguments() {
        val read = PostAction.Read(post.id, true)
        repeatAfterFailure(read)
        assertEquals(listOf(read, read), calls)

        val polled = post.copy(spoilerHidden = true, content = null, reactionCount = 2)
        assertEquals(post.copy(reactionCount = 2), model.uiState.value.display(polled))

        laterPage = true
        model.onAction(PostAction.Replies(post.id, true, null))
        assertEquals("older", model.uiState.value.nextCursor)

        val page = PostAction.Replies(post.id, true, "older")
        repeatAfterFailure(page)
        assertEquals(listOf(page, page), calls.takeLast(2))
        assertEquals(listOf(reply, reply.copy(id = 9)), model.uiState.value.replies)
    }

    @Test
    fun theRepliesAreServedWhileTheAccountIsStillBeingRead() {
        val account = FakeProfileApi().apply { onMe = { awaitCancellation() } }
        val waiting = PostViewModel(posts, members.members, members.relationships, userRepository(account))
        offline = false
        stored = true

        waiting.onAction(PostAction.Read(post.id, true))
        assertEquals(false, waiting.uiState.value.busy)

        waiting.onAction(PostAction.Replies(post.id, true, null))
        assertEquals(listOf(reply), waiting.uiState.value.replies)
    }

    @Test
    fun aRemovedReplyLeavesAtOnceComesBackOnAnnulerAndReachesTheServerOnceItsNoticeEnds() {
        showTheStoredReply()

        model.onAction(PostAction.RemoveReply(reply))
        assertEquals(emptyList<SocialReplyResponse>(), model.uiState.value.replies)
        assertEquals(reply, model.uiState.value.removingReplies.single().key.value)

        model.onAction(PostAction.ReplyRemoval(removalNotice(), undo = true))
        assertEquals(listOf(reply), model.uiState.value.replies)
        assertEquals(emptyList<Long>(), removedReplies)

        model.onAction(PostAction.RemoveReply(reply))
        model.onAction(PostAction.ReplyRemoval(removalNotice(), undo = false))
        assertEquals(emptyList<SocialReplyResponse>(), model.uiState.value.replies)
        assertEquals(emptyList<Any>(), model.uiState.value.removingReplies)
        assertEquals(listOf(reply.id), removedReplies)
    }

    private fun removalNotice() = model.uiState.value.removingReplies.single().notice.id

    @Test
    fun aReportedReplyLeavesThePageAndTheCountWithANotice() {
        showTheStoredReply()

        model.onAction(PostAction.ReportReply(post.id, reply, ReportReason.SPAM))

        assertEquals(listOf(reply.id to ReportReason.SPAM), reportedReplies)
        assertEquals(emptyList<SocialReplyResponse>(), model.uiState.value.replies)
        assertEquals(UiText.Resource(R.string.feed_reply_reported_message), model.uiState.value.notice)
        assertEquals(0L, model.uiState.value.post?.replyCount)
    }

    private fun showTheStoredReply() {
        offline = false
        stored = true
        model.onAction(PostAction.Read(post.id, true))
        model.onAction(PostAction.Replies(post.id, true, null))
        assertEquals(listOf(reply), model.uiState.value.replies)
    }

    @Test
    fun forgetsAFailureOnceItsNoticeIsDismissed() {
        val page = PostAction.Replies(post.id, true, null)
        model.onAction(page)
        assertEquals(page, model.uiState.value.failed)

        model.onAction(PostAction.ClearError)
        assertEquals(null, model.uiState.value.failed)
        assertEquals(null, model.uiState.value.error)
    }

    @Test
    fun aRefusedHeartGoesBackWithANotice() {
        model.onAction(PostAction.React(post, true))

        assertEquals(false to 0L, model.uiState.value.post?.let { it.reacted to it.reactionCount })
        assertEquals(UiText.Resource(R.string.feed_like_failed_message), model.uiState.value.notice)
        assertEquals(emptyList<PostAction>(), calls)
    }

    @Test
    fun findsAnUnacknowledgedReplyBeforeResubmittingTheDraft() {
        offline = false

        val send = PostAction.Reply(post.id, true, reply.body)
        model.onAction(send)
        model.onAction(send)
        assertEquals(1, calls.count { it == send })
        assertEquals(listOf(reply), model.uiState.value.replies)
        assertEquals(reply.id, model.uiState.value.sent)
    }

    private fun repeatAfterFailure(action: PostAction) {
        offline = true
        model.onAction(action)
        offline = false
        model.onAction(requireNotNull(model.uiState.value.failed))
    }
}
