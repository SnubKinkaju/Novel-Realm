package com.novelrealm.mobile.data.remote.dto.paging

import kotlinx.serialization.Serializable

const val DEFAULT_PAGE_SIZE = 20

@Serializable
data class PageDto<T>(
    val content: List<T> = emptyList(),
    val page: Int = 0,
    val size: Int = 0,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
) {
    val isLastPage: Boolean get() = page >= totalPages - 1
}
