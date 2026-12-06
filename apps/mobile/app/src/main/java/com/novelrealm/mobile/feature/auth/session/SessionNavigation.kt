package com.novelrealm.mobile.feature.auth.session

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue

private const val NAVIGATION = "signed-in-navigation"

/** An authentication challenge can return to the same account, so retain its navigation stack during the challenge. */
@Composable
internal fun SessionNavigation(
    signedIn: Boolean,
    accountId: Long?,
    signedOut: @Composable () -> Unit,
    content: @Composable (discardNavigation: () -> Unit) -> Unit,
) {
    var lastAccount by rememberSaveable { mutableStateOf(accountId) }
    val owner = if (signedIn) accountId else lastAccount
    val navigation = key(owner) { rememberSaveableStateHolder() }

    SideEffect { lastAccount = owner }

    if (signedIn) {
        navigation.SaveableStateProvider(NAVIGATION) { content { navigation.removeState(NAVIGATION) } }
    } else {
        signedOut()
    }
}
