package com.novelrealm.mobile.feature.settings.group

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.error.toUiText
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

/** A server out of reach while the device is online is a failure of the settings, not the device being offline. */
@Composable
internal fun settingsFeedback(available: Boolean, error: ApiResult.Error?, retry: () -> Unit): NrScreenFeedback {
    if (error == null) return if (available) NrScreenFeedback.Ready else
        NrScreenFeedback(phase = NrPhase.Loading(NrSkeletonPattern.Row))

    val offline = error.isConnectionFailure && !networkAvailable()
    val title = when {
        offline -> R.string.settings_offline_title
        error.code == HTTP_UNAUTHORIZED -> R.string.settings_session_expired_title
        else -> R.string.settings_unavailable_title
    }

    val details = if (offline) stringResource(R.string.settings_check_connection_message)
        else error.toUiText().resolve()
    val action = NrMessageActionSpec(stringResource(R.string.common_retry), retry)
    val message = NrMessage(stringResource(title), details, action)

    return when {
        offline -> NrScreenFeedback(phase = NrPhase.Offline(message, available))
        available -> NrScreenFeedback(banner = message)
        else -> NrScreenFeedback(phase = NrPhase.Error(message))
    }
}
