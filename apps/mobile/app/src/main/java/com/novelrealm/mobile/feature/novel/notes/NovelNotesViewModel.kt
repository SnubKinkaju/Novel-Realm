// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, MangaNotesViewModel of app/src/main/java/eu/kanade/tachiyomi/ui/manga/notes/
// MangaNotesScreen.kt.
// Modified for Novel Realm: the notes as plain text, the app having no Markdown editor.
package com.novelrealm.mobile.feature.novel.notes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.novelpage.NovelEditRepository
import com.novelrealm.mobile.core.data.novelpage.NovelPageRepository
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Mihon's notes of a manga: read once, each edit written on the app's scope. */
class NovelNotesViewModel(
    saved: SavedStateHandle,
    page: NovelPageRepository,
    private val edits: NovelEditRepository,
) : ViewModel() {

    private val novelId = saved.toRoute<NovelNotesRoute>().novelId
    private val state = MutableStateFlow(NovelNotesUiState())

    val uiState: StateFlow<NovelNotesUiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            val novel = page.novel(novelId).first()

            state.value = NovelNotesUiState(novel.title, novel.notes)
        }
    }

    fun onAction(action: NovelNotesAction) {
        when (action) {
            is NovelNotesAction.Update -> update(action.notes)
        }
    }

    private fun update(notes: String) {
        if (state.value.notes == null || notes == state.value.notes) return

        state.update { it.copy(notes = notes) }
        edits.keepNotes(novelId, notes)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val pages = appContainer().novelPages

                NovelNotesViewModel(createSavedStateHandle(), pages.page, pages.edits)
            }
        }
    }
}
