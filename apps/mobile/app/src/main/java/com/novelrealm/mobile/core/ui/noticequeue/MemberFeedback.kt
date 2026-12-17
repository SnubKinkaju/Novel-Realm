package com.novelrealm.mobile.core.ui.noticequeue

import com.novelrealm.mobile.core.network.ApiResult
import java.util.UUID

data class MemberFeedback(val error: ApiResult.Error, val id: String = UUID.randomUUID().toString())
