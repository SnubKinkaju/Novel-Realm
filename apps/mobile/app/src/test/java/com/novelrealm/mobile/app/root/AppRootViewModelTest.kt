package com.novelrealm.mobile.app.root

import com.novelrealm.mobile.app.notify.display.LOCAL_NOTIFICATION_ID
import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.core.data.account.AuthRepository
import com.novelrealm.mobile.core.data.account.FakeAuthApi
import com.novelrealm.mobile.core.data.notification.FakeNotificationApi
import com.novelrealm.mobile.core.data.notification.OpenedPushRepository
import com.novelrealm.mobile.core.data.notification.notificationRepository
import com.novelrealm.mobile.core.data.preferences.AccentId
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.preferences.ThemeMode
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val TOKEN = "header.payload.signature"
private const val PSEUDO = "Lectrice"

class AppRootViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var logoutFailure: Exception? = null
    private val authApi = FakeAuthApi().apply { onLogout = { logoutFailure?.let { throw it } } }
    private val session = SessionStore(TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() })
    private val markedRead = mutableListOf<Long>()
    private val retries = mutableListOf<Pair<Long, Long?>>()
    private val notificationApi = FakeNotificationApi().apply { onMarkRead = { markedRead += it } }

    @Test
    fun theRootFollowsTheSessionWhereverItEnds() = runTest {
        val viewModel = newViewModel(newPreferences(backgroundScope))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        assertFalse(viewModel.uiState.value.isSignedIn)

        session.onAuthenticated(TOKEN, PSEUDO)
        assertTrue(viewModel.uiState.value.isSignedIn)

        session.onUnauthorized()
        assertFalse(viewModel.uiState.value.isSignedIn)
    }

    @Test
    fun theWholeAppTakesTheThemeOfThePreferences() = runTest {
        val preferences = newPreferences(backgroundScope)
        val viewModel = newViewModel(preferences)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        preferences.setThemeMode(ThemeMode.DARK)
        preferences.setAccent(AccentId.AMBER)

        assertEquals(
            AppRootUiState(isSignedIn = false, themeMode = ThemeMode.DARK, accent = AccentId.AMBER),
            viewModel.uiState.value,
        )
    }

    @Test
    fun signingOutEndsTheSessionEvenWhenTheServerIsUnreachable() = runTest {
        val viewModel = newViewModel(newPreferences(backgroundScope))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        session.onAuthenticated(TOKEN, PSEUDO)
        logoutFailure = IOException("offline")

        viewModel.onAction(AppRootAction.SignOut)

        assertFalse(viewModel.uiState.value.isSignedIn)
        assertFalse(session.sessionExpired.value)
    }

    // A notification tapped while signed out waits for the sign-in, then opens and is read once there.
    @Test
    fun aTappedNotificationWaitsForTheNavigationThenIsRead() = runTest {
        val viewModel = newViewModel(newPreferences(backgroundScope))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        val target = PushTarget(notificationId = 30, novelId = 1, chapterId = 10, openComments = true)

        viewModel.onAction(AppRootAction.OpenNotification(target))
        assertEquals(target, viewModel.uiState.value.pendingTarget)
        assertEquals(emptyList<Long>(), markedRead)

        session.onAuthenticated(TOKEN, PSEUDO)
        viewModel.onAction(AppRootAction.NotificationOpened(target))

        assertNull(viewModel.uiState.value.pendingTarget)
        assertEquals(listOf(30L), markedRead)
    }

    // The new chapters an update of the library found are the app's own notifications, which the server never sent.
    @Test
    fun aNotificationOfTheAppItselfOpensWithoutMarkingAnythingRead() = runTest {
        session.onAuthenticated(TOKEN, PSEUDO, userId = 7L)

        val viewModel = newViewModel(newPreferences(backgroundScope))
        val target = PushTarget(notificationId = LOCAL_NOTIFICATION_ID, novelId = 1, chapterId = 10)

        viewModel.onAction(AppRootAction.NotificationOpened(target))

        assertTrue(markedRead.isEmpty())
        assertTrue(retries.isEmpty())
    }

    @Test
    fun anOfflineTapSchedulesAnotherReadForTheSameAccount() = runTest {
        session.onAuthenticated(TOKEN, PSEUDO, userId = 7L)
        notificationApi.onMarkRead = { throw IOException("offline") }

        val viewModel = newViewModel(newPreferences(backgroundScope))
        val target = PushTarget(notificationId = 30, novelId = 1, chapterId = 10, openComments = true)
        viewModel.onAction(AppRootAction.NotificationOpened(target))

        assertEquals(listOf(30L to 7L), retries)
    }

    @Test
    fun anOfflineTapIsDiscardedWhenAnotherAccountSignsIn() = runTest {
        session.onAuthenticated(TOKEN, PSEUDO, userId = 8L)

        assertTrue(openedPushRepository().acknowledge(30, account = 7))
        assertTrue(markedRead.isEmpty())
    }

    private fun openedPushRepository() =
        OpenedPushRepository(notificationRepository(notificationApi), session) { id, account ->
            retries += id to account
        }

    private fun newViewModel(preferences: PreferencesStore) = AppRootViewModel(
        authRepository = AuthRepository(authApi, session),
        sessionStore = session,
        preferencesStore = preferences,
        openedPushRepository = ::openedPushRepository,
    )

    private fun newPreferences(scope: CoroutineScope) =
        PreferencesStore(InMemorySharedPreferences(), scope) { ApiResult.Success(Unit) }
}
