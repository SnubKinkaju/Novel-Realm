package com.novelrealm.mobile.app.navigation.reader

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.feature.profile.visit.PublicProfileRoute
import com.novelrealm.mobile.feature.quote.forge.ForgeRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderNavigation
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderScreen
import com.novelrealm.mobile.feature.webview.page.WebViewRoute

/**
 * The reader, on a chapter of the phone's database: what its community opens, a member or the forge of a card, and
 * the page of the chapter on its site. [sendTo] opens the sheet of a message over it.
 */
internal fun EntryProviderScope<NavKey>.readerDestinations(
    stack: RouteStack,
    appearance: () -> NrAppearance,
    sendTo: (MessageShareResponse) -> Unit,
) {
    screen<ReaderRoute>(stack) { nav ->
        ReaderScreen(
            appearance = appearance(),
            navigation = ReaderNavigation(
                onBack = nav.back,
                onOpenUser = { nav.navigate(PublicProfileRoute(it)) },
                onCreateCard = { nav.navigate(ForgeRoute.from(it)) },
                onSendTo = sendTo,
                onOpenWebView = { nav.navigate(WebViewRoute(it)) },
            ),
        )
    }
}
