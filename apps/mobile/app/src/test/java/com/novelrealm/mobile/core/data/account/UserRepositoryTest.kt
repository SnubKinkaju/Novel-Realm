package com.novelrealm.mobile.core.data.account

import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.test.runTest
import okhttp3.MultipartBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Test

private const val IMAGE_SIZE = 64
private val USER = user(id = 1, pseudo = "Lia", email = "lia@example.org")

class UserRepositoryTest {

    private var lastUpload: Pair<ImageKind, MultipartBody.Part>? = null
    private var lastDeletion: ImageKind? = null

    private val profileApi = FakeProfileApi().apply {
        onUploadImage = { image, file ->
            lastUpload = image to file
            USER
        }

        onDeleteImage = { image ->
            lastDeletion = image
            USER
        }
    }

    private val repository = userRepository(profileApi = profileApi)

    @Test
    fun imageIsSentAsTheFilePartOfItsRoute() = runTest {
        val result = repository.uploadImage(ImageKind.BANNER, ByteArray(IMAGE_SIZE), mimeType = null)

        assertEquals(ApiResult.Success(USER), result)

        val (route, part) = requireNotNull(lastUpload)
        assertEquals(ImageKind.BANNER, route)
        assertEquals("""form-data; name="file"; filename="upload"""", part.headers?.get("Content-Disposition"))
        assertEquals("image/*", part.body.contentType().toString())
        assertEquals(IMAGE_SIZE.toLong(), Buffer().also { part.body.writeTo(it) }.size)
    }

    @Test
    fun imageIsDeletedOnItsRoute() = runTest {
        repository.deleteImage(ImageKind.AVATAR)

        assertEquals(ImageKind.AVATAR, lastDeletion)
    }
}
