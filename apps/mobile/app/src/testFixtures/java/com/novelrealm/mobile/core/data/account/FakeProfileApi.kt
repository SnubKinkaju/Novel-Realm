package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.api.ProfileApi
import com.novelrealm.client.model.ChangePasswordRequest
import com.novelrealm.client.model.UpdateProfileRequest
import com.novelrealm.client.model.UserResponse
import okhttp3.MultipartBody
import java.io.IOException

/**
 * A [ProfileApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer. The image handlers receive the
 * image the route names, [ImageKind.AVATAR] or [ImageKind.BANNER].
 */
class FakeProfileApi : ProfileApi {

    var onMe: suspend () -> UserResponse = { throw IOException("no profile set up") }
    var onUpdateMe: suspend (UpdateProfileRequest) -> UserResponse = { throw UnsupportedOperationException() }
    var onUploadImage: suspend (ImageKind, MultipartBody.Part) -> UserResponse =
        { _, _ -> throw UnsupportedOperationException() }
    var onDeleteImage: suspend (ImageKind) -> UserResponse = { throw UnsupportedOperationException() }
    var onChangePassword: suspend (ChangePasswordRequest) -> Unit = {}
    var onDeleteMe: suspend () -> Unit = {}

    override suspend fun me(): UserResponse = onMe()

    override suspend fun updateMe(updateProfileRequest: UpdateProfileRequest): UserResponse =
        onUpdateMe(updateProfileRequest)

    override suspend fun uploadAvatar(file: MultipartBody.Part): UserResponse = onUploadImage(ImageKind.AVATAR, file)

    override suspend fun uploadBanner(file: MultipartBody.Part): UserResponse = onUploadImage(ImageKind.BANNER, file)

    override suspend fun deleteAvatar(): UserResponse = onDeleteImage(ImageKind.AVATAR)

    override suspend fun deleteBanner(): UserResponse = onDeleteImage(ImageKind.BANNER)

    override suspend fun changePassword(changePasswordRequest: ChangePasswordRequest) =
        onChangePassword(changePasswordRequest)

    override suspend fun deleteMe() = onDeleteMe()
}
