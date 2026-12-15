package com.novelrealm.mobile.feature.explore.sources

import com.novelrealm.mobile.core.data.source.sources.SourceEntry
import com.novelrealm.mobile.core.data.source.sources.SourceLanguages
import com.novelrealm.mobile.feature.explore.sources.SourceListItem.Header
import com.novelrealm.mobile.feature.explore.sources.SourceListItem.Item
import org.junit.Assert.assertEquals
import org.junit.Test

class SourcesUiStateTest {

    @Test
    fun theLastUsedHeadsTheListThenThePinnedThenEachLanguageAndThoseWithoutOneLast() {
        val alpha = SourceEntry(1, "Alpha", "en", supportsLatest = true)
        val pinned = SourceEntry(2, "Brume", "fr", supportsLatest = false, pinned = true)
        val bare = SourceEntry(3, "Bare", "", supportsLatest = false)
        val lumiere = SourceEntry(4, "Lumière", "fr", supportsLatest = true)
        val lastUsed = alpha.copy(usedLast = true)

        val items = sourceItems(listOf(alpha, bare, pinned, lumiere, lastUsed))

        assertEquals(
            listOf(Header(SourceLanguages.LAST_USED), Item(lastUsed), Header(SourceLanguages.PINNED), Item(pinned),
                Header("en"), Item(alpha), Header("fr"), Item(lumiere), Header(""), Item(bare)),
            items,
        )
    }
}
