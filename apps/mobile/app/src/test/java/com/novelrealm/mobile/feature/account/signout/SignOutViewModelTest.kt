package com.novelrealm.mobile.feature.account.signout

import com.novelrealm.mobile.core.data.syncapply.SyncResponseApplier
import com.novelrealm.mobile.core.data.syncprofile.FirstSignIn
import com.novelrealm.mobile.core.data.syncprofile.ProfileFiles
import com.novelrealm.mobile.core.data.syncprofile.ProfileSteps
import com.novelrealm.mobile.core.data.syncprofile.ProfileSwitcher
import com.novelrealm.mobile.core.data.syncprofile.ProfileWrites
import com.novelrealm.mobile.core.data.syncrun.FakeSyncServer
import com.novelrealm.mobile.core.data.syncrun.SyncDevice
import com.novelrealm.mobile.core.data.syncschedule.SyncHooks
import com.novelrealm.mobile.core.data.syncschedule.SyncScheduler
import com.novelrealm.mobile.core.data.syncschedule.SyncWork
import com.novelrealm.mobile.core.data.syncstatus.SyncStatusRepository
import com.novelrealm.mobile.core.database.profile.ProfileKey
import com.novelrealm.mobile.core.database.write.NovelWriteLocks
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.nio.file.Files
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The jobs of the sync, which this test never runs. */
private object NoWork : SyncWork {
    override fun sync(profile: ProfileKey, delayMillis: Long, attempt: Int) = Unit

    override fun syncPeriodically(profile: ProfileKey) = Unit

    override fun uploadCovers(profile: ProfileKey) = Unit

    override suspend fun cancel(profile: ProfileKey) = Unit
}

/** A switch of profile this test never makes. */
private object NoSteps : ProfileSteps {
    override suspend fun stop(profile: ProfileKey) = Unit

    override fun start(profile: ProfileKey) = Unit
}

/** The sign-out of plan 2.12 while changes wait: the member tries again rather than leaving them behind. */
class SignOutViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun aRetryAfterTheChangesFailedToLeaveSignsOutOnceTheyReachedTheServer() = runTest {
        val server = FakeSyncServer()
        val phone = SyncDevice.open(server)
        val model = SignOutViewModel(status(phone))

        phone.addNovel()
        server.loseNextAnswer = true
        model.onAction(SignOutAction.Start(removeData = false))
        advanceUntilIdle()

        val asked = model.uiState.value

        model.onAction(SignOutAction.Retry)
        advanceUntilIdle()

        assertEquals(listOf(true, false), listOf(asked.asking, asked.done))
        assertEquals(listOf(false, true, 0L), listOf(model.uiState.value.asking, model.uiState.value.done,
            model.uiState.value.pending))
    }

    private fun TestScope.status(phone: SyncDevice): SyncStatusRepository {
        val fixture = phone.fixture
        val files = ProfileFiles(Files.createTempDirectory("profiles").toFile())
        val firstSignIn = FirstSignIn(fixture.profiles, files, { error("no other file") }) {
            SyncResponseApplier(it, NovelWriteLocks())
        }

        val switcher = ProfileSwitcher(fixture.profiles, fixture.handler, ProfileWrites(fixture.profiles,
            backgroundScope), firstSignIn, files, NoSteps)
        val scheduler = SyncScheduler(NoWork, phone.loop, fixture.handler, backgroundScope, object : SyncHooks {})

        return SyncStatusRepository(fixture.handler, phone.loop, scheduler, switcher)
    }
}
