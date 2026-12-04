package com.novelrealm.mobile.core.data.activity

import com.novelrealm.client.api.MyCommentsApi
import com.novelrealm.client.model.PageResponseMyCommentResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

/** The comments of the signed-in user, chapter and passage alike, in one feed the server merges and sorts by date. */
class MyCommentRepository(private val myCommentsApi: MyCommentsApi) {

    suspend fun list(page: Int): ApiResult<PageResponseMyCommentResponse> =
        safeApiCall { myCommentsApi.list(page = page) }
}
