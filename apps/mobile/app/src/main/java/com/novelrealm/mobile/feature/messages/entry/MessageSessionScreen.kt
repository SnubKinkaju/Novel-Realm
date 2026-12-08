package com.novelrealm.mobile.feature.messages.entry

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel

/** The session of the activity, which the screens of the messages share. */
@Composable
internal fun messageSession(): MessageSessionViewModel {
    val activity = LocalActivity.current

    return if (activity is ComponentActivity) viewModel(activity, factory = MessageSessionViewModel.Factory)
    else viewModel(factory = MessageSessionViewModel.Factory)
}

@Composable
internal fun MessageSessionScreen(viewModel: MessageSessionViewModel = messageSession()) {
    LifecycleResumeEffect(viewModel) {
        viewModel.onAction(MessageSessionAction.Start)
        onPauseOrDispose { viewModel.onAction(MessageSessionAction.Stop) }
    }
}
