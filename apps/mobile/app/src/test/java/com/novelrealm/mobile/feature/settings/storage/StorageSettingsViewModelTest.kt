package com.novelrealm.mobile.feature.settings.storage

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.data.download.DownloadTestbed
import com.novelrealm.mobile.core.data.download.files.DownloadSpaceCheck
import com.novelrealm.mobile.core.data.download.storage.StorageRepository
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StorageSettingsViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val chapterCache = Files.createTempDirectory("chapter_cache").toFile()

    private val libraryPreferences = LibraryPreferences(InMemoryPreferenceStore())

    private class Screen(val bed: DownloadTestbed, val viewModel: StorageSettingsViewModel) {
        val state get() = viewModel.uiState.value
    }

    private suspend fun TestScope.screen(): Screen {
        val io = UnconfinedTestDispatcher(testScheduler)
        val bed = DownloadTestbed.open(backgroundScope, io)
        val storage = StorageRepository(bed.manager, DownloadSpaceCheck(bed.meter), chapterCache, io)

        return Screen(bed, StorageSettingsViewModel(storage, libraryPreferences))
    }

    @Test
    fun theScreenMeasuresTheStorageTheDownloadsAndTheChapterCache() = runTest {
        val screen = screen()
        val (novel, chapters) = screen.bed.novelWithChapters(2)

        chapters.forEach { screen.bed.writeOnDisk(novel, it, "12345") }
        File(chapterCache, "a").writeText("123")
        screen.bed.meter.available = 300
        screen.bed.meter.total = 1_000
        screen.viewModel.onAction(StorageSettingsAction.Refresh)
        runCurrent()

        val usage = checkNotNull(screen.state.usage)

        assertEquals(10L, usage.downloads.used)
        assertEquals(300L, usage.downloads.available)
        assertEquals(1_000L, usage.downloads.total)
        assertEquals(2, usage.downloadCount)
        assertEquals(3L, usage.chapterCacheBytes)
    }

    @Test
    fun deletingEveryDownloadEmptiesTheFolderTheCacheAndTheQueue() = runTest {
        val screen = screen()
        val (novel, chapters) = screen.bed.novelWithChapters(3)

        chapters.forEach { screen.bed.writeOnDisk(novel, it) }
        assertTrue(screen.bed.root.listFiles().orEmpty().isNotEmpty())
        screen.bed.source.answer = { awaitCancellation() }
        screen.bed.manager.downloadChapters(novel, chapters.take(1), autoStart = false)
        screen.viewModel.onAction(StorageSettingsAction.DeleteAllDownloads)
        runCurrent()

        assertTrue(screen.bed.root.listFiles().orEmpty().isEmpty())
        assertEquals(0, screen.state.usage?.downloadCount)
        assertTrue(screen.bed.manager.queueState.value.isEmpty())
        assertEquals(0L, screen.state.usage?.downloads?.used)
        assertTrue(screen.state.notices.isEmpty())
    }

    @Test
    fun clearingTheChapterCacheUpdatesTheMeasuredSize() = runTest {
        val screen = screen()

        File(chapterCache, "a").writeText("1")
        File(chapterCache, "b").writeText("2")
        screen.viewModel.onAction(StorageSettingsAction.Refresh)
        runCurrent()
        assertEquals(2L, screen.state.usage?.chapterCacheBytes)

        screen.viewModel.onAction(StorageSettingsAction.ClearChapterCache)
        runCurrent()

        assertEquals(0L, screen.state.usage?.chapterCacheBytes)
        assertTrue(chapterCache.listFiles().orEmpty().isEmpty())

        val notice = screen.state.notices.single()

        assertEquals(UiText.Plural(R.plurals.settings_chapter_cache_cleared_message, 2), notice.message)
        screen.viewModel.onAction(StorageSettingsAction.NoticeShown(notice.id))
        assertTrue(screen.state.notices.isEmpty())
    }

    @Test
    fun theChapterCacheIsClearedAtLaunchOnlyWhenAsked() = runTest {
        val screen = screen()

        assertFalse(screen.state.autoClearChapterCache)

        screen.viewModel.onAction(StorageSettingsAction.SetAutoClearChapterCache(true))
        runCurrent()

        assertTrue(screen.state.autoClearChapterCache)
        assertTrue(libraryPreferences.autoClearChapterCache.get())
    }
}
