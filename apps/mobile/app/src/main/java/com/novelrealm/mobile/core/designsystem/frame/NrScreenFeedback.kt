package com.novelrealm.mobile.core.designsystem.frame

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance

data class NrMessageActionSpec(val label: String, val onClick: () -> Unit, val enabled: Boolean = true)

data class NrMessage(val title: String, val detail: String, val action: NrMessageActionSpec? = null)

data class NrRefresh(val inProgress: Boolean, val onRefresh: () -> Unit)

sealed interface NrPhase {
    data object Content : NrPhase
    data class Loading(val pattern: NrSkeletonPattern? = null) : NrPhase
    data class Empty(val message: NrMessage) : NrPhase
    data class Error(val message: NrMessage, val hasContent: Boolean = false) : NrPhase
    data class Offline(val message: NrMessage, val hasContent: Boolean) : NrPhase
}

data class NrScreenFeedback(
    val phase: NrPhase = NrPhase.Content,
    val refresh: NrRefresh? = null,
    val banner: NrMessage? = null,
    val notices: NrNoticeQueue? = null,
    val bottomObstruction: Dp = NrSpace.none,
    val appearance: NrAppearance? = null,
) {
    /** While the device is [offline], the app's strip tells why a screen kept its content, so its failure goes unsaid. */
    internal fun shownBanner(offline: Boolean): NrMessage? =
        banner ?: (phase as? NrPhase.Error)?.takeIf { it.hasContent && !offline }?.message

    companion object {
        val Ready = NrScreenFeedback()
    }
}

/**
 * True while the device has no network, which the app tells once in a strip of its own: a screen then keeps what it
 * shows without a message over it, and one with nothing to show says so in a line rather than a full message.
 */
val LocalNetworkOffline = compositionLocalOf { false }

@Deprecated("Use NrMessageActionSpec", ReplaceWith("NrMessageActionSpec"))
typealias NrAction = NrMessageActionSpec
