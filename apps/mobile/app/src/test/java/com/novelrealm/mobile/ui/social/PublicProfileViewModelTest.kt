package com.novelrealm.mobile.ui.social

import com.novelrealm.mobile.data.remote.api.account.FakeUserApi
import com.novelrealm.mobile.data.remote.dto.account.PublicUserDto
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.net.HttpURLConnection.HTTP_NOT_FOUND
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

private const val READER_ID = 7L
private val READER = PublicUserDto(id = READER_ID, pseudo = "Noé", bio = "Grand lecteur")

class PublicProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var missing = false
    private val requestedIds = mutableListOf<Long>()

    private val userApi = FakeUserApi().apply {
        onGetPublicProfile = { userId ->
            requestedIds += userId

            if (missing) throw notFound()
            READER
        }
    }

    @Test
    fun theProfileOfTheRequestedReaderIsShown() = runTest {
        val state = PublicProfileViewModel(READER_ID, UserRepository(userApi)).state.value

        assertEquals(READER, state.user)
        assertFalse(state.isLoading)
        assertEquals(listOf(READER_ID), requestedIds)
    }

    @Test
    fun anUnknownReaderShowsTheMessageOfTheServerAndCanBeRetried() = runTest {
        missing = true

        val viewModel = PublicProfileViewModel(READER_ID, UserRepository(userApi))

        assertNull(viewModel.state.value.user)
        assertEquals("Utilisateur introuvable", viewModel.state.value.error)

        missing = false
        viewModel.load()

        assertEquals(READER, viewModel.state.value.user)
        assertNull(viewModel.state.value.error)
    }
}

private fun notFound(): HttpException {
    val body = """{"message":"Utilisateur introuvable"}""".toResponseBody("application/json".toMediaType())

    return HttpException(Response.error<PublicUserDto>(HTTP_NOT_FOUND, body))
}
