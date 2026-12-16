package com.novelrealm.mobile.feature.library.settings

import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.feature.library.pipeline.ItemPreferences
import com.novelrealm.mobile.feature.library.pipeline.LibraryDisplay

/** What the library's sheet shows: the filters and badges of its novels, and how its pages draw. */
@Immutable
data class LibrarySettingsUiState(
    val item: ItemPreferences = ItemPreferences(),
    val display: LibraryDisplay = LibraryDisplay(),
)
