package com.novelrealm.mobile.feature.profile.overview

import androidx.compose.ui.test.hasText
import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.api.SocialFeedApi
import com.novelrealm.client.model.CursorPageResponseSocialPostResponse
import com.novelrealm.client.model.MemberAction
import com.novelrealm.client.model.MemberAudience
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.client.model.MemberSummaryResponse
import com.novelrealm.client.model.PostBookResponse
import com.novelrealm.client.model.SocialActorResponse
import com.novelrealm.client.model.ProfileTabKind
import com.novelrealm.client.model.SocialPostKind
import com.novelrealm.mobile.core.data.composer.ComposerRepository
import com.novelrealm.mobile.core.data.composer.PostDraftStore
import com.novelrealm.mobile.core.data.outbox.OutboxServers
import com.novelrealm.mobile.core.data.outbox.PostOutboxRepository
import com.novelrealm.mobile.core.data.profile.ProfileContentRepository
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.data.publication.socialPost
import com.novelrealm.mobile.feature.profile.activity.ProfileActivityViewModel
import com.novelrealm.mobile.feature.profile.content.ProfileTabKey
import com.novelrealm.mobile.feature.profile.pager.ProfileTabMember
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

private const val MEMBER = 7L

/** The profile of the reader signed in, as its owner sees it, with posts in the Activity tab. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class ProfileScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()
    @get:Rule val folder = TemporaryFolder()

    private val member = MemberSummaryResponse(avatarUrl = null, bio = "Lectrice de fantasy, de romans au long cours.",
        followsYou = false, id = MEMBER, privateProfile = false, pseudo = "Mira", relation = MemberRelationStatus.SELF)
    private val profile = MemberProfileResponse(accent = null, actions = listOf(MemberAction.EDIT,
        MemberAction.SETTINGS), audience = MemberAudience.OWNER, bannerUrl = null, blocked = false, followerCount = 128,
        followingCount = 42, followsYou = false, knownFollowerCount = 0, knownFollowers = emptyList(), member = member,
        memberSince = "2024-03-14T10:00:00Z", muted = false, ownerOnlyTabs = emptyList(), pinnedPostId = null,
        postCount = 2, privateProfile = false, reported = false, sections = emptyList(), sharedShelves = emptyList(),
        showcase = emptyList(), tabs = listOf(ProfileTabKind.ACTIVITY, ProfileTabKind.QUOTES))

    private val author = SocialActorResponse(avatarUrl = null, id = MEMBER, pseudo = "Mira")
    private val posts = listOf(
        socialPost(2, "2024-11-02T18:30:00Z", text = "Fini le tome deux d’une traite, la fin m’a laissée sans voix.")
            .copy(author = author, mine = true, reactionCount = 12,
                replyCount = 3, book = PostBookResponse(author = "Iris Valen", chapterId = null, chapterNumber = null,
                    chapterTitle = null, coverImageUrl = "cover", novelId = 1, title = "Les Marées d’Ardent",
                    chapterRef = null, novelRef = null)),
        socialPost(1, "2024-10-20T09:00:00Z", text = "Quelqu’un a un conseil de lecture pour l’hiver ?")
            .copy(author = author, mine = true),
    )

    @Test
    fun theOwnersProfileShowsItsHeaderAndItsActivity() {
        screenshots.provide(ProfileActivityViewModel::class.java, activity(),
            ProfileTabKey.viewModelKey("activity", ProfileTabMember(MEMBER, "Mira", owner = true, preview = false)))

        screenshots.capture("profile", { screenshots.compose.onAllNodes(hasText(posts.last().content?.text.orEmpty()))
            .fetchSemanticsNodes().isNotEmpty() }) {
            ProfileContent(ProfileUiState(profile, loading = false), ProfileNavigation({}, {}, {}, {}, {}), {})
        }
    }

    private fun activity(): ProfileActivityViewModel {
        val feed = object : SocialFeedApi by unusedApi<SocialFeedApi>() {
            override suspend fun memberPosts(id: Long, cursor: String?, limit: Int?, kind: List<SocialPostKind>?) =
                CursorPageResponseSocialPostResponse(posts, null)
        }

        val publications = SocialPublicationRepository(unusedApi(), unusedApi(), unusedApi(), unusedApi(), unusedApi())
        val outbox = PostOutboxRepository(CoroutineScope(Dispatchers.Main), PostDraftStore(folder.root, { null },
            "outbox"), OutboxServers(ComposerRepository(unusedApi(), unusedApi()), publications))
        val content = ProfileContentRepository(feed, publications, unusedApi(), unusedApi(), unusedApi(), outbox)

        return ProfileActivityViewModel(ProfileTabKey(MEMBER, true, false, "Mira").savedIn(SavedStateHandle()), content)
    }
}
