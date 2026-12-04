package com.novelrealm.mobile.ui.account

import com.novelrealm.mobile.data.local.SessionStore
import com.novelrealm.mobile.data.local.TokenStorage
import com.novelrealm.mobile.data.remote.api.account.FakeUserApi
import com.novelrealm.mobile.data.remote.dto.account.ChangePasswordRequestDto
import com.novelrealm.mobile.data.remote.dto.account.UserDto
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import java.net.HttpURLConnection.HTTP_CONFLICT
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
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

private const val CURRENT_PASSWORD = "ancien-secret"
private const val NEW_PASSWORD = "nouveau-secret"
private val ACCOUNT = UserDto(id = 1, pseudo = "Lia", email = "lia@example.org")
private val FILLED_FORM = PasswordForm(CURRENT_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)

class AccountViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var account = ACCOUNT
    private var passwordFailure: Exception? = null
    private var deletionFailure: Exception? = null
    private var lastPasswordChange: ChangePasswordRequestDto? = null

    private val userApi = FakeUserApi().apply {
        onGetMe = { account }
        onChangePassword = { body ->
            lastPasswordChange = body
            passwordFailure?.let { throw it }
        }

        onDeleteAccount = { deletionFailure?.let { throw it } }
    }

    private val sessionStore = SessionStore(TokenStorage { InMemorySharedPreferences() }).apply {
        onAuthenticated(token = "jeton", pseudo = ACCOUNT.pseudo)
    }

    private fun createViewModel() = AccountViewModel(UserRepository(userApi), sessionStore)

    @Test
    fun theScreenKnowsThePseudoToTypeAndWhetherTheAccountHasAPassword() = runTest {
        account = ACCOUNT.copy(provider = "GOOGLE")

        val state = createViewModel().state.value

        assertEquals("Lia", state.pseudo)
        assertTrue(state.isGoogleAccount)
    }

    @Test
    fun aSuccessfulChangeEmptiesTheFormAndTypingAgainClearsTheOutcome() = runTest {
        val viewModel = createViewModel()
        viewModel.editPasswordForm(FILLED_FORM)

        viewModel.changePassword()

        assertEquals(ChangePasswordRequestDto(CURRENT_PASSWORD, NEW_PASSWORD), lastPasswordChange)
        assertTrue(viewModel.state.value.passwordChanged)
        assertEquals(PasswordForm(), viewModel.state.value.passwordForm)

        viewModel.editPasswordForm(PasswordForm(currentPassword = "a"))
        assertFalse(viewModel.state.value.passwordChanged)
    }

    @Test
    fun anUnauthorizedAnswerMeansAWrongCurrentPasswordAndKeepsTheForm() = runTest {
        passwordFailure = httpError(HTTP_UNAUTHORIZED)

        val viewModel = createViewModel()
        viewModel.editPasswordForm(FILLED_FORM)

        viewModel.changePassword()

        assertEquals(WRONG_PASSWORD_MESSAGE, viewModel.state.value.passwordError)
        assertEquals(FILLED_FORM, viewModel.state.value.passwordForm)
        assertFalse(viewModel.state.value.isChangingPassword)
    }

    @Test
    fun aConflictWithoutMessageExplainsThatGoogleHoldsThePassword() = runTest {
        passwordFailure = httpError(HTTP_CONFLICT)

        val viewModel = createViewModel()
        viewModel.editPasswordForm(FILLED_FORM)

        viewModel.changePassword()

        assertEquals(
            "Ce compte utilise la connexion Google : le mot de passe se gère chez Google.",
            viewModel.state.value.passwordError,
        )
    }

    @Test
    fun deletingTheAccountEndsTheSession() = runTest {
        val viewModel = createViewModel()

        viewModel.deleteAccount()

        assertTrue(viewModel.state.value.accountDeleted)
        assertFalse(sessionStore.isAuthenticated.value)
    }

    @Test
    fun aFailedDeletionSaysWhyAndKeepsTheSession() = runTest {
        deletionFailure = IOException("timeout")

        val viewModel = createViewModel()

        viewModel.deleteAccount()

        assertEquals("Impossible de joindre le serveur. Vérifie ta connexion.", viewModel.state.value.deleteError)
        assertFalse(viewModel.state.value.accountDeleted)
        assertTrue(sessionStore.isAuthenticated.value)
        assertNull(viewModel.state.value.passwordError)
    }
}

/** An error status with no message, neither in the body nor in the status line, as HTTP/2 answers carry none. */
private fun httpError(code: Int): HttpException {
    val statusLine = okhttp3.Response.Builder()
        .code(code)
        .message("")
        .protocol(Protocol.HTTP_2)
        .request(Request.Builder().url("http://localhost/").build())
        .build()
    return HttpException(Response.error<Unit>("".toResponseBody(null), statusLine))
}
