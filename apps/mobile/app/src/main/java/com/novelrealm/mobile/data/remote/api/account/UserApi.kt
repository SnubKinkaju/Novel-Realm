package com.novelrealm.mobile.data.remote.api.account

import com.novelrealm.mobile.data.remote.dto.account.ChangePasswordRequestDto
import com.novelrealm.mobile.data.remote.dto.account.PublicUserDto
import com.novelrealm.mobile.data.remote.dto.account.UpdatePreferencesRequestDto
import com.novelrealm.mobile.data.remote.dto.account.UpdateProfileRequestDto
import com.novelrealm.mobile.data.remote.dto.account.UserDto
import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.account.UserStatsDto
import com.novelrealm.mobile.data.remote.dto.discussion.MyCommentDto
import com.novelrealm.mobile.data.remote.dto.paging.DEFAULT_PAGE_SIZE
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * A call the server answers with 204 returns `Unit`: Retrofit then skips the conversion of the empty body and still
 * throws an `HttpException` on an error status, which `safeApiCall` expects.
 */
interface UserApi {

    @GET("api/users/me")
    suspend fun getMe(): UserDto

    @GET("api/users/me/stats")
    suspend fun getMyStats(): UserStatsDto

    /** The mention autocompletion: the server returns a few matches and never the signed-in user. */
    @GET("api/users/search")
    suspend fun search(@Query("q") query: String): List<UserSearchDto>

    @GET("api/users/{id}")
    suspend fun getPublicProfile(@Path("id") userId: Long): PublicUserDto

    /** Every comment of the signed-in user, chapter and passage alike, the most recent first. */
    @GET("api/users/me/comments")
    suspend fun getMyComments(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = DEFAULT_PAGE_SIZE,
    ): PageDto<MyCommentDto>

    @PATCH("api/users/me")
    suspend fun updateProfile(@Body body: UpdateProfileRequestDto): UserDto

    @PATCH("api/users/me")
    suspend fun updatePreferences(@Body body: UpdatePreferencesRequestDto): UserDto

    /**
     * Sends a profile image to `avatar` or `banner`. The server reads the part named exactly `file` and recognises the
     * format by its first bytes (JPEG, PNG or WebP only), whatever the file name says.
     */
    @Multipart
    @POST("api/users/me/{image}")
    suspend fun uploadImage(@Path("image") image: String, @Part file: MultipartBody.Part): UserDto

    @DELETE("api/users/me/{image}")
    suspend fun deleteImage(@Path("image") image: String): UserDto

    @PUT("api/users/me/password")
    suspend fun changePassword(@Body body: ChangePasswordRequestDto)

    @DELETE("api/users/me")
    suspend fun deleteAccount()
}
