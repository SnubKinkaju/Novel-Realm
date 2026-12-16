package com.novelrealm.mobile.core.ui.error

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiErrorKind
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy
import org.junit.Assert.assertEquals
import org.junit.Test

private const val NOT_FOUND = 404
private const val UNAUTHORIZED = 401
private const val SERVER_ERROR = 500
private const val SERVER_MESSAGE = "Email ou mot de passe incorrect"

private val offline = UiText.Resource(R.string.error_network_unreachable_message)
private val expired = UiText.Resource(R.string.error_session_expired_message)
private val undecoded = UiText.Resource(R.string.error_unexpected_answer_message)

class ApiErrorTextTest {

    @Test
    fun undecodableAnswerAsksForAnUpdateRatherThanTheConnection() {
        val failure = ApiResult.Error(null, "Unexpected JSON token", ApiErrorKind.Decode)

        assertEquals(undecoded, failure.toUiText())
        assertEquals(undecoded, failure.withoutStatusText(offline))
    }

    @Test
    fun aFailureWithoutStatusBlamesTheConnectionOnlyWhenNoAnswerArrived() {
        val unreached = ApiResult.Error(null, "timeout")
        val screenWords = UiText.Resource(R.string.common_offline_title)

        assertEquals(offline, unreached.toUiText())
        assertEquals(screenWords, unreached.withoutStatusText(screenWords))
    }

    @Test
    fun anHttpErrorShowsTheServerMessageOrItsStatusWhenTheMessageIsBlank() {
        assertEquals(expired, ApiResult.Error(UNAUTHORIZED, SERVER_MESSAGE).toUiText())
        assertEquals(UiText.Raw(SERVER_MESSAGE), ApiResult.Error(NOT_FOUND, SERVER_MESSAGE).toUiText())
        assertEquals(UiText.Resource(R.string.error_status_message, listOf(SERVER_ERROR)),
            ApiResult.Error(SERVER_ERROR, " ").toUiText())
    }

    @Test
    fun eachPresentationPolicyKeepsItsHttpFallback() {
        val generic = UiText.Resource(R.string.error_request_failed_message)
        val unavailable = UiText.Resource(R.string.error_server_unavailable_message)
        val server = UiText.Raw(SERVER_MESSAGE)
        val failures = listOf(null, UNAUTHORIZED, NOT_FOUND, SERVER_ERROR).map { ApiResult.Error(it, SERVER_MESSAGE) }

        assertEquals(listOf(offline, expired, generic, generic),
            failures.map { it.toUiText(HttpMessagePolicy.Sanitized) })
        assertEquals(listOf(offline, expired, server, unavailable),
            failures.map { it.toUiText(HttpMessagePolicy.ServerUnavailable) })
        assertEquals(listOf(offline, expired, server, server),
            failures.map { it.toUiText(HttpMessagePolicy.ServerMessage) })
    }

    @Test
    fun knownReasonsTakePrecedenceAndUseTypedQuantities() {
        val args = mapOf("max" to "30", "min" to "3")
        val bounded = ApiResult.Error(400, SERVER_MESSAGE, reason = "PSEUDO_LENGTH", args = args)
        val named = ApiResult.Error(400, SERVER_MESSAGE, reason = "INVALID_PARAMETER", args = mapOf("name" to "%1\$s"))

        assertEquals(UiText.Plural(R.plurals.error_api_pseudo_length, 30, listOf(3, 30)), bounded.toUiText())
        assertEquals(UiText.Resource(R.string.error_api_invalid_parameter, listOf("%1\$s")),
            named.toUiText(HttpMessagePolicy.Sanitized))
        assertEquals(UiText.Resource(R.string.error_api_invalid_credentials),
            ApiResult.Error(UNAUTHORIZED, SERVER_MESSAGE, reason = "INVALID_CREDENTIALS").toUiText())
    }

    @Test
    fun unknownCodesAndUnusableArgumentsKeepTheRequestedFallback() {
        val failure = ApiResult.Error(400, SERVER_MESSAGE, reason = "FUTURE_CODE")

        assertEquals(UiText.Raw(SERVER_MESSAGE), failure.toUiText())
        assertEquals(UiText.Resource(R.string.error_request_failed_message),
            failure.copy(reason = "PASSWORD_TOO_SHORT", args = mapOf("min" to "eight"))
                .toUiText(HttpMessagePolicy.Sanitized))
        assertEquals(UiText.Raw(SERVER_MESSAGE), failure.copy(reason = "INVALID_PARAMETER").toUiText())
    }
}
