package com.novelrealm.mobile.feature.novel.overview

import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.preference.checkbox.CheckboxChoice
import com.novelrealm.mobile.core.preference.library.LibraryPreferences.ChapterSwipe
import com.novelrealm.mobile.core.ui.category.CategoryOption
import com.novelrealm.mobile.core.ui.category.DuplicateNovelCard
import com.novelrealm.mobile.feature.novel.chapters.ChapterSwipes
import com.novelrealm.mobile.feature.novel.chapters.NovelChapterList
import com.novelrealm.mobile.feature.novel.header.NovelFiguresLine
import com.novelrealm.mobile.feature.novel.header.NovelSiteLine
import com.novelrealm.mobile.feature.novel.refresh.RefreshStatus

/**
 * The page of a novel: its row, null until the database answers; its site and the community's figures; its chapter
 * [list], [listLoaded] once the rows were read; the [selection], the site's fetches, the dialog and notices open, and
 * whether it was opened [fromSource], which opens its description expanded as Mihon's.
 */
@Immutable
data class NovelUiState(
    val novel: Novel? = null,
    val site: NovelSiteLine? = null,
    val figures: NovelFiguresLine? = null,
    val list: NovelChapterList = NovelChapterList.EMPTY,
    val listLoaded: Boolean = false,
    val swipes: ChapterSwipes = ChapterSwipes(ChapterSwipe.Disabled, ChapterSwipe.Disabled),
    val selection: Set<Long> = emptySet(),
    val refresh: RefreshStatus = RefreshStatus(),
    val dialog: NovelDialog? = null,
    val notices: List<NrNotice> = emptyList(),
    val fromSource: Boolean = false,
)

/** The dialog over the page, one at a time as in Mihon. */
@Immutable
sealed interface NovelDialog {
    data object ChapterSettings : NovelDialog
    data object FetchInterval : NovelDialog
    data object Cover : NovelDialog
    data class Categories(val choices: List<CheckboxChoice<CategoryOption>>) : NovelDialog
    data class Duplicates(val duplicates: List<DuplicateNovelCard>) : NovelDialog
}
