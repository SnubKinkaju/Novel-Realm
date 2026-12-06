package com.novelrealm.mobile.app.navigation.messages

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.novelrealm.mobile.app.notify.direct.DirectMessageNotifier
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
    val back: () -> Unit = { controller.popBackStack() }
    composable<MailboxRoute> { entry ->
        MailboxScreen(MailboxNavigation(back, { id -> controller.navigate(ConversationRoute(conversationId = id)) },
            { controller.navigate(NewMessageRoute) }, { controller.navigate(MessageSettingsRoute) },
            { id -> controller.navigate(PublicProfileRoute(id)) }), entry.toRoute<MailboxRoute>().folder)
    }

    composable<NewMessageRoute> {
        NewMessageScreen(NewMessageNavigation(back, { conversation, member ->
            controller.navigate(ConversationRoute(conversation, member)) {
                popUpTo<NewMessageRoute> { inclusive = true }
            }
        }))
    }

    composable<MessageSettingsRoute> { MessageSettingsScreen(MessageSettingsNavigation(back)) }
    composable<ConversationRoute> {
        val context = LocalContext.current
        val notifier = remember(context) { DirectMessageNotifier(context.applicationContext) }
        ConversationScreen(ConversationNavigation(back, { id ->
            controller.navigate(PublicProfileRoute(id, fromConversation = true))
        },
            { id -> controller.navigate(NovelDetailRoute(id)) }, { novel, chapter, block ->
                controller.navigate(if (block == null) ReaderRoute(novel, chapter) else ReaderRoute(novel, chapter,
                    block = block))
            }, notifier::dismiss, { visible, pick, close -> MessageGifPickerScreen(visible, pick, close) },
            { card, modifier -> SharedQuoteScreen(card, ForgeNavigation::preview, modifier) },
            { controller.navigate(MessageSettingsRoute) }, onPost = { post -> controller.navigate(PostRoute(post)) }))
    }
}
