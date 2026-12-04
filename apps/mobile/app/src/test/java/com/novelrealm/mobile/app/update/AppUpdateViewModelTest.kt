package com.novelrealm.mobile.app.update

import com.novelrealm.mobile.core.data.release.FakeReleaseApi
import com.novelrealm.mobile.core.data.release.ReleaseRepository
import com.novelrealm.mobile.core.data.release.ReleaseStore
import com.novelrealm.mobile.core.data.release.release
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.ServerStub
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppUpdateViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val releaseApi = FakeReleaseApi().apply { onLatest = { release("1.4.0") } }
    private val preferences = InMemorySharedPreferences()

    @Test
    fun theReleaseOfTheServerIsOfferedWhenItIsNewer() {
        val viewModel = viewModel(installedVersion = "1.3.0")

        assertEquals("1.4.0", viewModel.uiState.value.offer?.version)
    }

    @Test
    fun puttingOffHidesTheOfferAndKeepsItHiddenAtTheNextStart() {
        viewModel(installedVersion = "1.3.0").onAction(AppUpdateAction.Dismiss)

        assertNull(viewModel(installedVersion = "1.3.0").uiState.value.offer)
    }

    @Test
    fun aDownloadedApkIsHandedToTheInstallerOnce() = runTest {
        val viewModel = viewModel(installedVersion = "1.3.0")

        viewModel.onAction(AppUpdateAction.Download)

        val downloaded = viewModel.uiState.first { it.download is UpdateDownload.Ready }
        assertEquals((downloaded.download as UpdateDownload.Ready).apkPath, downloaded.pendingInstall)
        viewModel.onAction(AppUpdateAction.InstallerOpened)
        assertNull(viewModel.uiState.value.pendingInstall)
    }

    private fun viewModel(installedVersion: String) = AppUpdateViewModel(
        releaseRepository = ReleaseRepository(
            releaseApi = releaseApi,
            downloadClient = OkHttpClient.Builder().addInterceptor(ServerStub("apk bytes")).build(),
            downloadDirectory = folder.root.resolve("updates"),
            ioDispatcher = Dispatchers.IO,
            installedVersion = installedVersion,
        ),
        releaseStore = ReleaseStore(preferences),
    )
}
