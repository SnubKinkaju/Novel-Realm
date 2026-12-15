package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.api.ProfileApi
import com.novelrealm.client.model.AuthProviderType
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.ServerStub
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

private const val BASE_URL = "http://localhost/"
private const val JSON_MEDIA_TYPE = "application/json"
private const val USER_JSON = """{"id":1,"pseudo":"Lia","email":"lia@example.org","bio":null,"avatarUrl":null,
    "bannerUrl":null,"provider":"GOOGLE","preferences":{"accent":"azure"},"createdAt":"2026-01-01T00:00:00Z",
    "admin":false,"language":"fr","autoLibraryUpdate":false}"""

/** The requests the account sends through the generated client, and the answers it reads, checked on the wire. */
class UserRepositoryWireTest {

    private val server = ServerStub(USER_JSON)
    private val repository = userRepository(profileApi = retrofit(server).create(ProfileApi::class.java))

    @Test
    fun profileImagesHaveARouteEach() = runTest {
        repository.uploadImage(ImageKind.AVATAR, ByteArray(1), mimeType = null)
        assertEquals("POST /api/users/me/avatar", server.line())

        repository.deleteImage(ImageKind.BANNER)
        assertEquals("DELETE /api/users/me/banner", server.line())
    }

    @Test
    fun aProfileUpdateAndAPreferencesUpdateEachSendOnlyTheirFields() = runTest {
        repository.updateProfile(pseudo = "Liane", bio = "")
        assertEquals("""{"bio":"","pseudo":"Liane"}""", server.body())

        repository.updatePreferences(JsonObject(mapOf("accent" to JsonPrimitive("azure"))))
        assertEquals("""{"preferences":{"accent":"azure"}}""", server.body())
    }

    @Test
    fun theOwnAccountIsReadWithItsProviderAndPreferences() = runTest {
        val account = (repository.getMe() as ApiResult.Success).data

        assertEquals(AuthProviderType.GOOGLE, account.provider)
        assertEquals("fr", account.language)
        assertEquals(JsonObject(mapOf("accent" to JsonPrimitive("azure"))), account.preferences)
    }

    @Test
    fun theLanguagePatchSendsOnlyTheEffectiveLanguage() = runTest {
        repository.syncLanguage("fr")
        assertEquals("GET /api/users/me", server.line())

        repository.syncLanguage("en")
        assertEquals("PATCH /api/users/me", server.line())
        assertEquals("""{"language":"en"}""", server.body())
    }

    // The settings of the Json of the app container: the left-out fields above depend on its default encodeDefaults.
    private fun retrofit(server: ServerStub): Retrofit =
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(OkHttpClient.Builder().addInterceptor(server).build())
            .addConverterFactory(
                Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                }.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()),
            )
            .build()
}
