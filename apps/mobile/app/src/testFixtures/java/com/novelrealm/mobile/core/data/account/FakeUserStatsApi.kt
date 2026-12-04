package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.api.UserStatsApi
import com.novelrealm.client.model.UserStatsResponse

/** A [UserStatsApi] that answers through [onMyStats], which a test replaces; by default every count is zero. */
class FakeUserStatsApi : UserStatsApi {

    var onMyStats: suspend () -> UserStatsResponse = { userStats() }

    override suspend fun myStats(): UserStatsResponse = onMyStats()
}
