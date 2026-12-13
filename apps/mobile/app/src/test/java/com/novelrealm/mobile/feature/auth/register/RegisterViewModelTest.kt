package com.novelrealm.mobile.feature.auth.register

import com.novelrealm.client.model.LoginRequest
import com.novelrealm.client.model.LoginResponse
import com.novelrealm.client.model.RegisterRequest
import com.novelrealm.client.model.UserResponse
import com.novelrealm.mobile.core.data.account.AuthRepository
import com.novelrealm.mobile.core.data.account.FakeAuthApi
import com.novelrealm.mobile.core.data.account.loginResponse
import com.novelrealm.mobile.core.data.account.user
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.feature.auth.form.AuthField
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.HttpURLConnection.HTTP_CONFLICT

private const val EMAIL = "lectrice@example.com"
private const val PASSWORD = "motdepasse"
private const val PSEUDO = "Lectrice"
private const val TOKEN = "header.payload.signature"
private const val USER_ID = 42L
private const val SERVER_CONFLICT_MESSAGE = "Ce pseudo est déjà pris."

class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val login = CompletableDeferred<Result<LoginResponse>>()
    private val register = CompletableDeferred<Result<UserResponse>>()
    private val loginRequests = mutableListOf<LoginRequest>()
    private val registerRequests = mutableListOf<RegisterRequest>()

    /** The answers of the server, held until a test completes them. */
    private val authApi = FakeAuthApi().apply {
        onLogin = { body ->
            loginRequests += body
            login.await().getOrThrow()
        }

        onRegister = { body ->
            registerRequests += body
            register.await().getOrThrow()
        }
    }

    private val session = SessionStore(TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() })
    private val viewModel by lazy { RegisterViewModel(AuthRepository(authApi, session)) }

    @Test
    fun theMessageOfTheServerIsShownWhenThereIsOne() = runTest {
        viewModel.onAction(RegisterAction.Submit(PSEUDO, EMAIL, PASSWORD))

        val conflict = httpError(HTTP_CONFLICT, body = """{"message":"$SERVER_CONFLICT_MESSAGE"}""")
        register.complete(Result.failure(conflict))

        assertEquals(UiText.Raw(SERVER_CONFLICT_MESSAGE), viewModel.uiState.value.error)
        assertEquals(AuthField.Pseudo, viewModel.uiState.value.errorField)
    }

    @Test
    fun aTakenEmailIsClearedByEditingTheAddress() {
        viewModel.onAction(RegisterAction.Submit(PSEUDO, EMAIL, PASSWORD))
        register.complete(Result.failure(httpError(HTTP_CONFLICT, """{"message":"L'email existe déjà"}""")))
        viewModel.onAction(RegisterAction.Edit(AuthField.Password))

        assertEquals(AuthField.Email, viewModel.uiState.value.errorField)
        viewModel.onAction(RegisterAction.Edit(AuthField.Email))
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun correctingEachInvalidFieldAllowsOneRequestFromRepeatedSubmits() {
        viewModel.onAction(RegisterAction.Submit("L", EMAIL, PASSWORD))
        assertEquals(AuthField.Pseudo, viewModel.uiState.value.errorField)
        viewModel.onAction(RegisterAction.Submit(PSEUDO, "lia@", PASSWORD))
        assertEquals(AuthField.Email, viewModel.uiState.value.errorField)
        viewModel.onAction(RegisterAction.Submit(PSEUDO, EMAIL, "courte"))
        assertEquals(AuthField.Password, viewModel.uiState.value.errorField)
        assertTrue(registerRequests.isEmpty())

        viewModel.onAction(RegisterAction.Submit(PSEUDO, EMAIL, PASSWORD))
        viewModel.onAction(RegisterAction.Submit(PSEUDO, EMAIL, PASSWORD))
        assertEquals(1, registerRequests.size)
    }

    @Test
    fun registeringSignsInWithTheSameCredentials() = runTest {
        viewModel.onAction(RegisterAction.Submit(PSEUDO, EMAIL, PASSWORD))

        val user = user(id = USER_ID, pseudo = PSEUDO, email = EMAIL)
        register.complete(Result.success(user))
        login.complete(Result.success(loginResponse(user, TOKEN)))

        assertEquals(RegisterRequest(email = EMAIL, password = PASSWORD, pseudo = PSEUDO), registerRequests.single())
        assertEquals(LoginRequest(email = EMAIL, password = PASSWORD), loginRequests.single())
        assertTrue(session.isAuthenticated.value)
        assertEquals(PSEUDO, session.pseudo.value)
        assertEquals(RegisterUiState(), viewModel.uiState.value)
    }

    @Test
    fun goingBackToTheLoginClearsTheError() = runTest {
        viewModel.onAction(RegisterAction.Submit(PSEUDO, EMAIL, PASSWORD))
        register.complete(Result.failure(httpError(HTTP_CONFLICT, body = "")))

        viewModel.onAction(RegisterAction.OpenLogin)

        assertEquals(RegisterUiState(), viewModel.uiState.value)
    }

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
