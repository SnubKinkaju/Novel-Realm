package com.novelrealm.mobile.core.data.library.display

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.novelrealm.client.model.LibraryBrowseSort
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria

private const val FILE_NAME = "library-display"
private const val KEY_LIST = "list"
private const val KEY_DENSE = "dense"
private const val KEY_UNREAD_BADGE = "unread-badge"
private const val KEY_TAB_COUNTS = "tab-counts"
private const val KEY_COVER_PLAY = "resume-row"
private const val KEY_DOWNLOAD_BADGE = "download-badge"
private const val KEY_PER_CATEGORY_SORT = "per-category-sort"
private const val GLOBAL_SORT = "global"
private val categorySortKey = Regex("(sort|descending|seed|reverse)-\\d+")

internal const val MAX_LIBRARY_COLUMNS = 10

enum class LibraryLayout(@param:StringRes private val displayName: Int) {
    COMPACT(R.string.ui_library_layout_compact_label),
    COMFORTABLE(R.string.ui_library_layout_spacious_label),
    COVER_ONLY(R.string.ui_library_layout_covers_label),
    LIST(R.string.ui_library_layout_list_label);

    companion object {
        internal val labels = entries.associateWith { it.displayName }
        val GRID = COMFORTABLE
        val DENSE = COMPACT
    }
}

data class LibraryDisplay(
    val layout: LibraryLayout = LibraryLayout.COMPACT,
    val unreadBadge: Boolean = true,
    val downloadBadge: Boolean = false,
    val tabCounts: Boolean = false,
    val coverPlay: Boolean = false,
    val categoryTabs: Boolean = true,
    val portraitColumns: Int = 0,
    val landscapeColumns: Int = 0,
)

class LibraryDisplayStore internal constructor(private val storage: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    fun read(): LibraryDisplay {
        val defaults = LibraryDisplay()

        return LibraryDisplay(
            layout = LibraryLayout.entries.firstOrNull { it.name == storage.getString("layout", null) } ?: when {
                storage.getBoolean(KEY_LIST, false) -> LibraryLayout.LIST
                storage.getBoolean(KEY_DENSE, false) -> LibraryLayout.COMPACT
                storage.contains(KEY_DENSE) -> LibraryLayout.COMFORTABLE
                else -> defaults.layout
            },
            categoryTabs = storage.getBoolean("category-tabs", defaults.categoryTabs),
            portraitColumns = storage.getInt("portrait-columns", 0).coerceIn(0, MAX_LIBRARY_COLUMNS),
            landscapeColumns = storage.getInt("landscape-columns", 0).coerceIn(0, MAX_LIBRARY_COLUMNS),
            unreadBadge = storage.getBoolean(KEY_UNREAD_BADGE, defaults.unreadBadge),
            downloadBadge = storage.getBoolean(KEY_DOWNLOAD_BADGE, defaults.downloadBadge),
            tabCounts = storage.getBoolean(KEY_TAB_COUNTS, defaults.tabCounts),
            coverPlay = storage.getBoolean(KEY_COVER_PLAY, defaults.coverPlay),
        )
    }

    internal fun lastCriteria(): LibraryCriteria {
        val scope = ShelfScopeType.entries.firstOrNull { it.name == storage.getString("scope",
            null) } ?: ShelfScopeType.ALL
        val id = storage.getLong("category-id", 0L).takeIf { scope == ShelfScopeType.CATEGORY && it > 0 }
        val status = ReadingStatus.entries.firstOrNull { it.name == storage.getString("reading-status", null) }

        return sortFor(LibraryCriteria(scope = scope, categoryId = id, status = status,
            unread = storage.getBoolean("unread", false),
            excludeUnread = storage.getBoolean("exclude-unread", false)))
    }

    /**
     * Mihon's « Rendre les réglages de tri propres à chaque catégorie ». Off, the one sort serves every category and
     * drops their own, so that turned on, each category starts from it.
     */
    var perCategorySort: Boolean
        get() = storage.getBoolean(KEY_PER_CATEGORY_SORT, false)
        set(value) = storage.edit { putBoolean(KEY_PER_CATEGORY_SORT, value) }

    internal fun sortFor(criteria: LibraryCriteria): LibraryCriteria {
        val key = sortKey(criteria).takeIf { storage.contains("sort-$it") } ?: GLOBAL_SORT
        val sort = LibraryBrowseSort.entries.firstOrNull { it.name == storage.getString("sort-$key", null) }

        return criteria.copy(sort = sort ?: LibraryBrowseSort.TITLE,
            descending = storage.getBoolean("descending-$key", false), seed = storage.getInt("seed-$key", 0))
    }

    internal fun rememberCriteria(criteria: LibraryCriteria) {
        val key = sortKey(criteria)

        storage.edit {
            putString("scope", criteria.scope.name)
            putLong("category-id", criteria.categoryId ?: 0L)
            putString("reading-status", criteria.status?.name)
            putBoolean("unread", criteria.unread)
            putBoolean("exclude-unread", criteria.excludeUnread)
            putString("sort-$key", criteria.sort.name)
            putBoolean("descending-$key", criteria.descending)
            putInt("seed-$key", criteria.seed)

            if (key == GLOBAL_SORT) storage.all.keys.filter { categorySortKey.matches(it) }.forEach { remove(it) }
        }
    }

    private fun sortKey(criteria: LibraryCriteria) =
        if (perCategorySort) (criteria.categoryId ?: 0L).toString() else GLOBAL_SORT

    fun write(display: LibraryDisplay) {
        storage.edit {
            putString("layout", display.layout.name)
            putBoolean("category-tabs", display.categoryTabs)
            putInt("portrait-columns", display.portraitColumns)
            putInt("landscape-columns", display.landscapeColumns)
            putBoolean(KEY_LIST, display.layout == LibraryLayout.LIST)
            putBoolean(KEY_DENSE, display.layout == LibraryLayout.DENSE)
            putBoolean(KEY_UNREAD_BADGE, display.unreadBadge)
            putBoolean(KEY_DOWNLOAD_BADGE, display.downloadBadge)
            putBoolean(KEY_TAB_COUNTS, display.tabCounts)
            putBoolean(KEY_COVER_PLAY, display.coverPlay)
        }
    }
}
