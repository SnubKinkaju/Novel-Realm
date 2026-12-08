package com.novelrealm.mobile.feature.profile.comments

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.previewmenu.NrPreviewEvents
import com.novelrealm.mobile.core.designsystem.previewmenu.NrPreviewMenu
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.feature.profile.content.OnlyYouNotice
import com.novelrealm.mobile.feature.profile.content.TabPlaceholder
import com.novelrealm.mobile.feature.profile.paging.ProfilePageFooter

/**
 * The comments of a profile, the newest first, each in its chapter. The owner deletes one from its long press. [list]
 * is hoisted so that the panel can bring it back to the top.
 */
@Composable
internal fun ProfileCommentsTab(state: ProfileCommentsUiState, onAction: (ProfileCommentsAction) -> Unit,
    contentPadding: PaddingValues, list: LazyListState = rememberLazyListState()) {
    val padding = PaddingValues(top = NrSpace.sm, bottom = NrSpace.hero + contentPadding.calculateBottomPadding())

    LazyColumn(Modifier.fillMaxSize(), list, padding) {
        if (state.onlyYou) {
            item(key = "only-you") { OnlyYouNotice({ onAction(ProfileCommentsAction.Customize) }) }
        }

        items(state.rows, key = { it.comment.rowKey }) { row -> CommentListItem(row, state, onAction) }

        if (state.page.empty) {
            item(key = "empty") { TabPlaceholder(Icons.Outlined.ChatBubbleOutline, "Aucun commentaire") }
        }

        // Unkeyed: a keyed footer would hold the scroll on itself when the first page arrives above it.
        item { ProfilePageFooter(state.page) { onAction(ProfileCommentsAction.Load(it)) } }
    }
}

@Composable
private fun CommentListItem(row: CommentRow, state: ProfileCommentsUiState, onAction: (ProfileCommentsAction) -> Unit) {
    val comment = row.comment
    val events = CommentEvents(
        onOpen = { onAction(ProfileCommentsAction.Open(comment)) },
        onNovel = { onAction(ProfileCommentsAction.OpenNovel(comment.novelId)) },
        onMember = { onAction(ProfileCommentsAction.OpenMember(it)) },
        onReveal = { onAction(ProfileCommentsAction.Reveal(comment)) },
    )

    if (state.owner) {
        OwnCommentItem(row, events) { onAction(ProfileCommentsAction.Delete(comment)) }
    } else {
        ProfileCommentItem(row, mine = false, events, Modifier.clickable(onClick = events.onOpen))
    }
}

/**
 * The owner's comment opens on a tap and offers its deletion on a long press, undone from the snackbar. A swipe would
 * fight the pager's own, which turns the tabs.
 */
@Composable
private fun OwnCommentItem(row: CommentRow, events: CommentEvents, delete: () -> Unit) {
    var menu by remember(row.comment.rowKey) { mutableStateOf(false) }
    val remove = NrMenuItemSpec("Supprimer", {
        menu = false
        delete()
    }, Icons.Outlined.Delete, destructive = true)

    NrPreviewMenu(NrMenuSpec(menu, listOf(remove), "Options du commentaire"),
        NrPreviewEvents(events.onOpen, { menu = true }, { menu = false })) {
        ProfileCommentItem(row, mine = true, events)
    }
}
