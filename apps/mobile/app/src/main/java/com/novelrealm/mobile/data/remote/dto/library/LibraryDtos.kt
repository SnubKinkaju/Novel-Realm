package com.novelrealm.mobile.data.remote.dto.library

import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import kotlinx.serialization.Serializable

private const val PLAN_TO_READ = "PLAN_TO_READ"

/** A followed novel. [status] is `PLAN_TO_READ`, `READING`, `COMPLETED` or `PAUSED`. */
@Serializable
data class LibraryEntryDto(
    val novel: NovelDto,
    val status: String = PLAN_TO_READ,
    val addedAt: String? = null,
)

/** A null [status] lets the server file the novel under `PLAN_TO_READ`. */
@Serializable
data class AddLibraryEntryRequestDto(
    val novelId: Long,
    val status: String? = null,
)

@Serializable
data class UpdateLibraryStatusRequestDto(
    val status: String,
)
