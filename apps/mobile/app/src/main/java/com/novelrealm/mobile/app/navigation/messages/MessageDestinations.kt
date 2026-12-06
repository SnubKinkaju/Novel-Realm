package com.novelrealm.mobile.app.navigation.messages

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.novelrealm.mobile.app.notify.direct.DirectMessageNotifier
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.feature.messages.compose.NewMessageNavigation
import com.novelrealm.mobile.feature.messages.compose.NewMessageRoute
import com.novelrealm.mobile.feature.messages.compose.NewMessageScreen
import com.novelrealm.mobile.feature.messages.conversation.ConversationNavigation
import com.novelrealm.mobile.feature.messages.conversation.ConversationRoute
import com.novelrealm.mobile.feature.messages.conversation.ConversationScreen
import com.novelrealm.mobile.feature.messages.mailbox.MailboxNavigation
import com.novelrealm.mobile.feature.messages.mailbox.MailboxRoute
import com.novelrealm.mobile.feature.messages.mailbox.MailboxScreen
import com.novelrealm.mobile.feature.messages.settings.MessageSettingsNavigation
import com.novelrealm.mobile.feature.messages.settings.MessageSettingsRoute
import com.novelrealm.mobile.feature.messages.settings.MessageSettingsScreen
import com.novelrealm.mobile.feature.messages.sharing.SharedQuoteScreen
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import com.novelrealm.mobile.feature.profile.visit.PublicProfileRoute
import com.novelrealm.mobile.feature.quote.forge.ForgeNavigation
import com.novelrealm.mobile.feature.reader.chapter.MessageGifPickerScreen
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import com.novelrealm.mobile.feature.socialfeed.post.PostRoute

internal fun NavGraphBuilder.messageDestinations(controller: NavHostController) {
    screen<MailboxRoute>(controller) { nav ->
        MailboxScreen(MailboxNavigation(nav.back, { id -> nav.navigate(ConversationRoute(conversationId = id)) },
            { nav.navigate(NewMessageRoute) }, { nav.navigate(MessageSettingsRoute) },
            { id -> nav.navigate(PublicProfileRoute(id)) }), nav.entry.toRoute<MailboxRoute>().folder)
    }

    screen<NewMessageRoute>(controller) { nav ->
        NewMessageScreen(NewMessageNavigation(nav.back, { conversation, member ->
            nav.navigate(ConversationRoute(conversation, member)) {
                popUpTo<NewMessageRoute> { inclusive = true }
            }
        }))
    }

    screen<MessageSettingsRoute>(controller) { nav -> MessageSettingsScreen(MessageSettingsNavigation(nav.back)) }
    screen<ConversationRoute>(controller) { nav ->
        val context = LocalContext.current
        val notifier = remember(context) { DirectMessageNotifier(context.applicationContext) }
        ConversationScreen(ConversationNavigation(nav.back, { id ->
            nav.navigate(PublicProfileRoute(id, fromConversation = true))
        },
            { id -> nav.navigate(NovelDetailRoute(id)) }, { novel, chapter, block ->
                nav.navigate(if (block == null) ReaderRoute(novel, chapter) else ReaderRoute(novel, chapter,
                    block = block))
            }, notifier::dismiss, { visible, pick, close -> MessageGifPickerScreen(visible, pick, close) },
            { card, modifier -> SharedQuoteScreen(card, ForgeNavigation::preview, modifier) },
            { nav.navigate(MessageSettingsRoute) }, onPost = { post -> nav.navigate(PostRoute(post)) }))
    }
}
