package com.novelrealm.mobile.app.sendto

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.novelrealm.mobile.app.shell.ShellRoute
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.ui.navigation.EntryNavigator
import com.novelrealm.mobile.core.ui.sendto.SendItem
import com.novelrealm.mobile.feature.messages.sendto.SendToNavigation
import com.novelrealm.mobile.feature.messages.sendto.SendToScreen
import com.novelrealm.mobile.feature.profile.content.ProfileContentNavigation
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Material's navigation bar, which the snackbar of the sheet clears over the tabs. */
private val TabBarHeight = 80.dp

private val SendingSaver = Saver<SendItem?, String>(
    save = { item -> item?.let { Json.encodeToString<SendItem>(it) } },
    restore = { Json.decodeFromString<SendItem>(it) },
)

/** The item a screen asked to send, kept while the sheet is up, across a rotation too. */
@Composable
internal fun rememberSending(): MutableState<SendItem?> =
    rememberSaveable(stateSaver = SendingSaver) { mutableStateOf(null) }

/**
 * A tab of a profile and a post of the Fil ask for the « Envoyer » sheet as they ask for a route; every other target is
 * a route.
 */
internal fun EntryNavigator.openOrSend(target: Any, send: (SendItem) -> Unit) = when (target) {
    is ProfileContentNavigation.SendTo -> send(SendItem.Share(target.card))
    is SendItem -> send(target)
    else -> navigate(target)
}

/**
 * « Envoyer en message » over every route, so that its snackbar stays once the sheet closed and the screen that asked
 * for it changed; over the tabs, the snackbar rises above their bar.
 */
@Composable
internal fun BoxScope.SendToLayer(item: SendItem?, navController: NavHostController, onClose: () -> Unit) {
    val entry by navController.currentBackStackEntryAsState()
    val tabs = entry?.destination?.hasRoute<ShellRoute>() == true
    val place = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
        .padding(bottom = if (tabs) TabBarHeight else NrSpace.none)

    SendToScreen(item, SendToNavigation(onClose) { route ->
        entry?.let { EntryNavigator(navController, it).navigate(route) }
    }, place)
}
