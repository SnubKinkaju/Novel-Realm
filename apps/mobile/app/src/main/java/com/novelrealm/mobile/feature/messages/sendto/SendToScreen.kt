package com.novelrealm.mobile.feature.messages.sendto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.sendto.SendItem
import com.novelrealm.mobile.feature.messages.conversation.ConversationRoute
import com.novelrealm.mobile.feature.messages.mailbox.MailboxRoute

/**
 * « Envoyer en message » from where the item is: the sheet while [item] is set, then « Envoyé » with « Voir », which
 * opens the conversation of the one person, or the messages for several. The root draws it over every screen, so
 * the snackbar stays after the sheet closed; [modifier] places that snackbar.
 */
@Composable
internal fun SendToScreen(item: SendItem?, navigation: SendToNavigation, modifier: Modifier = Modifier,
    viewModel: SendToViewModel = viewModel(factory = SendToViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(navigation.onClose)
    val receipt = state.receipt

    SideEffect(item) { item?.let { viewModel.onAction(SendToAction.Open(it)) } }
    SideEffect(receipt) { if (receipt != null) close() }

    if (item != null && state.item == item && receipt == null) {
        SendToSheet(state, viewModel::onAction, navigation.onClose)
    }

    val notices = listOfNotNull(receipt?.let {
        NrNotice(it.id, it.message, UiText.Resource(com.novelrealm.mobile.R.string.messages_send_view))
    })

    NrSnackbarHost(NrNoticeQueue(notices) { _, result ->
        if (result == NrNoticeResult.Performed && receipt != null) navigation.onOpen(receipt.route())

        viewModel.onAction(SendToAction.Acknowledge)
    }, modifier)
}

private fun SendReceipt.route(): Any = conversationId?.let { ConversationRoute(conversationId = it) } ?: MailboxRoute()

/** [onClose] lets the item go once sent or dismissed; [onOpen] opens the route that « Voir » asks for. */
data class SendToNavigation(val onClose: () -> Unit, val onOpen: (route: Any) -> Unit)
