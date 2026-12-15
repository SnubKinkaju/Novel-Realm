package com.novelrealm.mobile.feature.library.browse

import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrRefresh
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.shelves.notices
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * A server out of reach is the device being offline only when [deviceOffline] says so; otherwise the library failed.
 */
@Composable
internal fun libraryFeedback(state: LibraryUiState, deviceOffline: Boolean = false,
    send: (LibraryAction) -> Unit): NrScreenFeedback {
    val presentation = state.feedbackState(deviceOffline)
    val refresh = { send(LibraryAction.Refresh) }
    val retry = NrMessageActionSpec(stringResource(R.string.common_retry), refresh)
    val detail = presentation.detail
    val failure = detail?.let { state.failureMessage(it, presentation, retry) }
    val phase = libraryPhase(failure, presentation.offline, presentation.present, presentation.firstLoad)
    val banner = failure.takeIf { presentation.present && !presentation.offline }

    val pull = if (state.selecting) null else NrRefresh(state.refreshing && presentation.present) {
        send(LibraryAction.Pull)
    }

    return NrScreenFeedback(phase, pull, banner, state.notices(send))
}

internal data class LibraryFeedbackPresentation(val detail: UiText?, val offline: Boolean, val present: Boolean,
    val firstLoad: Boolean, val lastSyncMillis: Long?)

internal fun LibraryUiState.feedbackState(deviceOffline: Boolean): LibraryFeedbackPresentation {
    val present = result != null
    val firstLoad = summary == null || (!present && lastSyncMillis == null)

    return LibraryFeedbackPresentation(error ?: overviewError, (offline || overviewOffline) && deviceOffline,
        present, firstLoad, lastSyncMillis)
}

private fun libraryPhase(failure: NrMessage?, offline: Boolean, present: Boolean, firstLoad: Boolean): NrPhase = when {
    failure != null && offline -> NrPhase.Offline(failure, present)
    failure != null && !present -> NrPhase.Error(failure)
    failure == null && firstLoad -> NrPhase.Loading()
    else -> NrPhase.Content
}

@Composable
private fun LibraryUiState.failureMessage(detail: UiText, state: LibraryFeedbackPresentation,
    retry: NrMessageActionSpec): NrMessage {
    val lastSync = state.lastSyncMillis?.takeIf { result != null && state.offline }?.let {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
            .withLocale(LocalConfiguration.current.locales[0])
            .format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))
    }

    val title = stringResource(if (state.offline) R.string.common_offline_title else R.string.library_unavailable_title)
    val message = lastSync?.let { stringResource(R.string.library_last_sync_message, it) } ?: detail.resolve()

    return NrMessage(title, message, retry)
}
