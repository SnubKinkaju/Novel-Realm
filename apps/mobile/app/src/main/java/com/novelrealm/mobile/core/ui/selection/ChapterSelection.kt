package com.novelrealm.mobile.core.ui.selection

internal data class SelectedChapter(
    val id: Long,
    val bookmark: Boolean,
    val read: Boolean,
    val started: Boolean,
    val downloaded: Boolean,
    val failed: Boolean,
)

/** A mixed selection adds missing bookmarks. A started chapter can be reset even before it is read through. */
internal class ChapterSelection(selected: List<SelectedChapter>) {
    val ids = selected.map { it.id }
    val unbookmarked = selected.filterNot { it.bookmark }.map { it.id }
    val canMarkRead = selected.any { !it.read }
    val canMarkUnread = selected.any { it.read || it.started }
    val downloaded = selected.filter { it.downloaded }.map { it.id }
    val missing = selected.filterNot { it.downloaded }.map { it.id }
    val retry = selected.any { it.failed }
}

/** A missing source disables downloading. Deletion remains available for local files. */
internal class ChapterCommands(
    val onBookmark: (Boolean) -> Unit,
    val onMarkRead: (Boolean) -> Unit,
    val onDownload: (() -> Unit)?,
    val onDelete: (List<Long>) -> Unit,
    val onMarkPreviousRead: (() -> Unit)? = null,
)
