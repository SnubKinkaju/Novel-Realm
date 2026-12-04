package com.novelrealm.mobile.feature.library.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabPosition
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.novelrealm.client.model.CategoryDetailResponse
import com.novelrealm.client.model.LibraryEntryResponse
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.mobile.core.ui.novel.ReadingStatus
import com.novelrealm.mobile.feature.library.shelf.LibraryDialog
import kotlinx.coroutines.launch

private const val ALL_TAB_LABEL = "Tous"
private const val DIVIDER_ALPHA = 0.45f
private const val SELECTED_COUNT_ALPHA = 0.16f

private val IndicatorInset = 10.dp
private val IndicatorHeight = 3.dp

/** A page of the library: every followed novel, or a shelf of the user, which alone can be renamed and deleted. */
internal data class LibraryTab(
    val label: String,
    val novels: List<NovelResponse>,
    val shelf: CategoryDetailResponse? = null,
)

/**
 * "Tous" then the shelves of the user, and nothing else, so that each tab is something the user made and may delete.
 * The reading status is a filter across every page rather than a page of its own: it shows, for instance, the novels
 * being read on a given shelf. A key repeated in a lazy grid crashes it, hence the `distinctBy`.
 */
internal fun libraryTabs(
    entries: List<LibraryEntryResponse>,
    shelves: List<CategoryDetailResponse>,
    statusFilter: String?,
): List<LibraryTab> {
    val statusByNovel = entries.associate { it.novel.id to it.status.value }

    fun List<NovelResponse>.filtered(): List<NovelResponse> =
        if (statusFilter == null) this else filter { statusByNovel[it.id] == statusFilter }

    val all = LibraryTab(ALL_TAB_LABEL, entries.map { it.novel }.distinctBy { it.id }.filtered())
    val shelfTabs = shelves.map { shelf ->
        LibraryTab(label = shelf.name, novels = shelf.novels.distinctBy { it.id }.filtered(), shelf = shelf)
    }

    return listOf(all) + shelfTabs
}

/**
 * The filter comes first: such a page is filtered, not empty, and inviting someone who has novels to add some would
 * mislead.
 */
internal fun emptyTabMessage(tab: LibraryTab, libraryEmpty: Boolean, statusFilter: String?): String {
    val status = ReadingStatus.fromId(statusFilter)

    return when {
        status != null ->
            "Aucun roman en « ${status.label} » ici.\nAppuie longuement sur une couverture pour changer son statut."
        tab.shelf != null -> "Cette étagère est vide.\nAppuie longuement sur une couverture pour y ranger un roman."
        libraryEmpty -> "Ta bibliothèque est vide.\nAjoute des romans depuis l'onglet Explorer !"
        else -> "Aucun roman ici pour le moment."
    }
}

@Composable
internal fun LibraryTabBar(
    tabs: List<LibraryTab>,
    pagerState: PagerState,
    onOpenDialog: (LibraryDialog) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A shelf just deleted can leave the current page past the end of the list for one recomposition.
    val selectedPage = pagerState.currentPage.coerceIn(0, tabs.lastIndex)
    val scope = rememberCoroutineScope()

    Column(modifier = modifier) {
        ScrollableTabRow(
            selectedTabIndex = selectedPage,
            edgePadding = 16.dp,
            containerColor = Color.Transparent,
            divider = {},
            indicator = { tabPositions -> GlidingTabIndicator(tabPositions = tabPositions, pagerState = pagerState) },
        ) {
            tabs.forEachIndexed { index, tab ->
                Tab(
                    selected = index == selectedPage,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    selectedContentColor = MaterialTheme.colorScheme.onSurface,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    text = { TabLabel(label = tab.label, count = tab.novels.size, selected = index == selectedPage) },
                )
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = DIVIDER_ALPHA),
        )

        tabs[selectedPage].shelf?.let { shelf -> ShelfBar(shelf = shelf, onOpenDialog = onOpenDialog) }
    }
}

/**
 * The underline follows the finger: its left edge and width are interpolated between the current tab and the next one
 * by the scroll fraction of the pager, where the Material indicator jumps at the end of the gesture.
 */
@Composable
private fun GlidingTabIndicator(tabPositions: List<TabPosition>, pagerState: PagerState) {
    if (tabPositions.isEmpty()) return

    val position = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
        .coerceIn(0f, tabPositions.lastIndex.toFloat())
    val fromIndex = position.toInt().coerceIn(0, tabPositions.lastIndex)
    val toIndex = (fromIndex + 1).coerceAtMost(tabPositions.lastIndex)
    val fraction = position - fromIndex
    val left = lerp(tabPositions[fromIndex].left, tabPositions[toIndex].left, fraction)
    val width = lerp(tabPositions[fromIndex].width, tabPositions[toIndex].width, fraction)

    // The tab row gives the indicator a slot as large as the whole row: without the outer box aligned at the bottom
    // start, the line stretches into a block. It is what `Modifier.tabIndicatorOffset` does, without the interpolation.
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
        Box(
            modifier = Modifier
                .offset(x = left + IndicatorInset)
                .width((width - IndicatorInset * 2).coerceAtLeast(0.dp))
                .height(IndicatorHeight)
                .clip(RoundedCornerShape(topStart = IndicatorHeight, topEnd = IndicatorHeight))
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun TabLabel(label: String, count: Int, selected: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )

        if (count > 0) {
            Spacer(Modifier.width(6.dp))
            TabCount(count = count, selected = selected)
        }
    }
}

/** The count of the selected tab takes the accent: the selection then reads on two signals, line and count. */
@Composable
private fun TabCount(count: Int, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (selected) colors.primary.copy(alpha = SELECTED_COUNT_ALPHA) else colors.surfaceVariant,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ShelfBar(shelf: CategoryDetailResponse, onOpenDialog: (LibraryDialog) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp),
    ) {
        Text(
            text = "Étagère « ${shelf.name} »",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )

        IconButton(onClick = { onOpenDialog(LibraryDialog.RenameShelf(shelf)) }) {
            Icon(
                Icons.Filled.DriveFileRenameOutline,
                contentDescription = "Renommer l'étagère",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(onClick = { onOpenDialog(LibraryDialog.DeleteShelf(shelf)) }) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = "Supprimer l'étagère",
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}
