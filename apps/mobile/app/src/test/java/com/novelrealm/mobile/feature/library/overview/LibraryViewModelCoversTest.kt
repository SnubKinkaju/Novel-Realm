package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.NoLibrarySnapshots
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The headers each cover of the library is asked with, those of the source of its novel. */
class LibraryViewModelCoversTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val api = LibraryScreenApiStub()

    @Test
    fun aRefreshAsksTheHeadersOfTheCoversBesideThePage() = runTest {
        val headers = mapOf(1L to mapOf("Referer" to "https://chikari.moe/"))
        val browse = LibraryBrowseRepository(api, api, api, api::resume)
        val filing = ShelfFilingRepository(api, api, api, FakeCategoryApi())
        val entries = LibraryRepository(FakeLibraryEntryApi(), covers = { headers })
        val library = LibraryViewModel(browse, filing, LibraryDisplayStore(InMemorySharedPreferences()),
            NoLibrarySnapshots, entries, ProgressRepository(FakeChapterProgressApi()))

        library.onAction(LibraryAction.Refresh)

        assertEquals(headers, library.uiState.value.coverHeaders)
    }
}
