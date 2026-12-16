package com.novelrealm.mobile.feature.updates.selection

import androidx.compose.runtime.Immutable

/** Whether the marks of a selection are still being written. */
@Immutable
data class UpdatesSelectionUiState(val writing: Boolean = false)
