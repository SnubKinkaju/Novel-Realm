package com.novelrealm.mobile.feature.library.shelves

import androidx.compose.runtime.Composable
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.designsystem.text.UiText
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState

internal fun LibraryUiState.notices(onAction: (LibraryAction) -> Unit) = NrNoticeQueue(
    notices.map {
        val action = when {
            it.undo.isEmpty() -> null
            it.retry -> UiText.Resource(R.string.common_retry)
            else -> UiText.Resource(R.string.common_undo)
        }

        NrNotice(it.id, it.text, action)
    },
) { id, result -> onAction(LibraryAction.ResolveNotice(id, result == NrNoticeResult.Performed)) }

@Composable
internal fun LibraryUiState.shelfFeedback(onAction: (LibraryAction) -> Unit): NrScreenFeedback {
    val retry = NrMessageActionSpec(stringResource(R.string.common_retry), { onAction(LibraryAction.Refresh) })
    val failure = overviewError?.let {
        NrMessage(stringResource(R.string.library_shelves_unavailable_title), it.resolve(), retry)
    }

    val offline = overviewOffline && !networkAvailable()
    val phase = when {
        offline && failure != null -> NrPhase.Offline(
            failure.copy(title = stringResource(R.string.common_offline_title)), summary != null,
        )

        summary != null -> NrPhase.Content
        failure != null -> NrPhase.Error(failure)
        else -> NrPhase.Loading(NrSkeletonPattern.Row)
    }

    val banner = failure.takeIf { summary != null && !offline }

    return NrScreenFeedback(phase, banner = banner, notices = notices(onAction))
}
