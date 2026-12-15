/*
 * Copyright 2015 Javier Tomás
 * Copyright 2024 Mihon Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Ported from Mihon (https://github.com/mihonapp/mihon) at commit 6770b88:
 * app/src/main/java/eu/kanade/presentation/more/settings/screen/SettingsAdvancedScreen.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.feature.settings.advanced

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.sitenetwork.NetworkSettingsStore
import com.novelrealm.mobile.core.data.sitenetwork.SiteBrowsingStore
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.di.appContainer
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Mihon's Advanced > Network: clearing the cookies and the data of the WebView, the DNS over HTTPS provider and the
 * verbose logging, which apply from the next start of the app, and the user agent of the sites, which applies to the
 * next request.
 */
internal class AdvancedSettingsViewModel(
    private val settings: NetworkSettingsStore,
    private val browsing: SiteBrowsingStore,
) : ViewModel() {

    private val notices = MutableStateFlow<List<NrNotice>>(emptyList())

    val uiState: StateFlow<AdvancedSettingsUiState> = combine(settings.settings, notices) { network, shown ->
        AdvancedSettingsUiState(network.doh, network.userAgent ?: browsing.defaultUserAgent(),
            network.userAgent != null, network.verboseLogging, shown)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AdvancedSettingsUiState())

    fun onAction(action: AdvancedSettingsAction) {
        when (action) {
            AdvancedSettingsAction.ClearCookies -> {
                browsing.clearCookies()
                notify(R.string.settings_cookies_cleared_message)
            }
            AdvancedSettingsAction.ClearWebViewData -> clearWebViewData()
            is AdvancedSettingsAction.ChooseDoh -> if (action.provider != settings.settings.value.doh) {
                settings.setDoh(action.provider)
                notify(R.string.settings_restart_required_message)
            }
            is AdvancedSettingsAction.EditUserAgent -> editUserAgent(action.userAgent)
            AdvancedSettingsAction.ResetUserAgent -> settings.setUserAgent("")
            is AdvancedSettingsAction.SetVerboseLogging -> {
                settings.setVerboseLogging(action.on)
                notify(R.string.settings_restart_required_message)
            }
            is AdvancedSettingsAction.NoticeShown -> notices.update { shown -> shown.filterNot { it.id == action.id } }
        }
    }

    private fun clearWebViewData() = viewModelScope.launch {
        val cleared = browsing.clearWebViewData()

        notify(if (cleared) R.string.settings_webview_data_cleared_message else R.string.settings_clear_failed_message)
    }

    // The default typed back is no choice of the member's: it follows the WebView's version from then on.
    private fun editUserAgent(userAgent: String) {
        val chosen = if (userAgent.trim() == browsing.defaultUserAgent()) "" else userAgent

        if (!settings.setUserAgent(chosen)) notify(R.string.settings_user_agent_invalid_message)
    }

    private fun notify(@StringRes message: Int) {
        notices.update { it + NrNotice(UUID.randomUUID().toString(), UiText.Resource(message)) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                AdvancedSettingsViewModel(container.networkSettingsStore, container.siteBrowsingStore)
            }
        }
    }
}
