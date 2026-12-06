package com.novelrealm.mobile.feature.library.selection

import com.novelrealm.client.model.LibraryItemResponse

sealed interface LibraryUndo {
    data class EmptyShelf(val name: String, val nextId: Long?, val defaultDestination: Boolean,
        val restoredId: Long? = null) : LibraryUndo
    data class Removal(val entry: LibraryItemResponse, val restoredAt: String? = null) : LibraryUndo
}
