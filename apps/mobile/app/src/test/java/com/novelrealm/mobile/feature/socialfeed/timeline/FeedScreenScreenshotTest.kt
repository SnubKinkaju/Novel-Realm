package com.novelrealm.mobile.feature.socialfeed.timeline

import androidx.compose.ui.test.hasText
import com.novelrealm.client.api.SocialFeedApi
import com.novelrealm.client.model.CursorPageResponseSocialPostResponse
import com.novelrealm.client.model.PostBookResponse
import com.novelrealm.client.model.PostContentResponse
import com.novelrealm.client.model.SocialActorResponse
import com.novelrealm.client.model.SocialPostKind
import com.novelrealm.mobile.core.data.account.MemberApiFixture
import com.novelrealm.mobile.core.data.composer.ComposerRepository
import com.novelrealm.mobile.core.data.composer.PostDraftStore
import com.novelrealm.mobile.core.data.outbox.OutboxServers
import com.novelrealm.mobile.core.data.outbox.PostOutboxRepository
import com.novelrealm.mobile.core.data.publication.SocialFeedRepository
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.data.publication.socialPost
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import com.novelrealm.mobile.testing.unusedApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Fil on « Abonnements », with a note on a book, a review and a plain note. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class FeedScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()
    @get:Rule val folder = TemporaryFolder()

    private val book = PostBookResponse(author = "Iris Valen", chapterId = 12, chapterNumber = 12,
        chapterTitle = "Le retour", coverImageUrl = "cover", novelId = 1, title = "Les Marées d’Ardent")

    private val posts = listOf(
        socialPost(3, "2024-11-02T18:30:00Z", text = "Ce chapitre douze, quelle claque. La scène du ponton !")
            .copy(author = SocialActorResponse(null, 2, "Maëlle"), book = book, reactionCount = 24, replyCount = 5),
        socialPost(2, "2024-10-28T08:15:00Z", SocialPostKind.REVIEW).copy(
            author = SocialActorResponse(null, 3, "Yanis"), book = book.copy(chapterId = null, chapterNumber = null,
                chapterTitle = null),
            content = PostContentResponse(card = null, media = emptyList(), quoteId = null, quotedText = null,
                rating = 4, reviewId = 9, reviewText = "Une ville portuaire qu’on sent respirer, des personnages " +
                    "qui doutent. Le dernier tiers traîne un peu, mais la fin rattrape tout.", text = null),
            reactionCount = 8),
        socialPost(1, "2024-10-20T21:40:00Z", text = "Quelqu’un a un conseil de lecture pour l’hiver ?")
            .copy(author = SocialActorResponse(null, 4, "Lou"), replyCount = 11),
    )

    @Test
    fun theFollowingTabShowsItsPosts() {
        val navigation = FeedNavigation({}, {}, {}, {}, {}, { _, _ -> })

        screenshots.capture("feed", { screenshots.compose.onAllNodes(hasText(posts.last().content?.text.orEmpty()))
            .fetchSemanticsNodes().isNotEmpty() }) {
            FeedScreen(navigation, following = model(community = false), community = model(community = true))
        }
    }

    private fun model(community: Boolean): FeedViewModel {
        val feed = object : SocialFeedApi by unusedApi<SocialFeedApi>() {
            override suspend fun feed(scope: SocialFeedApi.ScopeFeed?, cursor: String?, limit: Int?) =
                CursorPageResponseSocialPostResponse(if (community) emptyList() else posts, null)
        }

        val scope = CoroutineScope(Dispatchers.Main)
        val publications = SocialPublicationRepository(unusedApi(), unusedApi(), unusedApi(), unusedApi(), unusedApi())
        val outbox = PostOutboxRepository(scope, PostDraftStore(folder.root.resolve(community.toString()), { null },
            "outbox"), OutboxServers(ComposerRepository(unusedApi(), unusedApi()), publications))
        val members = MemberApiFixture()

        return FeedViewModel(SocialFeedRepository(feed, community), publications, members.relationships,
            members.members, outbox)
    }
}
