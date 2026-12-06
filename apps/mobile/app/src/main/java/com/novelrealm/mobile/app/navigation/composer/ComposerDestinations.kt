package com.novelrealm.mobile.app.navigation.composer

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.novelrealm.mobile.app.cardprinter.cardPrinting
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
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
    showFeed: () -> Unit) {
    val back: () -> Unit = { controller.popBackStack() }
    val compose = { quoteId: Long, passage: CardPassage ->
        controller.navigate(ComposerRoute.withCard(quoteId, passage))
    }

    composable<ComposerRoute> { entry ->
        val printer = cardPrinting()
        val fromForge = entry.toRoute<ComposerRoute>().quoteId != null

        ComposerScreen(ComposerNavigation(back, { quoteId, passage ->
            controller.navigate(ForgeRoute(Json.encodeToString(CardPassage.serializer(), passage), quoteId,
                fromComposer = true))
        }, printer.print, if (fromForge) showFeed else back))
    }

    composable<ForgeRoute> { entry ->
        val route = entry.toRoute<ForgeRoute>()

        ForgeScreen(ForgeNavigation(back, { controller.navigate(PostRoute(it)) },
            compose.takeUnless { route.fromComposer }), appearance = appearance)
    }
}
