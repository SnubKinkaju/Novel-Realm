package com.novelrealm.mobile.app.notice

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.shell.ShellRoute
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.ui.backstack.RouteStack

/** Material's navigation bar, which a snackbar of the root clears over the tabs. */
private val TabBarHeight = NrLayout.tabBarHeight

/** Where a snackbar of the root sits: at the bottom, above the bar of the tabs when they show. */
internal fun BoxScope.rootNoticePlace(stack: RouteStack): Modifier = Modifier.align(Alignment.BottomCenter)
    .navigationBarsPadding().padding(bottom = if (stack.top is ShellRoute) TabBarHeight else NrSpace.none)

/** The notice a screen leaves behind as it closes, kept across a rotation until it showed. */
@Composable
internal fun rememberRootNotice(): MutableState<String?> = rememberSaveable { mutableStateOf(null) }

/** Opening a community book can fail after the previous screen has closed. */
@Composable
internal fun BoxScope.RootNoticeLayer(notice: String?, stack: RouteStack, onDismiss: () -> Unit) {
    NrSnackbarHost(NrNoticeQueue(listOfNotNull(notice?.let { NrNotice("root/$it", it) })) { _, _ -> onDismiss() },
        rootNoticePlace(stack))
}
