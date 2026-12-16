// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaCoverViewModel.kt.
// Modified for Novel Realm: the share and the save of the app's card media; the custom cover through EditCustomCover,
// which the sync carries; the notices of the kit rather than a snackbar host.
package com.novelrealm.mobile.feature.novel.cover

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.asNovelCover
import com.novelrealm.mobile.core.data.novelpage.NovelPageRepository
import com.novelrealm.mobile.core.data.quotecard.CardMediaRepository
import com.novelrealm.mobile.core.data.quotecard.CardShipment
import com.novelrealm.mobile.core.data.synccover.EditCustomCover
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.di.appContainer
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** Mihon's cover sheet: the novel's cover in full, shared, saved, or replaced by an image of the phone. */
class NovelCoverViewModel(
    novelId: Long,
    page: NovelPageRepository,
    private val media: CardMediaRepository,
    private val covers: EditCustomCover,
) : ViewModel() {

    private val local = MutableStateFlow(NovelCoverUiState())

    val uiState: StateFlow<NovelCoverUiState> = combine(page.novel(novelId), local) { novel, state ->
        state.copy(novel = novel)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT.inWholeMilliseconds), NovelCoverUiState())

    fun onAction(action: NovelCoverAction) {
        when (action) {
            NovelCoverAction.Share -> run(SHARE_FAILED) { bitmap ->
                val intent = media.share(CardShipment(listOf(bitmap), null, ""))

                local.update { it.copy(send = intent) }
            }
            is NovelCoverAction.Save -> run(SAVE_FAILED) { bitmap -> save(bitmap, action.document) }
            is NovelCoverAction.Edit -> edit { novel -> covers.edit(novel, action.image) }
            NovelCoverAction.DeleteCustomCover -> edit { novel ->
                covers.delete(novel)
                true
            }
            NovelCoverAction.AddToLibraryFirst -> notify(ADD_FIRST)
            NovelCoverAction.ShareStarted -> local.update { it.copy(send = null) }
            is NovelCoverAction.NoticeDone -> local.update { state ->
                state.copy(notices = state.notices.filterNot { it.id == action.id })
            }
        }
    }

    private suspend fun save(bitmap: Bitmap, document: Uri?) {
        media.save(listOf(bitmap), null, document)
        notify(SAVED)
    }

    /** Mihon's editCover and deleteCustomCover: [block] changes the cover, and a notice says how it went. */
    private fun edit(block: suspend (Novel) -> Boolean) {
        val novel = uiState.value.novel ?: return

        viewModelScope.launch {
            val done = try {
                block(novel)
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }

            notify(if (done) UPDATED else UPDATE_FAILED)
        }
    }

    /** Loads the cover the novel shows, its custom cover first, then runs [block] on it; a failure says [failure]. */
    private fun run(failure: NrNotice, block: suspend (Bitmap) -> Unit) {
        val cover = uiState.value.novel?.asNovelCover() ?: return

        viewModelScope.launch {
            local.update { it.copy(busy = true) }

            val done = try {
                val bitmap = media.image(cover, enlarge = false)

                bitmap?.let { block(it) }
                bitmap != null
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }

            local.update { it.copy(busy = false) }

            if (!done) notify(failure)
        }
    }

    private fun notify(notice: NrNotice) = local.update { it.copy(notices = it.notices + notice) }

    companion object {
        private val STOP_TIMEOUT = 5.seconds
        private val SAVED = NrNotice("cover-saved", UiText.Resource(R.string.novel_cover_saved_message))
        private val SAVE_FAILED = NrNotice("cover-save-failed",
            UiText.Resource(R.string.novel_cover_save_failed_message))
        private val SHARE_FAILED = NrNotice("cover-share-failed",
            UiText.Resource(R.string.novel_cover_share_failed_message))
        private val UPDATED = NrNotice("cover-updated", UiText.Resource(R.string.novel_cover_updated_message))
        private val UPDATE_FAILED = NrNotice("cover-update-failed",
            UiText.Resource(R.string.novel_cover_update_failed_message))
        private val ADD_FIRST = NrNotice("cover-add-first", UiText.Resource(R.string.novel_cover_add_first_message))

        fun factory(novelId: Long) = viewModelFactory {
            initializer {
                val container = appContainer()

                NovelCoverViewModel(novelId, container.novelPages.page, container.cardMediaRepository,
                    container.editCustomCover)
            }
        }
    }
}
