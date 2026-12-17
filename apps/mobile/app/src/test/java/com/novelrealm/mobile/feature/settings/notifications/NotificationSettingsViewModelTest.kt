package com.novelrealm.mobile.feature.settings.notifications

import com.novelrealm.client.api.MessagingSettingsApi
import com.novelrealm.client.model.EffectiveAudience
import com.novelrealm.client.model.MessagingSettingsRequest
import com.novelrealm.client.model.MessagingSettingsResponse
import com.novelrealm.mobile.core.data.messages.MessagingSettingsRepository
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import com.novelrealm.mobile.core.preference.synced.SplitPreferenceStore
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NotificationSettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val device = InMemoryPreferenceStore()
    private val synced = InMemoryPreferenceStore()
    private val store = SplitPreferenceStore(device, synced)
    private val account = CompletableDeferred<MessagingSettingsResponse>()
    private val messages = MessagingSettingsRepository(object : MessagingSettingsApi {
        override suspend fun settings(): MessagingSettingsResponse = account.await()

        override suspend fun update(messagingSettingsRequest: MessagingSettingsRequest): MessagingSettingsResponse =
            error("A library setting must not change message previews")
    })

    @Test
    fun libraryTitlesStayHiddenOnThisDeviceAfterReopeningSettings() = runTest {
        val model = NotificationSettingsViewModel(messages, LibraryPreferences(store))

        assertFalse(model.uiState.value.hideLibraryTitles)

        model.onAction(NotificationSettingsAction.HideLibraryTitles(true))

        val reopened = NotificationSettingsViewModel(messages, LibraryPreferences(store))

        assertTrue(reopened.uiState.value.hideLibraryTitles)
        assertTrue(synced.getAll().isEmpty())
    }

    @Test
    fun changingLibraryPrivacyWhileLoadingPreviewsKeepsBothValues() = runTest {
        val library = LibraryPreferences(store)
        val model = NotificationSettingsViewModel(messages, library)

        backgroundScope.launch { model.uiState.collect {} }
        model.onAction(NotificationSettingsAction.Refresh)
        model.onAction(NotificationSettingsAction.HideLibraryTitles(true))
        runCurrent()

        assertTrue(model.uiState.value.busy)
        assertTrue(model.uiState.value.hideLibraryTitles)

        account.complete(MessagingSettingsResponse(EffectiveAudience.FOLLOWERS, false, true, null))
        runCurrent()

        assertEquals(false, model.uiState.value.previews)
        assertTrue(model.uiState.value.hideLibraryTitles)

        library.hideLibraryNotificationTitles.set(false)
        runCurrent()

        assertFalse(model.uiState.value.hideLibraryTitles)
    }
}
