package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.api.UserApi
import com.novelrealm.client.model.UserResponse
import com.novelrealm.client.model.UserSearchResponse

/**
 * A [UserApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeUserApi : UserApi {

    var onSearch: suspend (String) -> List<UserSearchResponse> = { emptyList() }
    var onFindById: suspend (Long) -> UserResponse = { throw UnsupportedOperationException() }

    override suspend fun findAll(): List<UserResponse> = emptyList()

    override suspend fun findById(id: Long): UserResponse = onFindById(id)

    override suspend fun search(q: String): List<UserSearchResponse> = onSearch(q)
}
