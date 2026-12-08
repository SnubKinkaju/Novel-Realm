package com.novelrealm.mobile.feature.profile.showcase

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.ShowcaseNovelResponse
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ShowcaseViewModel(
    private val memberId: Long,
    private val handle: SavedStateHandle,
    private val members: MemberRepository,
    private val library: LibraryRepository,
) : ViewModel() {
    private val state = MutableStateFlow(ShowcaseUiState())
    val uiState: StateFlow<ShowcaseUiState> = state.asStateFlow()

    init {
        load()
    }

    fun onAction(action: ShowcaseAction) {
        when (action) {
            ShowcaseAction.Load -> load()
            is ShowcaseAction.Toggle -> toggle(action.id)
            is ShowcaseAction.Replace -> replace(action.outgoing, action.incoming)
            ShowcaseAction.Save -> save()
        }
    }

    private fun load() {
        viewModelScope.launch {
            when (val profile = members.profile(memberId)) {
                is ApiResult.Error -> state.update { it.copy(error = profile) }
                is ApiResult.Success -> loadBooks(profile.data.showcase)
            }
        }
    }

    private suspend fun loadBooks(chosen: List<ShowcaseNovelResponse>) {
        when (val result = library.getLibrary()) {
            is ApiResult.Error -> state.update { it.copy(error = result) }
            is ApiResult.Success -> {
                val libraryBooks = result.data.map { entry ->
                    val novel = entry.novel
                    ShowcaseNovelResponse(author = novel.author, coverImageUrl = novel.coverImageUrl,
                        id = novel.id, title = novel.title)
                }

                val original = chosen.map { it.id }
                val books = (chosen + libraryBooks).distinctBy { it.id }
                val available = books.mapTo(mutableSetOf()) { it.id }
                val selected = handle.get<LongArray>("chosen")?.filter { it in available } ?: original
                state.value = ShowcaseUiState(books, original, selected)
            }
        }
    }

    private fun toggle(id: Long) {
        val current = state.value

        if (current.saving || current.books.orEmpty().none { it.id == id }) return

        val selected = when {
            id in current.selected -> current.selected - id
            current.selected.size < MAX_SHOWCASE -> current.selected + id
            else -> return
        }

        select(selected)
    }

    private fun replace(outgoing: Long, incoming: Long) {
        val current = state.value

        if (current.books.orEmpty().none { it.id == incoming }) return

        select(current.selected.replacing(outgoing, incoming))
    }

    private fun select(selected: List<Long>) {
        if (state.value.saving) return

        handle["chosen"] = selected.toLongArray()
        state.update { it.copy(selected = selected, error = null) }
    }

    private fun save() {
        val current = state.value

        if (current.saving || current.saved || !current.hasChanges) return
        state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val result = members.saveShowcase(current.selected)) {
                is ApiResult.Error -> state.update { it.copy(error = result, saving = false) }
                is ApiResult.Success -> state.update { it.copy(saved = true, saving = false) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val handle = createSavedStateHandle()
                ShowcaseViewModel(handle.toRoute<ShowcaseRoute>().userId, handle, appContainer().memberRepository,
                    appContainer().libraryRepository)
            }
        }
    }
}
