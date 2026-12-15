// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateRequestStore
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateScope
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * The update of the library the screen asks for, as Mihon's library screen: the pull and Update shelf update the open
 * shelf, Update library the whole library as its settings say. The worker of the app runs it.
 */
class LibraryUpdateViewModel(private val requests: LibraryUpdateRequestStore) : ViewModel() {

    private val notice = MutableStateFlow<UiText?>(null)

    val uiState: StateFlow<LibraryUpdateUiState> = combine(notice, requests.state) { told, status ->
        LibraryUpdateUiState(told, status.finished)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LibraryUpdateUiState(ended = requests.state.value.finished))

    fun onAction(action: LibraryUpdateAction) {
        when (action) {
            is LibraryUpdateAction.Update -> notice.value = noticeOf(action.scope)
            LibraryUpdateAction.NoticeShown -> notice.value = null
        }
    }

    // A request while an update runs is dropped, and the notice says so, as Mihon's.
    private fun noticeOf(scope: LibraryUpdateScope): UiText = when {
        !requests.request(scope) -> UiText.Resource(R.string.library_update_running_message)
        scope == LibraryUpdateScope.Library -> UiText.Resource(R.string.library_updating_library_message)
        else -> UiText.Resource(R.string.library_updating_shelf_message)
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { LibraryUpdateViewModel(appContainer().libraryUpdateRequests) }
        }
    }
}

/** The shelf the library shows: one of the member's, or those on none, which a library without shelves holds all of. */
internal fun LibraryCriteria.updateScope(): LibraryUpdateScope {
    val shelf = categoryId

    return if (scope == ShelfScopeType.CATEGORY && shelf != null) {
        LibraryUpdateScope.Shelf(shelf)
    } else {
        LibraryUpdateScope.Unshelved
    }
}
