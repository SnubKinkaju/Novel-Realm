// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.bars

import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.appbar.SelectionScopeActions
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbarOptions
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarTitle
import com.novelrealm.mobile.core.designsystem.appbar.pageChromeColor
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbar
import com.novelrealm.mobile.core.designsystem.appbar.SelectionAppBar
import com.novelrealm.mobile.core.ui.novel.ReadingStatus
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.detail.NovelDetailUiState
import com.novelrealm.mobile.feature.novel.library.NovelLibraryAction
import com.novelrealm.mobile.feature.novel.library.NovelLibraryUiState
import com.novelrealm.mobile.feature.novel.page.usesTwoNovelPanes
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NovelTopBar(page: NovelDetailUiState, library: NovelLibraryUiState, list: LazyListState,
    onAction: (NovelDetailAction) -> Unit) {
    if (page.selection.isActive) {
        val cancel = { onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.Clear)) }
        SelectionAppBar(page.selection.count, cancel) {
            SelectionScopeActions({ onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.SelectAll)) },
                onInvert = { onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.Invert)) })
        }

        return
    }

    if (page.searchOpen) {
        SearchToolbar(page.filter.query, { query ->
                onAction(NovelDetailAction.ChangeFilter(page.filter.copy(query = query.orEmpty())))
            }, options = SearchToolbarOptions(placeholderText = stringResource(R.string.novel_chapter_search_hint),
                onClickCloseSearch = {
                onAction(NovelDetailAction.ShowSearch(false)) }))
        return
    }

    val wide = usesTwoNovelPanes()
    val first by remember(list, wide) { derivedStateOf { !wide && list.firstVisibleItemIndex == 0 } }
    val scrolled by remember(list) { derivedStateOf { list.firstVisibleItemScrollOffset > 0 } }
    // The fades are read while drawing, so that their frames redraw the bar without composing it again.
    val titleAlpha = animateFloatAsState(if (first) 0f else 1f, label = "title")
    val surfaceAlpha = animateFloatAsState(if (!first || scrolled) 1f else 0f, label = "bar")
    val chrome = pageChromeColor()
    val filterColor = if (page.filter.isActive) MaterialTheme.colorScheme.primary else LocalContentColor.current

    AppBar(titleContent = { AppBarTitle(page.novel?.title, Modifier.graphicsLayer { alpha = titleAlpha.value }) },
        Modifier.drawBehind { drawRect(chrome.copy(alpha = surfaceAlpha.value)) }, AppBarOptions(
        navigateUp = { onAction(NovelDetailAction.Back) }, backgroundColor = Color.Transparent, actions = {
            DownloadMenu { onAction(NovelDetailAction.Download(it)) }
            IconButton({ onAction(NovelDetailAction.ShowFilters(true)) }) {
                Icon(Icons.Outlined.FilterList, stringResource(R.string.common_filter_label), tint = filterColor)
            }

            NovelOverflow(page, library, onAction)
        }))
}

@Composable
private fun NovelOverflow(page: NovelDetailUiState, library: NovelLibraryUiState,
    onAction: (NovelDetailAction) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val book = page.novel ?: return
    Box {
        IconButton({ open = true }) { Icon(Icons.Outlined.MoreVert,
            stringResource(R.string.common_more_options_description)) }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.novel_refresh_label)) },
                onClick = { open = false; onAction(NovelDetailAction.Refresh) })

            if (library.inLibrary) {
                DropdownMenuItem(text = { Text(stringResource(R.string.novel_manage_shelves_label)) }, onClick = {
                    open = false; onAction(NovelDetailAction.Library(NovelLibraryAction.Manage))
                })

                DropdownMenuItem(text = { Text(stringResource(R.string.novel_reading_status_label)) },
                    onClick = { open = false; status = true })
            }

            DropdownMenuItem(text = { Text(stringResource(R.string.common_send_in_message)) }, onClick = {
                open = false; onAction(NovelDetailAction.SendTo)
            })

            DropdownMenuItem(text = { Text(stringResource(R.string.common_share)) }, onClick = {
                open = false

                val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, book.title)
                    .putExtra(Intent.EXTRA_TEXT, listOf(book.title, book.author, book.description)
                        .filter(String::isNotBlank).joinToString("\n\n"))
                context.startActivity(Intent.createChooser(share, null))
            })

            DropdownMenuItem(text = { Text(stringResource(R.string.novel_search_chapter_label)) }, onClick = {
                open = false; onAction(NovelDetailAction.ShowSearch(true))
            })
        }

        DropdownMenu(status, { status = false }) {
            ReadingStatus.entries.forEach { value ->
                DropdownMenuItem(text = { Text(stringResource(value.label)) },
                    leadingIcon = { Icon(value.icon, null) },
                    trailingIcon = { if (library.status == value.id) Icon(Icons.Outlined.Check,
                        stringResource(R.string.common_selected_state)) },
                    onClick = { status = false; onAction(NovelDetailAction.Library(NovelLibraryAction
                        .SelectStatus(value.id))) })
            }
        }
    }
}
