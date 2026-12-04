package com.novelrealm.mobile.data.remote.dto.discussion

import kotlinx.serialization.Serializable

/**
 * [url] is the animated GIF and [previewUrl] a still image of it, shown while the animation loads. [width] and [height]
 * give the ratio before anything loads, so that the grid does not jump.
 */
@Serializable
data class GifDto(
    val id: String = "",
    val url: String = "",
    val previewUrl: String = "",
    val width: Int = 0,
    val height: Int = 0,
)

/** [next] is the opaque cursor of the next page; it is empty on the last page. */
@Serializable
data class GifPageDto(
    val results: List<GifDto> = emptyList(),
    val next: String = "",
)

@Serializable
data class GifAvailabilityDto(
    val available: Boolean = false,
)
