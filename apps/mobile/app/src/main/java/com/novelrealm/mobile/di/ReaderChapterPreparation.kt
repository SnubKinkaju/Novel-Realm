package com.novelrealm.mobile.di

import com.novelrealm.mobile.core.data.catalog.ChapterPreparation
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.ui.readertext.ReaderTextWarmup

/**
 * How the app makes a chapter ready to open: its marks fetched into the memory the reader draws them from, its words
 * shaped with the reader's type as the preferences hold it at that moment. The passages are built on first use, as
 * the reader builds them while its chapter loads.
 */
internal class ReaderChapterPreparation(
    private val passages: () -> PassageRepository,
    private val text: ReaderTextWarmup,
    private val preferences: PreferencesStore,
) : ChapterPreparation {

    override suspend fun fetchMarks(chapterId: Long) {
        passages().activities.prefetch(chapterId)
    }

    override fun shapeText(chapterId: Long, content: String, percent: Int) {
        text.warm(chapterId, content, preferences.state.value.reader.type, percent)
    }
}
