package com.novelrealm.mobile.data.remote.dto.catalog

import kotlinx.serialization.Serializable

@Serializable
data class NovelDto(
    val id: Long,
    val title: String,
    val author: String? = null,
    val description: String? = null,
    val coverImageUrl: String? = null,
    val status: String? = null,
    val createdAt: String? = null,
)

/** [status] is `ONGOING` or `COMPLETED`. */
@Serializable
data class NovelDetailDto(
    val id: Long,
    val title: String,
    val author: String? = null,
    val description: String? = null,
    val coverImageUrl: String? = null,
    val status: String? = null,
    val createdAt: String? = null,
    val genres: List<GenreDto> = emptyList(),
    val averageRating: Double = 0.0,
    val ratingCount: Long = 0,
)

@Serializable
data class GenreDto(
    val id: Long,
    val name: String,
)
