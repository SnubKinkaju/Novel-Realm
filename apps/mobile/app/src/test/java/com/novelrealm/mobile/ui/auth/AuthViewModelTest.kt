package com.novelrealm.mobile.ui.auth

import app.cash.turbine.test
import com.novelrealm.mobile.data.local.SessionStore
import com.novelrealm.mobile.data.local.TokenStorage
import com.novelrealm.mobile.data.remote.api.account.FakeAuthApi
import com.novelrealm.mobile.data.remote.dto.account.LoginRequestDto
import com.novelrealm.mobile.data.remote.dto.account.LoginResponseDto
import com.novelrealm.mobile.data.remote.dto.account.RegisterRequestDto
import com.novelrealm.mobile.data.remote.dto.account.UserDto
import com.novelrealm.mobile.data.repository.account.AuthRepository
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

private const val EMAIL = "lectrice@example.com"
private const val PASSWORD = "motdepasse"
private const val PSEUDO = "Lectrice"
private const val TOKEN = "header.payload.signature"
private const val USER_ID = 42L
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_CONFLICT = 409
private const val SERVER_CONFLICT_MESSAGE = "Ce pseudo est déjà pris."

class AuthViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val login = CompletableDeferred<Result<LoginResponseDto>>()
    private val register = CompletableDeferred<Result<UserDto>>()
    private var logoutFailure: Exception? = null
    private val loginRequests = mutableListOf<LoginRequestDto>()
    private val registerRequests = mutableListOf<RegisterRequestDto>()

    /** The answers of the server, held until a test completes them, so that a test sees the form while it submits. */
    private val authApi = FakeAuthApi().apply {
        onLogin = { body ->
            loginRequests += body
            login.await().getOrThrow()
        }
        onRegister = { body ->
            registerRequests += body
            register.await().getOrThrow()
        }
        onLogout = { logoutFailure?.let { throw it } }
    }
    private val session = SessionStore(TokenStorage { InMemorySharedPreferences() })
    private val viewModel = AuthViewModel(AuthRepository(authApi, session), session)

    @Test
    fun aSuccessfulLoginOpensTheSession() = runTest {
        viewModel.form.test {
            assertEquals(AuthFormState(), awaitItem())

            viewModel.login(EMAIL, PASSWORD)

            assertEquals(AuthFormState(isSubmitting = true), awaitItem())
            login.complete(Result.success(loginResponse()))
            assertEquals(AuthFormState(), awaitItem())
        }
        assertTrue(viewModel.isAuthenticated.value)
        assertEquals(LoginRequestDto(EMAIL, PASSWORD), loginRequests.single())
    }

    @Test
    fun aSecondSubmitWhileTheFirstRunsIsIgnored() = runTest {
        viewModel.login(EMAIL, PASSWORD)
        viewModel.login(EMAIL, PASSWORD)

        login.complete(Result.success(loginResponse()))

        assertEquals(1, loginRequests.size)
    }

    @Test
    fun anUnreachableServerAsksToCheckTheConnection() = runTest {
        viewModel.login(EMAIL, PASSWORD)
        login.complete(Result.failure(IOException("timeout")))

        assertEquals("Impossible de joindre le serveur. Vérifie ta connexion.", viewModel.form.value.error)
        assertFalse(viewModel.isAuthenticated.value)
    }

    @Test
    fun rejectedCredentialsWithoutAServerMessageSayWhatIsWrong() = runTest {
        viewModel.login(EMAIL, PASSWORD)
        login.complete(Result.failure(httpError(HTTP_UNAUTHORIZED, body = "")))

        assertEquals("Email ou mot de passe incorrect.", viewModel.form.value.error)
    }

    @Test
    fun theMessageOfTheServerIsShownWhenThereIsOne() = runTest {
        viewModel.register(PSEUDO, EMAIL, PASSWORD)
        val conflict = httpError(HTTP_CONFLICT, body = """{"message":"$SERVER_CONFLICT_MESSAGE"}""")
        register.complete(Result.failure(conflict))

        assertEquals(SERVER_CONFLICT_MESSAGE, viewModel.form.value.error)
    }

    @Test
    fun registeringSignsInWithTheSameCredentials() = runTest {
        viewModel.register(PSEUDO, EMAIL, PASSWORD)
        register.complete(Result.success(UserDto(id = USER_ID, pseudo = PSEUDO, email = EMAIL)))
        login.complete(Result.success(loginResponse()))

        assertEquals(RegisterRequestDto(PSEUDO, EMAIL, PASSWORD), registerRequests.single())
        assertEquals(LoginRequestDto(EMAIL, PASSWORD), loginRequests.single())
        assertTrue(viewModel.isAuthenticated.value)
        assertEquals(PSEUDO, session.pseudo.value)
    }

    @Test
    fun clearingTheErrorKeepsTheRestOfTheForm() = runTest {
        viewModel.login(EMAIL, PASSWORD)
        login.complete(Result.failure(IOException("timeout")))

        viewModel.clearError()

        assertEquals(AuthFormState(), viewModel.form.value)
    }

    @Test
    fun loggingOutEndsTheSessionEvenWhenTheServerIsUnreachable() = runTest {
        session.onAuthenticated(TOKEN, PSEUDO)
        logoutFailure = IOException("offline")

        viewModel.logout()

        assertFalse(viewModel.isAuthenticated.value)
        assertFalse(viewModel.sessionExpired.value)
    }

    private fun loginResponse() = LoginResponseDto(id = USER_ID, pseudo = PSEUDO, email = EMAIL, token = TOKEN)

    private fun httpError(code: Int, body: String): HttpException {
        val rawResponse = okhttp3.Response.Builder()
            .code(code)
            .message("")
            .protocol(Protocol.HTTP_1_1)
            .request(Request.Builder().url("http://localhost/").build())
            .build()

        return HttpException(Response.error<Any>(body.toResponseBody(), rawResponse))
    }
}
