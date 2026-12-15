package com.novelrealm.mobile.core.designsystem.frame

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance

/** [icon] marks the button of the action where the message has one, the icon of its phase when null. */
data class NrMessageActionSpec(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val icon: ImageVector? = null,
)

/** [other] is a second way out, beside [action], as Mihon's « Open in WebView » beside « Retry ». */
data class NrMessage(
    val title: String,
    val detail: String,
    val action: NrMessageActionSpec? = null,
    val other: NrMessageActionSpec? = null,
)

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
    /**
     * While the device is [offline], the app's strip tells why a screen kept its content, so its failure goes unsaid.
     */
    internal fun shownBanner(offline: Boolean): NrMessage? =
        banner ?: (phase as? NrPhase.Error)?.takeIf { it.hasContent && !offline }?.message

    companion object {
        val Ready = NrScreenFeedback()
    }
}

@Deprecated("Use NrMessageActionSpec", ReplaceWith("NrMessageActionSpec"))
typealias NrAction = NrMessageActionSpec
