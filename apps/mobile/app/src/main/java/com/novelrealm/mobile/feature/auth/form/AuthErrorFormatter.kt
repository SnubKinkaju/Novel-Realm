package com.novelrealm.mobile.feature.auth.form

import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.HttpMessagePolicy
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.ui.error.withoutStatusText
import java.net.HttpURLConnection.HTTP_BAD_REQUEST
import java.net.HttpURLConnection.HTTP_CONFLICT
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

private const val HTTP_TOO_MANY_REQUESTS = 429

internal fun ApiResult.Error.authError(): AuthError = when (code) {
    null -> AuthError(withoutStatusText(UiText.Resource(R.string.error_network_unreachable_message)))
    HTTP_UNAUTHORIZED -> AuthError(UiText.Resource(R.string.auth_email_or_password_error), AuthField.Password)
    HTTP_BAD_REQUEST -> invalidEmail()
    HTTP_CONFLICT -> if (message.startsWith("Ce pseudo", ignoreCase = true)) {
        AuthError(UiText.Raw(message), AuthField.Pseudo)
    } else {
        AuthError(UiText.Resource(R.string.auth_email_taken_error), AuthField.Email)
    }
    HTTP_TOO_MANY_REQUESTS -> AuthError(message.takeIf(String::isNotBlank)?.let(UiText::Raw)
        ?: UiText.Resource(R.string.auth_too_many_attempts_error))
    else -> AuthError(toUiText(HttpMessagePolicy.Sanitized))
}
