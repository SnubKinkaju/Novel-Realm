package com.novelrealm.mobile.feature.library.selection

import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import java.util.UUID

data class LibraryNotice(val id: String, val text: UiText, val undo: List<LibraryUndo> = emptyList(),
    val retry: Boolean = false)

internal fun LibraryUiState.withNotice(text: UiText, undo: List<LibraryUndo> = emptyList(),
    retry: Boolean = false): LibraryUiState =
    copy(notices = notices + LibraryNotice(UUID.randomUUID().toString(), text, undo, retry))
