package com.novelrealm.mobile.ui.detail.novel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.ui.detail.chapters.ChapterFastScroller
import com.novelrealm.mobile.ui.detail.chapters.ChapterListActions
import com.novelrealm.mobile.ui.detail.chapters.ChapterListHeader
import com.novelrealm.mobile.ui.detail.chapters.ChapterRow
import com.novelrealm.mobile.ui.detail.chapters.ChapterRowActions
import com.novelrealm.mobile.ui.detail.header.NovelActionRow
import com.novelrealm.mobile.ui.detail.header.NovelDescription
import com.novelrealm.mobile.ui.detail.header.NovelHeader
import com.novelrealm.mobile.ui.detail.header.ReadingStatusRow
import com.novelrealm.mobile.ui.detail.shelves.CategoryPickerActions
import com.novelrealm.mobile.ui.detail.shelves.CategoryPickerDialog

private const val START_LABEL = "Commencer"

private val ListBottomPadding = 120.dp

data class NovelDetailActions(
    val onOpenReviews: () -> Unit,
    val onOpenChapter: (chapterId: Long) -> Unit,
    val onSelectStatus: (status: String) -> Unit,
    val chapterList: ChapterListActions,
    val chapterRow: ChapterRowActions,
    val categoryPicker: CategoryPickerActions,
)

@Composable
fun NovelDetailContent(
    state: NovelDetailUiState,
    actions: NovelDetailActions,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var showLibraryDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        NovelPage(
            state = state,
            actions = actions,
            listState = listState,
            onOpenLibrary = { showLibraryDialog = true },
        )
        // The chapters are the only items keyed by a number, the blocks above them having text keys.
        ChapterFastScroller(listState = listState, isChapterKey = { key -> key is Long })

        // Hidden in selection mode, where it would cover the actions.
        val resume = state.resumeChapter
        if (resume != null && !state.selection.isActive) {
            ResumeButton(
                label = if (state.readCount > 0) "Reprendre ch. ${resume.chapterNumber}" else START_LABEL,
                onClick = { actions.onOpenChapter(resume.id) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(16.dp),
            )
        }
        if (showLibraryDialog) {
            LibraryDialog(state = state, actions = actions.categoryPicker, onClose = { showLibraryDialog = false })
        }
    }
}

@Composable
private fun NovelPage(
    state: NovelDetailUiState,
    actions: NovelDetailActions,
    listState: LazyListState,
    onOpenLibrary: () -> Unit,
) {
    val novel = state.novel ?: return

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = ListBottomPadding),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "header") { NovelHeader(novel = novel, chapterCount = state.chapters.size) }
        item(key = "actions") {
            NovelActionRow(
                summary = state.actionSummary,
                onOpenLibrary = onOpenLibrary,
                onOpenReviews = actions.onOpenReviews,
            )
        }
        item(key = "status") { ReadingStatusRow(current = state.libraryStatus, onSelect = actions.onSelectStatus) }
        item(key = "description") { NovelDescription(novel = novel) }
        item(key = "chapterHeader") {
            ChapterListHeader(count = state.chapters.size, ascending = state.ascending, actions = actions.chapterList)
        }
        items(items = state.orderedChapters, key = { it.id }) { chapter ->
            ChapterRow(row = state.rowOf(chapter), actions = actions.chapterRow)
        }
    }
}

@Composable
private fun ResumeButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
        text = { Text(label) },
        modifier = modifier,
    )
}

/** Confirming the shelves or leaving the library closes the dialog; creating a shelf keeps it open. */
@Composable
private fun LibraryDialog(state: NovelDetailUiState, actions: CategoryPickerActions, onClose: () -> Unit) {
    CategoryPickerDialog(
        picker = state.categoryPicker,
        actions = actions.copy(
            onConfirm = { selectedIds ->
                actions.onConfirm(selectedIds)
                onClose()
            },
            onRemoveFromLibrary = {
                actions.onRemoveFromLibrary()
                onClose()
            },
        ),
        onDismiss = onClose,
    )
}
