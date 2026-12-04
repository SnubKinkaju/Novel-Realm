package com.novelrealm.mobile.feature.auth.login

import app.cash.turbine.test
import com.novelrealm.client.model.LoginRequest
import com.novelrealm.client.model.LoginResponse
import com.novelrealm.mobile.core.data.account.AuthRepository
import com.novelrealm.mobile.core.data.account.FakeAuthApi
import com.novelrealm.mobile.core.data.account.loginResponse
import com.novelrealm.mobile.core.data.account.user
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

private const val EMAIL = "lectrice@example.com"
private const val PASSWORD = "motdepasse"
private const val PSEUDO = "Lectrice"
private const val TOKEN = "header.payload.signature"
private const val USER_ID = 42L

class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val login = CompletableDeferred<Result<LoginResponse>>()
    private val loginRequests = mutableListOf<LoginRequest>()

    /** The answer of the server, held until a test completes it, so that a test sees the form while it submits. */
    private val authApi = FakeAuthApi().apply {
        onLogin = { body ->
            loginRequests += body
            login.await().getOrThrow()
        }
    }

    private val session = SessionStore(TokenStore { InMemorySharedPreferences() })
    private val viewModel by lazy { LoginViewModel(AuthRepository(authApi, session), session) }

    @Test
    fun aSuccessfulLoginOpensTheSession() = runTest {
        viewModel.uiState.test {
            assertEquals(LoginUiState(), awaitItem())

            viewModel.onAction(LoginAction.Submit(EMAIL, PASSWORD))

            assertEquals(LoginUiState(isSubmitting = true), awaitItem())
            login.complete(Result.success(successfulLogin()))
            assertEquals(LoginUiState(), awaitItem())
        }

        assertTrue(session.isAuthenticated.value)
        assertEquals(LoginRequest(email = EMAIL, password = PASSWORD), loginRequests.single())
    }

    @Test
    fun aSecondSubmitWhileTheFirstRunsIsIgnored() = runTest {
        viewModel.onAction(LoginAction.Submit(EMAIL, PASSWORD))
        viewModel.onAction(LoginAction.Submit(EMAIL, PASSWORD))

        login.complete(Result.success(successfulLogin()))

        assertEquals(1, loginRequests.size)
    }

    @Test
    fun anUnreachableServerAsksToCheckTheConnection() = runTest {
        viewModel.onAction(LoginAction.Submit(EMAIL, PASSWORD))
        login.complete(Result.failure(IOException("timeout")))

        assertEquals("Impossible de joindre le serveur. Vérifie ta connexion.", viewModel.uiState.value.error)
        assertFalse(session.isAuthenticated.value)
    }

    @Test
    fun rejectedCredentialsWithoutAServerMessageSayWhatIsWrong() = runTest {
        viewModel.onAction(LoginAction.Submit(EMAIL, PASSWORD))
        login.complete(Result.failure(httpError(HTTP_UNAUTHORIZED)))

        assertEquals("Email ou mot de passe incorrect.", viewModel.uiState.value.error)
    }

    @Test
    fun openingTheRegistrationClearsTheErrorAndKeepsTheRestOfTheForm() = runTest {
        viewModel.onAction(LoginAction.Submit(EMAIL, PASSWORD))
        login.complete(Result.failure(IOException("timeout")))

        viewModel.onAction(LoginAction.OpenRegister)

        assertEquals(LoginUiState(), viewModel.uiState.value)
    }

    @Test
    fun anExpiredSessionIsShownUntilTheUserSubmits() = runTest {
        session.onAuthenticated(TOKEN, PSEUDO)
        session.onUnauthorized()
        assertTrue(viewModel.uiState.value.sessionExpired)

        viewModel.onAction(LoginAction.Submit(EMAIL, PASSWORD))

        assertFalse(viewModel.uiState.value.sessionExpired)
        assertNull(viewModel.uiState.value.error)
    }

    private fun successfulLogin() = loginResponse(user(id = USER_ID, pseudo = PSEUDO, email = EMAIL), TOKEN)

    private fun httpError(code: Int): HttpException {
        val rawResponse = okhttp3.Response.Builder()
            .code(code)
            .message("")
            .protocol(Protocol.HTTP_1_1)
            .request(Request.Builder().url("http://localhost/").build())
            .build()

        return HttpException(Response.error<Any>("".toResponseBody(), rawResponse))
    }
}
