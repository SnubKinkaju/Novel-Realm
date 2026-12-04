package com.novelrealm.mobile.data.remote.dto.catalog

import kotlinx.serialization.Serializable

/** A personal shelf and its novels. */
@Serializable
data class CategoryDto(
    val id: Long,
    val name: String,
    val novels: List<NovelDto> = emptyList(),
)

@Serializable
data class CategoryNameRequestDto(
    val name: String,
)

@Serializable
data class AddNovelToCategoryRequestDto(
    val novelId: Long,
)
