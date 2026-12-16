package com.novelrealm.mobile.core.data.library.shelf

import com.novelrealm.mobile.core.data.category.GetCategories
import com.novelrealm.mobile.core.data.category.SetNovelCategories
import com.novelrealm.mobile.core.data.categoryedit.CreateCategoryWithName
import com.novelrealm.mobile.core.data.categoryedit.DeleteCategory
import com.novelrealm.mobile.core.data.categoryedit.RenameCategory
import com.novelrealm.mobile.core.data.categoryedit.ReorderCategory
import com.novelrealm.mobile.core.data.categoryedit.ResetCategoryFlags
import com.novelrealm.mobile.core.data.categoryedit.SetSortModeForCategory
import com.novelrealm.mobile.core.data.chaptermark.SetReadStatus
import com.novelrealm.mobile.core.data.cover.CoverCache
import com.novelrealm.mobile.core.data.download.listing.ChapterDownloads
import com.novelrealm.mobile.core.data.history.GetNextChapters
import com.novelrealm.mobile.core.data.library.favorite.GetLibraryNovel
import com.novelrealm.mobile.core.data.novelchange.UpdateNovel

/** What the library reads: its novels, its categories, and the chapter a cover's resume button opens. */
data class LibraryReads(
    val getLibraryNovel: GetLibraryNovel,
    val getCategories: GetCategories,
    val getNextChapters: GetNextChapters,
    /** The downloads of the novels: counted on their covers, deleted with a removal when the member asks. */
    val downloads: () -> ChapterDownloads,
)

/** What a selection of the library changes, and the order of a category, each through Mihon's interactor. */
data class LibraryEdits(
    val setNovelCategories: SetNovelCategories,
    val updateNovel: UpdateNovel,
    val setReadStatus: SetReadStatus,
    val setSortModeForCategory: SetSortModeForCategory,
    /** The covers kept of the novels, which a removal deletes as Mihon does. */
    val coverCache: CoverCache,
)

/** What the screen of the categories changes, and the order each category takes back from the library's. */
data class CategoryEdits(
    val createCategoryWithName: CreateCategoryWithName,
    val renameCategory: RenameCategory,
    val reorderCategory: ReorderCategory,
    val deleteCategory: DeleteCategory,
    val resetCategoryFlags: ResetCategoryFlags,
)
