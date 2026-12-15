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
 * app/src/main/java/eu/kanade/presentation/webview/WebViewScreenContent.kt
 * app/src/main/java/eu/kanade/tachiyomi/ui/webview/WebViewScreen.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.feature.webview.page

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.sitenetwork.webview.WebViewSupport

/**
 * Mihon's WebView: a page of a site as its source opens it, to pass a Cloudflare check or sign in, whose cookies the
 * sources then send. The cross closes it; back and forward go through the page's history, as the system's back does.
 */
@Composable
internal fun WebViewScreen(navigation: WebViewNavigation, modifier: Modifier = Modifier,
    viewModel: WebViewViewModel = viewModel(factory = WebViewViewModel.Factory)) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val available = remember { WebViewSupport.isAvailable(context) }
    val page = rememberWebPageState()
    val events = remember(viewModel, navigation) {
        WebPageEvents({ url, title -> viewModel.onAction(WebViewAction.PageChanged(url, title)) },
            { viewModel.onAction(WebViewAction.PageChecked(it)) }, navigation.onBack)
    }

    BackHandler(enabled = page.canGoBack) { page.back() }

    val bar = NrTopBarSpec(state.title ?: state.url, navigation.onBack, closing = true) {
        if (available) WebViewActions(page, state.url) { viewModel.onAction(WebViewAction.ClearCookies) }
    }

    NrScreen(NrFrame.Detail(bar), webViewFeedback(available, state) { viewModel.onAction(it) }, modifier) { padding ->
        if (available) WebPage(page, state, events, Modifier.fillMaxSize().padding(padding))
    }
}

@Composable
private fun WebViewActions(page: WebPageState, url: String, onClearCookies: () -> Unit) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val actions = listOf(
        NrMenuItemSpec(stringResource(R.string.common_share), { context.share(url) }),
        NrMenuItemSpec(stringResource(R.string.webview_open_in_browser_label), { context.openInBrowser(url) }),
        NrMenuItemSpec(stringResource(R.string.webview_clear_cookies_label), onClearCookies),
    )

    NrIconButton(NrIconButtonSpec(stringResource(R.string.common_back), Icons.AutoMirrored.Outlined.ArrowBack,
        state = status(page.canGoBack)), page::back)
    NrIconButton(NrIconButtonSpec(stringResource(R.string.webview_forward_label),
        Icons.AutoMirrored.Outlined.ArrowForward, state = status(page.canGoForward)), page::forward)
    NrIconButton(NrIconButtonSpec(stringResource(R.string.webview_refresh_label), Icons.Outlined.Refresh,
        state = if (page.loading) NrButtonStatus.Loading else NrButtonStatus.Ready), page::reload)
    NrMenu(NrMenuSpec(expanded, actions), { expanded = false }) {
        NrIconButton(NrIconButtonSpec(stringResource(R.string.common_more_options_description),
            Icons.Outlined.MoreVert), { expanded = true })
    }
}

@Composable
private fun webViewFeedback(available: Boolean, state: WebViewUiState, onAction: (WebViewAction) -> Unit):
    NrScreenFeedback {
    val notices = NrNoticeQueue(state.notices) { id, _ -> onAction(WebViewAction.NoticeShown(id)) }
    val challenge = NrMessage(stringResource(R.string.webview_cloudflare_title),
        stringResource(R.string.webview_cloudflare_message))
    val unavailable = NrMessage(stringResource(R.string.webview_unavailable_title),
        stringResource(R.string.webview_unavailable_message))

    return NrScreenFeedback(phase = if (available) NrPhase.Content else NrPhase.Error(unavailable),
        banner = challenge.takeIf { state.challenge && available }, notices = notices)
}

private fun status(enabled: Boolean) = if (enabled) NrButtonStatus.Ready else NrButtonStatus.Disabled

private fun Context.share(url: String) {
    val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)

    startActivity(Intent.createChooser(share, getString(R.string.common_share)))
}

// A device may have no browser, and then the page has nowhere else to open.
private fun Context.openInBrowser(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE)) }
}
