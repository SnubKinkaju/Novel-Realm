package com.novelrealm.mobile.app.shell

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.novelrealm.mobile.app.cardprinter.printingCards
import com.novelrealm.mobile.app.navigation.profile.profileContentRoute
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import com.novelrealm.mobile.core.ui.sendto.SendItem
import com.novelrealm.mobile.feature.inbox.overview.InboxRoute
import com.novelrealm.mobile.feature.member.lists.MemberListsRoute
import com.novelrealm.mobile.feature.member.search.ReaderSearchRoute
import com.novelrealm.mobile.feature.messages.conversation.ConversationRoute
import com.novelrealm.mobile.feature.messages.mailbox.MailboxRoute
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import com.novelrealm.mobile.feature.profile.edit.EditProfileRoute
import com.novelrealm.mobile.feature.profile.overview.ProfileNavigation
import com.novelrealm.mobile.feature.profile.visit.PublicProfileRoute
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryRoute
import com.novelrealm.mobile.feature.settings.hub.SettingsRoute
import com.novelrealm.mobile.feature.socialfeed.composer.ComposerRoute
import com.novelrealm.mobile.feature.socialfeed.post.PostRoute
import com.novelrealm.mobile.feature.socialfeed.timeline.FeedNavigation
import com.novelrealm.mobile.feature.socialfeed.timeline.FeedRoute
import com.novelrealm.mobile.feature.socialfeed.timeline.FeedScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

@Serializable
data object ShellRoute

/**
 * [onOpen] opens a route of the root navigation full screen over the shell, such as a novel or the inbox.
 * [feedRequest] turns true when a screen over the shell asks for the Fil, as a post published from La Forge does, and
 * [feedShown] answers it once the Fil is shown.
 */
data class ShellNavigation(
    val onOpen: (route: Any) -> Unit,
    val feedRequest: StateFlow<Boolean> = MutableStateFlow(false),
    val feedShown: () -> Unit = {},
)

/** The key of the shell's entry that asks it for the Fil. */
internal const val SHOW_FEED = "show_feed"

internal fun feedNavigation(open: (Any) -> Unit, post: (PostRoute) -> Unit) = FeedNavigation(
    readers = { open(ReaderSearchRoute()) },
    messages = { open(MailboxRoute()) },
    member = { open(PublicProfileRoute(it)) },
    novel = { open(NovelDetailRoute(it)) },
    post = post,
    media = { publication, index -> GalleryRoute.post(publication, index)?.let(open) },
    compose = { open(ComposerRoute()) },
    editPost = { open(ComposerRoute(outboxKey = it)) },
    send = { open(SendItem.post(it)) },
)

internal fun profileNavigation(open: (Any) -> Unit, back: (() -> Unit)? = null) = ProfileNavigation(
    onOpen = { open(profileContentRoute(it)) },
    onReaders = { open(MemberListsRoute(it.memberId, it.pseudo, it.tab, it.owner, known = it.known)) },
    onFindReaders = { open(ReaderSearchRoute()) },
    onSettings = { open(SettingsRoute) },
    onMessage = { open(ConversationRoute(memberId = it)) },
    onConversation = { open(ConversationRoute(conversationId = it)) },
    onCustomize = { open(EditProfileRoute) },
    onPreview = { open(PublicProfileRoute(it, preview = true)) },
    onNovel = { open(NovelDetailRoute(it)) },
    onBack = back,
)

/** The bell every tab's bar shows: its badge counts [unread], and a tap opens the inbox over the shell. */
internal fun inboxBell(unread: Long, open: (Any) -> Unit) = NotificationBellSpec(unread) { open(InboxRoute) }

@Serializable
internal data object FeedStack

/**
 * The Fil's tab. A post opens through [open], full screen over the shell like a novel, so that its page has no bottom
 * bar and the bar comes back with the Fil as it was, with no change of height under either screen. Its bar shows the
 * shell's [bell] and the count of conversations with [unreadMessages].
 */
internal fun NavGraphBuilder.feedDestinations(open: (Any) -> Unit, topRequest: Flow<Unit>,
    bell: () -> NotificationBellSpec?, unreadMessages: () -> Long) {
    val routes = feedNavigation(open, open).copy(bell = bell, unreadMessages = unreadMessages, scrollToTop = topRequest)
    navigation<FeedStack>(startDestination = FeedRoute) {
        composable<FeedRoute> { FeedScreen(routes.printingCards()) }
    }
}
