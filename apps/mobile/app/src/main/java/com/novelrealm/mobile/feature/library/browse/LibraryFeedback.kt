package com.novelrealm.mobile.feature.library.browse

import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrRefresh
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.shelves.notices
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val syncDate = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(Locale.FRANCE)

/**
 * A server out of reach is the device being offline only when [deviceOffline] says so; otherwise the library failed.
 */
internal fun libraryFeedback(state: LibraryUiState, deviceOffline: Boolean = false,
    send: (LibraryAction) -> Unit): NrScreenFeedback {
    val refresh = { send(LibraryAction.Refresh) }
    val retry = NrMessageActionSpec("Réessayer", refresh)
    val detail = state.error ?: state.overviewError
    val offline = (state.offline || state.overviewOffline) && deviceOffline
    val present = state.result != null
    val failure = detail?.let { state.failureMessage(it, offline, retry) }
    // As Mihon's single LoadingScreen, the first load shows the tabs and the grid together. A tab, a search or a filter
    // that loads later keeps the tabs on screen and waits inside its page.
    val firstLoad = state.summary == null || (!present && state.lastSyncMillis == null)
    val phase = libraryPhase(failure, offline, present, firstLoad)
    val banner = failure.takeIf { present && !offline }

    val pull = if (state.selecting) null else NrRefresh(state.refreshing && present, refresh)

    return NrScreenFeedback(phase, pull, banner, state.notices(send))
}

private fun libraryPhase(failure: NrMessage?, offline: Boolean, present: Boolean, firstLoad: Boolean): NrPhase = when {
    failure != null && offline -> NrPhase.Offline(failure, present)
    failure != null && !present -> NrPhase.Error(failure)
    failure == null && firstLoad -> NrPhase.Loading()
    else -> NrPhase.Content
}

private fun LibraryUiState.failureMessage(detail: String, offline: Boolean, retry: NrMessageActionSpec): NrMessage {
    val lastSync = lastSyncMillis?.takeIf { result != null && offline }?.let {
        syncDate.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))
    }

    val title = if (offline) "Hors connexion" else "Bibliothèque indisponible"
    val message = lastSync?.let { "Dernière synchronisation le $it." } ?: detail

    return NrMessage(title, message, retry)
}
