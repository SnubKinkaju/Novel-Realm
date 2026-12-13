package com.novelrealm.mobile.feature.profile.overview

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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

@Composable
internal fun accountFeedback(error: ApiResult.Error?, ready: Boolean, retry: () -> Unit): NrScreenFeedback =
    accountFeedback(error, ready, profileOnline(), retry)

@Composable
internal fun accountFeedback(error: ApiResult.Error?, ready: Boolean, online: Boolean,
    retry: () -> Unit): NrScreenFeedback {
    val retryAction = NrMessageActionSpec(stringResource(R.string.common_retry), retry)
    val message = error?.let { NrMessage(it.toUiText().resolve(), "", retryAction) }

    return when {
        error != null && error.isConnectionFailure && !online ->
            NrScreenFeedback(NrPhase.Offline(NrMessage(stringResource(R.string.common_offline_title), "",
                retryAction), ready))
        ready -> NrScreenFeedback(banner = message)
        message != null -> NrScreenFeedback(NrPhase.Error(message))
        else -> NrScreenFeedback(NrPhase.Loading(NrSkeletonPattern.Row))
    }
}

@Composable
internal fun profileOnline(): Boolean = networkAvailable()
