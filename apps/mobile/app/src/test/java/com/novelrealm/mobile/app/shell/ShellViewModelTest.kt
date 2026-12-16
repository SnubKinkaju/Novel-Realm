package com.novelrealm.mobile.app.shell

import app.cash.turbine.test
import com.novelrealm.client.api.MessagingStreamApi
import com.novelrealm.client.model.EventKind
import com.novelrealm.client.model.MessagingStreamResponse
import com.novelrealm.client.model.NotificationReadResponse
import com.novelrealm.client.model.SourceKind
import com.novelrealm.client.model.UnreadCountResponse
import com.novelrealm.client.model.UnreadResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.libraryupdate.run.LibraryUpdateRepository
import com.novelrealm.mobile.core.data.libraryupdate.work.StartLibraryUpdate
import com.novelrealm.mobile.core.data.messages.MessagingLiveRepository
import com.novelrealm.mobile.core.data.notification.FakeNotificationApi
import com.novelrealm.mobile.core.data.notification.notificationRepository
import com.novelrealm.mobile.core.data.preferences.OwnAvatarStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.core.data.syncschedule.AppForeground
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

private const val ACCOUNT = 7L
private const val OTHER_ACCOUNT = 8L

class ShellViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val notificationApi = FakeNotificationApi()
    private val notifications = notificationRepository(notificationApi)
    private val session = SessionStore(TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() })
    private val avatars = OwnAvatarStore(InMemorySharedPreferences())
    private val libraryPreferences = LibraryPreferences(InMemoryPreferenceStore())

    // Built once the rule set the main dispatcher: it starts to follow the pushes at once.
    private var updateStarts = true

    private val viewModel by lazy {
        ShellViewModel(notifications, session, avatars, messaging,
            LibraryUpdateRepository(StartLibraryUpdate { updateStarts }, libraryPreferences))
    }

    private var messageUnread = 0L
    private val messaging by lazy {
        MessagingLiveRepository(object : MessagingStreamApi {
            override suspend fun stream(device: String?) =
                MessagingStreamResponse(null, null, EventKind.REFRESH, null, null)

            override suspend fun unread() = UnreadResponse(0, 0, 0, messageUnread, messageUnread)
        }, emptyFlow(), Json, CoroutineScope(Dispatchers.Main))
    }

    @Test
    fun refreshShowsTheUnreadCountOfTheServer() = runTest {
        notificationApi.onUnreadCount = { UnreadCountResponse(4) }

        viewModel.uiState.test {
            assertEquals(0L, awaitItem().unreadCount)
            viewModel.onAction(ShellAction.RefreshBell)
            assertEquals(4L, awaitItem().unreadCount)
        }
    }

    @Test
    fun theBellIsAskedOnTheWayIntoTheForegroundWithoutTheScreenAsking() = runTest {
        notificationApi.onUnreadCount = { UnreadCountResponse(5) }

        val updates = LibraryUpdateRepository(StartLibraryUpdate { true }, libraryPreferences)

        val shell = ShellViewModel(notifications, session, avatars, messaging, updates, AppForeground())

        assertEquals(5L, shell.uiState.value.unreadCount)
    }

    @Test
    fun refreshAlsoCountsTheConversationsWithUnreadMessages() = runTest {
        notificationApi.onUnreadCount = { UnreadCountResponse(1) }
        messageUnread = 2

        viewModel.onAction(ShellAction.RefreshBell)

        assertEquals(2L, viewModel.uiState.value.messageUnread)
        assertEquals(1L, viewModel.uiState.value.unreadCount)
    }

    @Test
    fun aRemoteRefreshUpdatesTheSharedBadge() = runTest {
        notificationApi.onUnreadCount = { UnreadCountResponse(2) }
        assertEquals(0L, viewModel.uiState.value.unreadCount)

        notifications.refresh()

        assertEquals(2L, viewModel.uiState.value.unreadCount)
    }

    @Test
    fun readingTheDisplayedCommentShowsTheCombinedInboxCount() = runTest {
        notificationApi.onMarkCommentRead = { _, _ -> NotificationReadResponse(marked = 1, unreadCount = 3) }

        notificationApi.onUnreadCount = { UnreadCountResponse(3) }
        notifications.markCommentRead(SourceKind.CHAPTER_COMMENT, 9)

        assertEquals(3L, viewModel.uiState.value.unreadCount)
    }

    @Test
    fun aFailedRefreshKeepsThePreviousCount() = runTest {
        notificationApi.onUnreadCount = { UnreadCountResponse(3) }
        viewModel.onAction(ShellAction.RefreshBell)

        notificationApi.onUnreadCount = { throw IOException("offline") }
        viewModel.onAction(ShellAction.RefreshBell)

        assertEquals(3L, viewModel.uiState.value.unreadCount)
    }

    @Test
    fun theAvatarShowsThePictureKeptForTheSignedInAccount() {
        session.onAuthenticated("token", "Lia", ACCOUNT)
        avatars.remember(ACCOUNT, "Liane", "/avatars/7.webp")

        assertEquals(ShellUiState(0L, ACCOUNT, "Liane", "/avatars/7.webp"), viewModel.uiState.value)
    }

    @Test
    fun anAvatarKeptForAnotherAccountLeavesTheInitialsOfTheSession() {
        avatars.remember(OTHER_ACCOUNT, "Noé", "/avatars/8.webp")
        session.onAuthenticated("token", "Lia", ACCOUNT)

        assertEquals(ShellUiState(0L, ACCOUNT, "Lia", null), viewModel.uiState.value)
    }

    @Test
    fun aStartOfTheLibraryUpdateSaysWhatItUpdatesOrThatOneAlreadyRuns() = runTest {
        val shown = mutableListOf<Int?>()

        viewModel.onAction(ShellAction.UpdateLibrary(null))
        shown += viewModel.uiState.value.updateToast?.message
        viewModel.onAction(ShellAction.UpdateLibrary(2))
        shown += viewModel.uiState.value.updateToast?.message
        updateStarts = false
        viewModel.onAction(ShellAction.UpdateLibrary(null))
        shown += viewModel.uiState.value.updateToast?.message
        viewModel.onAction(ShellAction.ToastShown(checkNotNull(viewModel.uiState.value.updateToast).id))

        assertEquals(listOf(R.string.library_updating_library_message, R.string.library_updating_shelf_message,
            R.string.library_update_running_message), shown)
        assertEquals(null, viewModel.uiState.value.updateToast)
    }

    @Test
    fun theRecentsBadgeCountsTheNewChaptersNotSeenYet() = runTest {
        assertEquals(0L, viewModel.uiState.value.newUpdates)

        libraryPreferences.newUpdatesCount.set(3)

        assertEquals(3L, viewModel.uiState.value.newUpdates)
    }

    @Test
    fun theRecentsBadgeStaysEmptyWhenTheSettingHidesTheCount() = runTest {
        libraryPreferences.newUpdatesCount.set(3)
        libraryPreferences.newShowUpdatesCount.set(false)

        assertEquals(0L, viewModel.uiState.value.newUpdates)
    }
}
