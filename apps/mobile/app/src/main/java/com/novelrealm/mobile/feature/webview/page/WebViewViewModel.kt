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
 * app/src/main/java/eu/kanade/tachiyomi/ui/webview/WebViewViewModel.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.feature.webview.page

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.sitenetwork.SiteBrowsingStore
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.di.appContainer
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Mihon's WebView ViewModel: the page opens with the headers of the source of its site, found by its address
 * where Mihon is handed the source, and « Clear cookies » clears those of the site shown.
 */
internal class WebViewViewModel(handle: SavedStateHandle, private val browsing: SiteBrowsingStore) : ViewModel() {

    private val state = MutableStateFlow(initialState(handle))

    val uiState: StateFlow<WebViewUiState> = state.asStateFlow()

    fun onAction(action: WebViewAction) {
        when (action) {
            is WebViewAction.PageChanged -> state.update { it.copy(url = action.url, title = action.title ?: it.title) }
            is WebViewAction.PageChecked -> state.update { it.copy(challenge = action.challenge) }
            WebViewAction.ClearCookies -> {
                browsing.clearCookies(state.value.url)

                val cleared = UiText.Resource(R.string.webview_cookies_cleared_message)

                state.update { it.copy(notices = it.notices + NrNotice(UUID.randomUUID().toString(), cleared)) }
            }
            is WebViewAction.NoticeShown ->
                state.update { current -> current.copy(notices = current.notices.filterNot { it.id == action.id }) }
        }
    }

    private fun initialState(handle: SavedStateHandle): WebViewUiState {
        val route = WebViewRoute(checkNotNull(handle[WebViewRoute::url.name]), handle[WebViewRoute::title.name])

        return WebViewUiState(route, route.url, route.title, browsing.webViewHeaders(route.url), browsing.userAgent())
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { WebViewViewModel(createSavedStateHandle(), appContainer().siteBrowsingStore) }
        }
    }
}
