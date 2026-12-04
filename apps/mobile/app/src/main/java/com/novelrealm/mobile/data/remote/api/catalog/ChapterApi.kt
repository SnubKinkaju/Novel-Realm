package com.novelrealm.mobile.data.remote.api.catalog

import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto
import retrofit2.http.GET
import retrofit2.http.Path

interface ChapterApi {

    /** The chapters of a novel, without their content. */
    @GET("api/chapters/novel/{novelId}")
    suspend fun getChaptersByNovel(@Path("novelId") novelId: Long): List<ChapterDto>

    @GET("api/chapters/{id}")
    suspend fun getChapter(@Path("id") id: Long): ChapterDetailDto
}
