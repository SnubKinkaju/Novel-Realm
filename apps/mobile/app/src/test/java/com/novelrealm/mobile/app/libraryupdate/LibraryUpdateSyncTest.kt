package com.novelrealm.mobile.app.libraryupdate

import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettings
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettingsStore
import com.novelrealm.mobile.core.data.session.AccountKey
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryUpdateSyncTest {

    private val store = LibraryUpdateSettingsStore(InMemorySharedPreferences())
    private val written = mutableListOf<Boolean>()

    private fun TestScope.signIn(server: Boolean?) {
        LibraryUpdateSync(backgroundScope, store, { server }) { written += it }.onSessionStarted(AccountKey("7"))
        runCurrent()
    }

    @Test
    fun aDeviceThatNeverChoseTakesTheChoiceOfTheServerDaily() = runTest {
        signIn(server = true)

        assertEquals(LibraryUpdateSettings(intervalHours = LibraryUpdateSettings.DAILY, chosen = true),
            store.settings.value)
    }

    @Test
    fun aDeviceThatNeverChoseWritesNothingAndStaysOff() = runTest {
        signIn(server = false)

        assertEquals(listOf(LibraryUpdateSettings(), emptyList<Boolean>()), listOf(store.settings.value, written))
    }

    @Test
    fun theChoiceOfTheDeviceIsWrittenAtSignInThenAtEachChange() = runTest {
        store.update { it.copy(intervalHours = 48, chosen = true) }
        signIn(server = false)

        store.update { it.copy(intervalHours = 12) }
        runCurrent()
        store.update { it.copy(intervalHours = 0) }
        runCurrent()

        assertEquals(listOf(true, false), written)
    }
}
