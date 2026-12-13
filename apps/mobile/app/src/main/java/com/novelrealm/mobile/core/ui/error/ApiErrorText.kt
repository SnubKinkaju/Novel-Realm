package com.novelrealm.mobile.core.ui.error

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiErrorKind
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy
import java.net.HttpURLConnection.HTTP_INTERNAL_ERROR
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import java.net.HttpURLConnection.HTTP_VERSION

/**
 * The one way an API failure becomes text: the connection and session cases are worded by the app, an HTTP error shows
 * the server's own message unless [policy] hides it.
 */
internal fun ApiResult.Error.toUiText(policy: HttpMessagePolicy = HttpMessagePolicy.ServerMessage): UiText = when {
    kind == ApiErrorKind.Decode -> UiText.Resource(R.string.error_unexpected_answer_message)
    code == null -> UiText.Resource(R.string.error_network_unreachable_message)
    code == HTTP_UNAUTHORIZED -> UiText.Resource(R.string.error_session_expired_message)
    policy == HttpMessagePolicy.Sanitized -> UiText.Resource(R.string.error_request_failed_message)
    policy == HttpMessagePolicy.ServerUnavailable && code in HTTP_INTERNAL_ERROR..HTTP_VERSION ->
        UiText.Resource(R.string.error_server_unavailable_message)
    message.isBlank() -> UiText.Resource(R.string.error_status_message, listOf(code))
    else -> UiText.Raw(message)
}

/** The words of a failure without an HTTP status: [unreached] when no answer arrived, and the decode case otherwise. */
internal fun ApiResult.Error.withoutStatusText(unreached: UiText): UiText =
    if (kind == ApiErrorKind.Decode) UiText.Resource(R.string.error_unexpected_answer_message) else unreached
