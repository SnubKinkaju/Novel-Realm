package com.novelrealm.mobile.feature.library.update

import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateScope

/** What the library asks of its update: to update a scope, and that the notice of the last request was shown. */
sealed interface LibraryUpdateAction {

    data class Update(val scope: LibraryUpdateScope) : LibraryUpdateAction

    data object NoticeShown : LibraryUpdateAction
}
