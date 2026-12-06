package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.api.MemberProfileApi
import com.novelrealm.client.api.SocialFeedApi
import com.novelrealm.client.model.MemberAudience
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.client.model.PinnedPostRequest
import com.novelrealm.client.model.SocialPreferencesRequest
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

/** [signedIn] gives the signed-in member's id as the device stored it at sign-in, null when the session predates it. */
class MemberRepository(
    private val profiles: MemberProfileApi,
    private val feed: SocialFeedApi,
    private val signedIn: () -> Long? = { null },
) {
    @Volatile private var lastOwn: MemberProfileResponse? = null

    suspend fun profile(memberId: Long, preview: Boolean = false): ApiResult<MemberProfileResponse> =
        safeApiCall { profiles.profile(memberId, preview) }.also { result ->
            val own = (result as? ApiResult.Success)?.data?.takeIf { !preview && it.audience == MemberAudience.OWNER }

            if (own != null) lastOwn = own
        }

    fun ownId(): Long? = signedIn()

    /** The signed-in member's profile as this process last read it, drawn before the server answers again. */
    fun lastOwnProfile(): MemberProfileResponse? = lastOwn?.takeIf { it.member.id == ownId() }

    suspend fun shelf(memberId: Long, shelfId: Long, cursor: String?) =
        safeApiCall { profiles.shelfNovels(memberId, shelfId, cursor) }

    suspend fun preferences() = safeApiCall { profiles.preferences() }

    suspend fun updatePreferences(patch: SocialPreferencesRequest) = safeApiCall { profiles.updatePreferences(patch) }

    suspend fun saveShowcase(ids: List<Long>) =
        updatePreferences(SocialPreferencesRequest(showcaseNovelIds = ids))

    /** Pins [postId] on the member's profile, or takes the pinned post down when it is null. */
    suspend fun pin(postId: Long?) =
        safeApiCall { if (postId == null) profiles.unpin() else profiles.pin(PinnedPostRequest(postId)) }

    suspend fun post(postId: Long) = safeApiCall { feed.post(postId) }

    suspend fun posts(memberId: Long, cursor: String?) = safeApiCall { feed.memberPosts(memberId, cursor) }
}
