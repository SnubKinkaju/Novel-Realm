package com.novelrealm.mobile.data.remote.api.account

import com.novelrealm.mobile.data.remote.dto.account.ChangePasswordRequestDto
import com.novelrealm.mobile.data.remote.dto.account.PublicUserDto
import com.novelrealm.mobile.data.remote.dto.account.UpdatePreferencesRequestDto
import com.novelrealm.mobile.data.remote.dto.account.UpdateProfileRequestDto
import com.novelrealm.mobile.data.remote.dto.account.UserDto
import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.account.UserStatsDto
import com.novelrealm.mobile.data.remote.dto.discussion.MyCommentDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import okhttp3.MultipartBody

/**
 * A [UserApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeUserApi : UserApi {

    var onGetMe: suspend () -> UserDto = { throw UnsupportedOperationException() }
    var onGetMyStats: suspend () -> UserStatsDto = { UserStatsDto() }
    var onSearch: suspend (String) -> List<UserSearchDto> = { emptyList() }
    var onGetPublicProfile: suspend (Long) -> PublicUserDto = { throw UnsupportedOperationException() }
    var onGetMyComments: suspend (Int) -> PageDto<MyCommentDto> = { PageDto() }
    var onUpdateProfile: suspend (UpdateProfileRequestDto) -> UserDto = { throw UnsupportedOperationException() }
    var onUpdatePreferences: suspend (UpdatePreferencesRequestDto) -> UserDto =
        { throw UnsupportedOperationException() }
    var onUploadImage: suspend (String, MultipartBody.Part) -> UserDto =
        { _, _ -> throw UnsupportedOperationException() }
    var onDeleteImage: suspend (String) -> UserDto = { throw UnsupportedOperationException() }
    var onChangePassword: suspend (ChangePasswordRequestDto) -> Unit = {}
    var onDeleteAccount: suspend () -> Unit = {}

    override suspend fun getMe(): UserDto = onGetMe()

    override suspend fun getMyStats(): UserStatsDto = onGetMyStats()

    override suspend fun search(query: String): List<UserSearchDto> = onSearch(query)

    override suspend fun getPublicProfile(userId: Long): PublicUserDto = onGetPublicProfile(userId)

    override suspend fun getMyComments(page: Int, size: Int): PageDto<MyCommentDto> = onGetMyComments(page)

    override suspend fun updateProfile(body: UpdateProfileRequestDto): UserDto = onUpdateProfile(body)

    override suspend fun updatePreferences(body: UpdatePreferencesRequestDto): UserDto = onUpdatePreferences(body)

    override suspend fun uploadImage(image: String, file: MultipartBody.Part): UserDto = onUploadImage(image, file)

    override suspend fun deleteImage(image: String): UserDto = onDeleteImage(image)

    override suspend fun changePassword(body: ChangePasswordRequestDto) = onChangePassword(body)

    override suspend fun deleteAccount() = onDeleteAccount()
}
