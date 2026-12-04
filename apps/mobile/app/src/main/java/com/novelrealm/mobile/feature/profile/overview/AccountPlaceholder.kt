package com.novelrealm.mobile.feature.profile.overview

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen

/**
 * What both profile screens show until the account is known: a spinner while it loads, and why it failed with a
 * retry once [error] says so.
 */
@Composable
internal fun AccountPlaceholder(error: String?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (error == null) {
        LoadingScreen(modifier = modifier)
    } else {
        EmptyScreen(message = error, modifier = modifier, actionLabel = "Réessayer", onAction = onRetry)
    }
}
