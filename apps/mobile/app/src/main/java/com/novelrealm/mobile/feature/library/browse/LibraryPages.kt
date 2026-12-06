package com.novelrealm.mobile.feature.library.browse

import kotlinx.coroutines.flow.Flow
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.tabs.LibraryTab

internal data class LibraryPages(val tabs: List<LibraryTab>, val state: LibraryUiState, val onTab: (Int) -> Unit,
    val scrollToTop: Flow<Unit>)
