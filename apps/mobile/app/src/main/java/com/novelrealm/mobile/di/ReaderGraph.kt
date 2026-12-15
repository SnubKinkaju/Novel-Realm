package com.novelrealm.mobile.di

import androidx.annotation.MainThread
import androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.anchor.AnchorRepository
import com.novelrealm.mobile.core.data.catalog.ChapterPreparation
import com.novelrealm.mobile.core.data.discussion.DiscussionComposerStore
import com.novelrealm.mobile.core.data.discussion.GifFavoritesRepository
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.ui.readertext.ReaderTextWarmup
import kotlinx.coroutines.CoroutineScope

/**
 * How the app makes a chapter ready to open: its marks fetched into the memory the reader draws them from, its words
 * shaped with the reader's type as the preferences hold it at that moment, its paragraphs hashed into the memory the
 * marks are placed from. The passages and anchors are built on first use, as the reader builds them while its chapter
 * loads.
 */
internal class ReaderChapterPreparation(
    private val passages: () -> PassageRepository,
    private val anchors: () -> AnchorRepository,
    private val text: ReaderTextWarmup,
    private val preferences: PreferencesStore,
) : ChapterPreparation {

    override suspend fun fetchMarks(chapterId: Long) {
        passages().activities.prefetch(chapterId)
    }

    override fun shapeText(chapterId: Long, content: String, percent: Int) {
        text.warm(chapterId, content, preferences.state.value.reader.type, percent)
    }

    override suspend fun hashText(chapterId: Long, content: String) {
        anchors().anchorsOf(chapterId, content)
    }
}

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
