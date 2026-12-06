package com.novelrealm.mobile.core.data.publication

import com.novelrealm.client.api.SocialFeedApi
import com.novelrealm.mobile.core.network.safeApiCall

class SocialFeedRepository(private val socialFeed: SocialFeedApi, private val community: Boolean) {
    suspend fun page(cursor: String?) = safeApiCall {
        val scope = if (community) SocialFeedApi.ScopeFeed.COMMUNITY else SocialFeedApi.ScopeFeed.FOLLOWING
        socialFeed.feed(scope, cursor)
    }
}
