package com.novelrealm.mobile.data.repository.account

import com.novelrealm.mobile.data.remote.api.account.UserApi
import com.novelrealm.mobile.data.remote.dto.account.ChangePasswordRequestDto
import com.novelrealm.mobile.data.remote.dto.account.PublicUserDto
import com.novelrealm.mobile.data.remote.dto.account.UpdatePreferencesRequestDto
import com.novelrealm.mobile.data.remote.dto.account.UpdateProfileRequestDto
import com.novelrealm.mobile.data.remote.dto.account.UserDto
import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.account.UserStatsDto
import com.novelrealm.mobile.data.remote.dto.discussion.MyCommentDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

private const val BYTES_PER_MEGABYTE = 1024L * 1024L
private const val AVATAR_MAX_MEGABYTES = 2
private const val BANNER_MAX_MEGABYTES = 4

private const val IMAGE_PART_NAME = "file"
private const val IMAGE_FILE_NAME = "upload"
private const val ANY_IMAGE_TYPE = "image/*"

/** The profile images, each with the route segment and the size limit the server sets for it. */
enum class ImageKind(val pathSegment: String, val maxMegabytes: Int) {
    AVATAR("avatar", AVATAR_MAX_MEGABYTES),
    BANNER("banner", BANNER_MAX_MEGABYTES),
    ;

    val maxBytes: Long get() = maxMegabytes * BYTES_PER_MEGABYTE
}

class UserRepository(private val userApi: UserApi) {

    suspend fun getMe(): ApiResult<UserDto> = safeApiCall { userApi.getMe() }

    suspend fun getMyStats(): ApiResult<UserStatsDto> = safeApiCall { userApi.getMyStats() }

    suspend fun search(query: String): ApiResult<List<UserSearchDto>> = safeApiCall { userApi.search(query) }

    suspend fun getPublicProfile(userId: Long): ApiResult<PublicUserDto> =
        safeApiCall { userApi.getPublicProfile(userId) }

    suspend fun getMyComments(page: Int): ApiResult<PageDto<MyCommentDto>> =
        safeApiCall { userApi.getMyComments(page) }

    suspend fun updateProfile(pseudo: String?, bio: String?): ApiResult<UserDto> =
        safeApiCall { userApi.updateProfile(UpdateProfileRequestDto(pseudo = pseudo, bio = bio)) }

    suspend fun updatePreferences(preferences: JsonObject): ApiResult<UserDto> =
        safeApiCall { userApi.updatePreferences(UpdatePreferencesRequestDto(preferences)) }

    suspend fun uploadImage(kind: ImageKind, bytes: ByteArray, mimeType: String?): ApiResult<UserDto> =
        safeApiCall { userApi.uploadImage(kind.pathSegment, imagePart(bytes, mimeType)) }

    suspend fun deleteImage(kind: ImageKind): ApiResult<UserDto> =
        safeApiCall { userApi.deleteImage(kind.pathSegment) }

    suspend fun changePassword(currentPassword: String, newPassword: String): ApiResult<Unit> =
        safeApiCall { userApi.changePassword(ChangePasswordRequestDto(currentPassword, newPassword)) }

    suspend fun deleteAccount(): ApiResult<Unit> = safeApiCall { userApi.deleteAccount() }
}

private fun imagePart(bytes: ByteArray, mimeType: String?): MultipartBody.Part =
    MultipartBody.Part.createFormData(
        name = IMAGE_PART_NAME,
        filename = IMAGE_FILE_NAME,
        body = bytes.toRequestBody((mimeType ?: ANY_IMAGE_TYPE).toMediaTypeOrNull()),
    )
