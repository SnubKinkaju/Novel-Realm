package com.novelrealm.mobile.feature.novel.page

import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.library.shelfNotices

@Composable
internal fun novelFeedback(data: NovelPageData,
    onAction: (NovelDetailAction) -> Unit): NrScreenFeedback {
    val page = data.page
    val retry = NrMessageActionSpec("Réessayer",
        { onAction(if (page.novel == null) NovelDetailAction.Retry else NovelDetailAction.Refresh) })
    val offline = page.connectionFailed &&
        !networkAvailable()
    val phase = when {
        offline -> NrPhase.Offline(NrMessage("Hors connexion",
            "Reconnectez-vous au réseau pour actualiser la fiche.", retry),
            hasContent = page.novel != null)
        page.error != null -> NrPhase.Error(NrMessage("Roman indisponible", page.error, retry), page.novel != null)
        else -> NrPhase.Content
    }

    val notices = if (data.library.picker) null else data.library.shelfNotices {
        onAction(NovelDetailAction.Library(it))
    }

    return NrScreenFeedback(phase, notices = notices)
}
