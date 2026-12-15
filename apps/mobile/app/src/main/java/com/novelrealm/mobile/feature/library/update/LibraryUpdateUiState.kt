package com.novelrealm.mobile.feature.library.update

import com.novelrealm.mobile.core.designsystem.text.UiText

/**
 * The update of the library as its screen sees it: the [notice] of the last request until it is shown, as Mihon's
 * snackbar, and the count of the updates [ended], each of which brings the library new chapters.
 */
data class LibraryUpdateUiState(val notice: UiText? = null, val ended: Int = 0)
