package com.novelrealm.mobile.feature.settings.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettings
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettingsStore
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class LibrarySettingsUiState(
    val layout: LibraryLayout,
    val perCategorySort: Boolean = false,
    val preference: ShelfPreferenceResponse? = null,
    val shelves: List<ShelfRowResponse> = emptyList(),
    val busy: Boolean = false,
    val error: ApiResult.Error? = null,
    val update: LibraryUpdateSettings = LibraryUpdateSettings(),
    /** The member whose shelves the update includes and excludes; null signed out, when the row is disabled. */
    val account: Long? = null,
)

internal sealed interface LibrarySettingsAction {
    data object Refresh : LibrarySettingsAction
    data class Layout(val value: LibraryLayout) : LibrarySettingsAction
    data class Destination(val value: ShelfPreferenceResponse) : LibrarySettingsAction
    data class PerCategorySort(val value: Boolean) : LibrarySettingsAction
    /** A change to the settings of the update of the library, which the member then chose on this device. */
    data class Update(val change: (LibraryUpdateSettings) -> LibraryUpdateSettings) : LibrarySettingsAction
    data class UpdateShelves(val included: Set<Long>, val excluded: Set<Long>) : LibrarySettingsAction
}

/** The settings of the library: its display, its shelves, and Mihon's global update kept by [updates]. */
internal class LibrarySettingsViewModel(
    private val display: LibraryDisplayStore,
    private val filing: ShelfFilingRepository,
    private val updates: LibraryUpdateSettingsStore,
    private val session: SessionStore,
) : ViewModel() {
    private val state = MutableStateFlow(LibrarySettingsUiState(display.read().layout, display.perCategorySort,
        update = updates.settings.value, account = session.userId()))
    val uiState: StateFlow<LibrarySettingsUiState> = state.asStateFlow()

    fun onAction(action: LibrarySettingsAction) {
        when (action) {
            LibrarySettingsAction.Refresh -> if (!state.value.busy) load()
            is LibrarySettingsAction.Destination -> if (!state.value.busy) save(action.value)
            is LibrarySettingsAction.Layout -> {
                display.write(display.read().copy(layout = action.value))
                state.update { it.copy(layout = action.value) }
            }
            is LibrarySettingsAction.PerCategorySort -> {
                display.perCategorySort = action.value
                state.update { it.copy(perCategorySort = action.value) }
            }
            is LibrarySettingsAction.Update -> changeUpdate(action.change)
            is LibrarySettingsAction.UpdateShelves -> state.value.account?.let { member ->
                changeUpdate { it.withShelves(member, action.included, action.excluded) }
            }
        }
    }

    private fun changeUpdate(change: (LibraryUpdateSettings) -> LibraryUpdateSettings) {
        updates.update { change(it).copy(chosen = true) }
        state.update { it.copy(update = updates.settings.value) }
    }

    private fun load() {
        state.update {
            it.copy(layout = display.read().layout, error = null, busy = true, update = updates.settings.value,
                account = session.userId())
        }

        viewModelScope.launch {
            val shelves = filing.summary()
            val preference = filing.preference()
            val error = shelves as? ApiResult.Error ?: preference as? ApiResult.Error
            state.update { it.copy(busy = false, error = error,
                shelves = shelves.dataOrNull()?.categories ?: it.shelves,
                preference = if (error == null) preference.dataOrNull() else it.preference) }
        }
    }

    private fun save(value: ShelfPreferenceResponse) {
        state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            when (val result = filing.setPreference(value)) {
                is ApiResult.Error -> state.update { it.copy(busy = false, error = result) }
                is ApiResult.Success -> state.update { it.copy(busy = false, preference = result.data) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                LibrarySettingsViewModel(container.libraryDisplayStore, container.shelfFilingRepository,
                    container.libraryUpdateSettingsStore, container.sessionStore)
            }
        }
    }
}
