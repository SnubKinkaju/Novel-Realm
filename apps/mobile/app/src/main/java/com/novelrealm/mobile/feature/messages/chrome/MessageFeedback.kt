package com.novelrealm.mobile.feature.messages.chrome

import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.withoutStatus
import java.net.HttpURLConnection.HTTP_FORBIDDEN
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

private const val CONNECTION_FAILURE = "Connexion impossible. Vérifiez votre connexion."

private const val TOO_MANY_REQUESTS = 429

internal fun ApiResult.Error.wording(): String = when (code) {
    null -> withoutStatus(CONNECTION_FAILURE)
    HTTP_UNAUTHORIZED -> "Votre session a expiré."
    HTTP_FORBIDDEN, HTTP_NOT_FOUND -> "Cette conversation est indisponible."
    TOO_MANY_REQUESTS -> "Trop de demandes. Réessayez plus tard."
    else -> message
}

@Composable
internal fun messageFeedback(loading: Boolean, error: String?, hasContent: Boolean,
    retry: () -> Unit): NrScreenFeedback {
    val offline = error == CONNECTION_FAILURE && messageOffline()
    val failure = error?.let { NrMessage(if (offline) "Hors connexion" else it, "", NrMessageActionSpec("Réessayer",
        retry)) }
    val phase = when {
        loading && !hasContent -> NrPhase.Loading(NrSkeletonPattern.Row)
        failure != null && offline && !hasContent -> NrPhase.Offline(failure, false)
        failure != null && !hasContent -> NrPhase.Error(failure)
        else -> NrPhase.Content
    }

    return NrScreenFeedback(phase, banner = failure?.takeIf { hasContent && !offline })
}

@Composable
internal fun messageOffline(): Boolean =
    !networkAvailable()
