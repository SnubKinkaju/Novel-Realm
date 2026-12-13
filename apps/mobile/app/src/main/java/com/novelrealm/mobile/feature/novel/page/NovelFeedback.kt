package com.novelrealm.mobile.feature.novel.page

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.library.shelfNotices
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.resolve

@Composable
internal fun novelFeedback(data: NovelPageData,
    onAction: (NovelDetailAction) -> Unit): NrScreenFeedback {
    val page = data.page
    val retry = NrMessageActionSpec(stringResource(R.string.common_retry),
        { onAction(if (page.novel == null) NovelDetailAction.Retry else NovelDetailAction.Refresh) })
    val offline = page.connectionFailed &&
        !networkAvailable()
    val phase = when {
        offline -> NrPhase.Offline(NrMessage(stringResource(R.string.common_offline_title),
            stringResource(R.string.novel_reconnect_refresh_message), retry),
            hasContent = page.novel != null)
        page.error != null -> NrPhase.Error(NrMessage(stringResource(R.string.novel_unavailable_title),
            page.error.resolve(), retry), page.novel != null)
        else -> NrPhase.Content
    }

    val notices = if (data.library.picker) null else data.library.shelfNotices {
        onAction(NovelDetailAction.Library(it))
    }

    return NrScreenFeedback(phase, notices = notices)
}
