package com.novelrealm.mobile.app.shell

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.feature.inbox.overview.InboxRoute
import com.novelrealm.mobile.feature.messages.mailbox.MailboxRoute
import com.novelrealm.mobile.feature.socialfeed.timeline.FeedScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ShellRouteTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun messagesAndNotificationsOpenTheirRespectiveRootDestinations() {
        val destinations = mutableListOf<Any>()
        val bell = inboxBell(0) { destinations += it }
        val navigation = feedNavigation({ destinations += it }) {}.copy(bell = { bell })
        compose.setContent {
            NovelRealmTheme {
                FeedScreen(navigation)
            }
        }

        compose.onNodeWithContentDescription("Messages").performClick()
        compose.onNodeWithContentDescription("Notifications").performClick()
        compose.runOnIdle { assertEquals(listOf(MailboxRoute(), InboxRoute), destinations) }
    }
}
