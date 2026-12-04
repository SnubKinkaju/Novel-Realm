package com.novelrealm.mobile.ui.gif

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.local.GifFavoritesStore
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifPageDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.discussion.GifRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Each keystroke restarts the wait, so only the query the reader stops on reaches the server. */
internal const val SEARCH_DEBOUNCE_MILLIS = 350L

/**
 * The state of the GIF picker. Each opening starts afresh on the trending GIFs, as the picker has nothing to leave
 * behind: the only result that counts is the GIF handed to the composer.
 */
class GifPickerViewModel(
    private val gifRepository: GifRepository,
    private val favoritesStore: GifFavoritesStore,
) : ViewModel() {

    private val browsing = MutableStateFlow(GifPickerState())
    private var pageJob: Job? = null
    private var nextPageJob: Job? = null

    val state: StateFlow<GifPickerState> = combine(browsing, favoritesStore.favorites) { picker, favorites ->
        picker.copy(favorites = favorites)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, GifPickerState(favorites = favoritesStore.favorites.value))

    fun open() {
        nextPageJob?.cancel()
        browsing.value = GifPickerState()
        loadFirstPage(debounce = false)
    }

    fun setQuery(query: String) {
        if (query == browsing.value.query) return

        browsing.update { it.copy(query = query) }
        if (!browsing.value.showingFavorites) {
            loadFirstPage(debounce = query.isNotBlank())
        }
    }

    fun setFavoritesView(visible: Boolean) = browsing.update { it.copy(favoritesView = visible) }

    fun toggleFavorite(gif: GifDto) = favoritesStore.toggle(gif)

    fun loadMore() {
        val current = browsing.value
        if (current.nextPosition.isBlank() || current.loadingMore) return

        browsing.update { it.copy(loadingMore = true) }
        nextPageJob = viewModelScope.launch {
            val result = fetchPage(current.query, current.nextPosition)
            browsing.update { picker -> appendPage(picker, result).copy(loadingMore = false) }
        }
    }

    private fun loadFirstPage(debounce: Boolean) {
        val query = browsing.value.query
        pageJob?.cancel()
        pageJob = viewModelScope.launch {
            if (debounce) delay(SEARCH_DEBOUNCE_MILLIS)

            browsing.update { it.copy(loading = true, error = null) }
            val result = fetchPage(query, position = null)
            browsing.update { picker -> replacePage(picker, result).copy(loading = false) }
        }
    }

    private suspend fun fetchPage(query: String, position: String?): ApiResult<GifPageDto> =
        if (query.isNotBlank()) {
            gifRepository.search(query, cursor = position)
        } else {
            gifRepository.featured(cursor = position)
        }

    private fun replacePage(picker: GifPickerState, result: ApiResult<GifPageDto>): GifPickerState = when (result) {
        is ApiResult.Success -> picker.copy(results = result.data.results, nextPosition = result.data.next)
        is ApiResult.Error -> picker.copy(error = result.userMessage())
    }

    private fun appendPage(picker: GifPickerState, result: ApiResult<GifPageDto>): GifPickerState = when (result) {
        is ApiResult.Success -> picker.copy(
            results = (picker.results + result.data.results).distinctBy { it.id },
            nextPosition = result.data.next,
        )
        is ApiResult.Error -> picker
    }
}
