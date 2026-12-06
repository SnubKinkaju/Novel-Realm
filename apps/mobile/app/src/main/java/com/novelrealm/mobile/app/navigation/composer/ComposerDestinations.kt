package com.novelrealm.mobile.app.navigation.composer

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.novelrealm.mobile.app.cardprinter.cardPrinting
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.navigation.EntryNavigator
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.feature.quote.forge.ForgeNavigation
import com.novelrealm.mobile.feature.quote.forge.ForgeRoute
import com.novelrealm.mobile.feature.quote.forge.ForgeScreen
import com.novelrealm.mobile.feature.socialfeed.composer.ComposerNavigation
import com.novelrealm.mobile.feature.socialfeed.composer.ComposerRoute
import com.novelrealm.mobile.feature.socialfeed.composer.ComposerScreen
import com.novelrealm.mobile.feature.socialfeed.post.PostRoute
import kotlinx.serialization.json.Json

/**
 * The composer of the Fil and La Forge, which lead to each other: La Forge's « Publier » opens the composer with the
 * card, and a tap on that card opens La Forge again, without its « Publier ». A post published from La Forge leads to
 * the Fil, through [showFeed], rather than back to La Forge.
 */
internal fun NavGraphBuilder.composerDestinations(controller: NavHostController, appearance: NrAppearance,
    showFeed: (EntryNavigator) -> Unit) {
    screen<ComposerRoute>(controller) { nav ->
        val printer = cardPrinting()
        val fromForge = nav.entry.toRoute<ComposerRoute>().quoteId != null

        ComposerScreen(ComposerNavigation(nav.back, { quoteId, passage ->
            nav.navigate(ForgeRoute(Json.encodeToString(CardPassage.serializer(), passage), quoteId,
                fromComposer = true))
        }, printer.print, if (fromForge) { { showFeed(nav) } } else nav.back))
    }

    screen<ForgeRoute>(controller) { nav ->
        val route = nav.entry.toRoute<ForgeRoute>()
        val compose = { quoteId: Long, passage: CardPassage -> nav.navigate(ComposerRoute.withCard(quoteId, passage)) }

        ForgeScreen(ForgeNavigation(nav.back, { nav.navigate(PostRoute(it)) },
            compose.takeUnless { route.fromComposer }), appearance = appearance)
    }
}
