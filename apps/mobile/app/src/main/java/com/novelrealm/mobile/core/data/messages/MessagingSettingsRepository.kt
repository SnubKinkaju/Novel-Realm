package com.novelrealm.mobile.core.data.messages

import com.novelrealm.client.api.MessagingSettingsApi
import com.novelrealm.client.model.MessagingSettingsRequest
import com.novelrealm.mobile.core.network.safeApiCall

class MessagingSettingsRepository(private val api: MessagingSettingsApi) {
    suspend fun get() = safeApiCall { api.settings() }

    suspend fun update(change: MessagingSettingsRequest) = safeApiCall { api.update(change) }
}
