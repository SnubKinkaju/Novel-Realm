package com.novelrealm.mobile.di

import androidx.annotation.MainThread
import androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.discussion.DiscussionComposerStore
import com.novelrealm.mobile.core.data.discussion.GifFavoritesRepository
import com.novelrealm.mobile.core.data.discussion.GifRepository
import kotlinx.coroutines.CoroutineScope

internal class ReaderDiscussions(private val users: UserRepository, private val gifs: GifRepository,
    private val scope: CoroutineScope, private val gifFavorites: GifFavoritesRepository) {
    private class Reader(val composer: DiscussionComposerStore, var panels: Int = 0)

    private val readers = mutableMapOf<ViewModelStore, Reader>()

    /** Rotation retains the entry. Popping it clears every panel and releases the shared lookup. */
    @MainThread
    fun <T : ViewModel> create(extras: CreationExtras, factory: (DiscussionComposerStore) -> T): T {
        val owner = checkNotNull(extras[VIEW_MODEL_STORE_OWNER_KEY]).viewModelStore
        val reader = readers.getOrPut(owner) { Reader(DiscussionComposerStore(users, gifs, scope, gifFavorites)) }
        val model = factory(reader.composer)
        reader.panels++
        model.addCloseable {
            reader.panels--

            if (reader.panels == 0) readers.remove(owner)?.composer?.close()
        }

        return model
    }
}
