package com.novelrealm.mobile.core.data.messages

import com.novelrealm.client.api.MemberFollowApi
import com.novelrealm.client.api.MessagingCandidateApi
import com.novelrealm.client.api.ProfileApi
import com.novelrealm.mobile.core.data.account.MemberCommand
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.account.RelationshipRepository
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.safeApiCall

class MessageDirectoryRepository(
    private val candidates: MessagingCandidateApi,
    private val members: MemberFollowApi,
    private val relationships: RelationshipRepository,
    private val profiles: ProfileApi,
    private val session: SessionStore,
    private val memberProfiles: MemberRepository,
) {
    suspend fun following(query: String, cursor: String? = null) = safeApiCall {
        members.following(session.userId() ?: profiles.me().id, query, cursor)
    }

    suspend fun search(query: String, cursor: String? = null) = safeApiCall { members.search(query, cursor) }

    suspend fun block(memberId: Long) = relationships.change(memberId, MemberCommand.Block)

    suspend fun profile(memberId: Long) = memberProfiles.profile(memberId)

    suspend fun me() = safeApiCall { profiles.me() }

    /** The members the viewer may write to, followed ones first, each with what a first message would meet. */
    suspend fun candidates(query: String, cursor: String? = null) = safeApiCall {
        candidates.candidates(query, cursor)
    }

    suspend fun candidate(memberId: Long) = safeApiCall { candidates.candidate(memberId) }
}
