package com.novelrealm.mobile.feature.settings.group

import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.network.userMessage
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

/** A server out of reach while the device is online is a failure of the settings, not the device being offline. */
@Composable
internal fun settingsFeedback(available: Boolean, error: ApiResult.Error?, retry: () -> Unit): NrScreenFeedback {
    if (error == null) return if (available) NrScreenFeedback.Ready else
        NrScreenFeedback(phase = NrPhase.Loading(NrSkeletonPattern.Row))

    val offline = error.isConnectionFailure && !networkAvailable()
    val message = NrMessage(when {
        offline -> "Hors connexion"
        error.code == HTTP_UNAUTHORIZED -> "Session expirée"
        else -> "Réglages indisponibles"
    }, if (offline) "Vérifiez votre connexion." else error.userMessage(),
        NrMessageActionSpec("Réessayer", retry))

    return when {
        offline -> NrScreenFeedback(phase = NrPhase.Offline(message, available))
        available -> NrScreenFeedback(banner = message)
        else -> NrScreenFeedback(phase = NrPhase.Error(message))
    }
}
