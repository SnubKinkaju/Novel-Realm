package com.novelrealm.mobile.app.notify.permission

import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NotificationPermissionViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val store = PushStore(InMemorySharedPreferences())

    // Built once the rule set the main dispatcher, which its state is shared on.
    private val viewModel by lazy { NotificationPermissionViewModel(store) }

    @Test
    fun theRequestIsMadeOncePerSession() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        assertFalse(viewModel.uiState.value.asked)

        viewModel.onAction(NotificationPermissionAction.Asked)
        assertTrue(viewModel.uiState.value.asked)

        store.clear()
        assertFalse(viewModel.uiState.value.asked)
    }
}
