package com.novelrealm.mobile.feature.inbox.feed

import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy.Sanitized
import com.novelrealm.mobile.core.network.presentationMessage

internal fun ApiResult.Error.inboxMessage(): String = presentationMessage(Sanitized)
