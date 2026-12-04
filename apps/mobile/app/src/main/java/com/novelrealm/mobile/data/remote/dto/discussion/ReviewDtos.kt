package com.novelrealm.mobile.data.remote.dto.discussion

import kotlinx.serialization.Serializable

@Serializable
data class ReviewDto(
    val id: Long,
    val userId: Long,
    val pseudo: String = "",
    val avatarUrl: String? = null,
    val rating: Int = 0,
    val body: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

/** [distribution] always holds the keys "1" to "5", each with the number of reviews of that rating. */
@Serializable
data class ReviewSummaryDto(
    val average: Double = 0.0,
    val count: Long = 0,
    val distribution: Map<String, Long> = emptyMap(),
)

@Serializable
data class UpsertReviewRequestDto(
    val rating: Int,
    val body: String? = null,
)
