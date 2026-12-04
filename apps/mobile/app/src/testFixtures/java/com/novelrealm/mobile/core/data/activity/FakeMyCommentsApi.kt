package com.novelrealm.mobile.core.data.activity

import com.novelrealm.client.api.MyCommentsApi
import com.novelrealm.client.model.PageResponseMyCommentResponse

/**
 * A [MyCommentsApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail
 * or wait. A call no test set up answers an empty page. A page left out of a call fails it: the repository always
 * names the page it wants.
 */
class FakeMyCommentsApi : MyCommentsApi {

    var onList: suspend (page: Int) -> PageResponseMyCommentResponse =
        { myCommentPage(emptyList()) }

    override suspend fun list(page: Int?, size: Int?): PageResponseMyCommentResponse = onList(checkNotNull(page))
}
