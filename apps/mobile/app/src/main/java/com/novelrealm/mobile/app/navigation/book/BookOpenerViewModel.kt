package com.novelrealm.mobile.app.navigation.book

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.communitybook.CommunityBookOpener
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Opens the books the community names: each tap is resolved on the phone's database, where the novel or the chapter
 * is found or made from its locator, and the root opens the local route the state then holds, once.
 */
internal class BookOpenerViewModel(private val opener: CommunityBookOpener) : ViewModel() {
    private val state = MutableStateFlow(BookOpenerUiState())
    val uiState: StateFlow<BookOpenerUiState> = state.asStateFlow()
    private var taps = 0L

    fun onAction(action: BookOpenerAction) {
        when (action) {
            is BookOpenerAction.Open -> open(action)
            is BookOpenerAction.Shown -> state.update { if (it.target == action.target) it.copy(target = null) else it }
            BookOpenerAction.MissingShown -> state.update { it.copy(missing = false) }
        }
    }

    private fun open(action: BookOpenerAction.Open) {
        val tap = ++taps

        viewModelScope.launch {
            val opened = opener.open(action.book)

            state.update {
                if (opened == null) it.copy(missing = true) else it.copy(target = BookTarget(tap, opened))
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { BookOpenerViewModel(appContainer().communityBooks.opener) } }
    }
}
