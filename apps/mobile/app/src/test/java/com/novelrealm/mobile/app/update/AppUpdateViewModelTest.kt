package com.novelrealm.mobile.app.update

import com.novelrealm.mobile.core.data.release.FakeReleaseApi
import com.novelrealm.mobile.core.data.release.ReleaseRepository
import com.novelrealm.mobile.core.data.release.ReleaseStore
import com.novelrealm.mobile.core.data.release.release
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.ServerStub
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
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
    fun aCheckOffersAgainAReleaseThatWasPutOff() {
        viewModel(installedVersion = "1.3.0").onAction(AppUpdateAction.Dismiss)

        val viewModel = viewModel(installedVersion = "1.3.0")

        viewModel.onAction(AppUpdateAction.Check)

        assertEquals("1.4.0", viewModel.uiState.value.offer?.version)
        assertEquals(UpdateCheck.IDLE, viewModel.uiState.value.check)
    }

    @Test
    fun theAnswerAtStartDoesNotHideWhatACheckFound() {
        ReleaseStore(preferences).dismiss("1.4.0")

        val startup = CompletableDeferred<Unit>()
        var calls = 0
        releaseApi.onLatest = {
            if (calls++ == 0) startup.await()
            release("1.4.0")
        }

        val viewModel = viewModel(installedVersion = "1.3.0")

        viewModel.onAction(AppUpdateAction.Check)
        startup.complete(Unit)

        assertEquals("1.4.0", viewModel.uiState.value.offer?.version)
    }

    @Test
    fun aCheckSaysTheAppIsUpToDateWhenNoReleaseIsNewer() {
        val viewModel = viewModel(installedVersion = "1.4.0")

        viewModel.onAction(AppUpdateAction.Check)

        assertNull(viewModel.uiState.value.offer)
        assertEquals(UpdateCheck.UP_TO_DATE, viewModel.uiState.value.check)
    }

    @Test
    fun aCheckThatCannotReachTheServerSaysSo() {
        val viewModel = viewModel(installedVersion = "1.3.0")
        releaseApi.onLatest = { throw IOException("offline") }

        viewModel.onAction(AppUpdateAction.Check)

        assertEquals(UpdateCheck.FAILED, viewModel.uiState.value.check)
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
            ioDispatcher = mainDispatcherRule.dispatcher,
            installedVersion = installedVersion,
        ),
        releaseStore = ReleaseStore(preferences),
    )
}
