package com.novelrealm.mobile.feature.member

import com.novelrealm.client.model.UserResponse
import com.novelrealm.mobile.core.data.account.FakeUserApi
import com.novelrealm.mobile.core.data.account.user
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.HttpURLConnection.HTTP_NOT_FOUND

private const val READER_ID = 7L
private val READER = user(id = READER_ID, pseudo = "Noé").copy(bio = "Grand lecteur")

class PublicProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var missing = false
    private val requestedIds = mutableListOf<Long>()

    private val userApi = FakeUserApi().apply {
        onFindById = { userId ->
            requestedIds += userId

            if (missing) throw notFound()
            READER
        }
    }

    @Test
    fun theProfileOfTheRequestedReaderIsShown() = runTest {
        val uiState = PublicProfileViewModel(READER_ID, userRepository(userApi = userApi)).uiState.value

        assertEquals(READER, uiState.user)
        assertFalse(uiState.isLoading)
        assertEquals(listOf(READER_ID), requestedIds)
    }

    @Test
    fun anUnknownReaderShowsTheMessageOfTheServerAndCanBeRetried() = runTest {
        missing = true

        val viewModel = PublicProfileViewModel(READER_ID, userRepository(userApi = userApi))

        assertNull(viewModel.uiState.value.user)
        assertEquals("Utilisateur introuvable", viewModel.uiState.value.error)

        missing = false
        viewModel.onAction(PublicProfileAction.Retry)

        assertEquals(READER, viewModel.uiState.value.user)
        assertNull(viewModel.uiState.value.error)
    }
}

private fun notFound(): HttpException {
    val body = """{"message":"Utilisateur introuvable"}""".toResponseBody("application/json".toMediaType())

    return HttpException(Response.error<UserResponse>(HTTP_NOT_FOUND, body))
}
