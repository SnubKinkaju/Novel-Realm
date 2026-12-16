package com.novelrealm.mobile.core.data.novelpage

import com.novelrealm.mobile.core.data.category.GetCategories
import com.novelrealm.mobile.core.data.category.SetNovelCategories
import com.novelrealm.mobile.core.data.chaptermark.SetReadStatus
import com.novelrealm.mobile.core.data.chaptermark.UpdateChapter
import com.novelrealm.mobile.core.data.chaptersync.InsertServerChapters
import com.novelrealm.mobile.core.data.chaptersync.SyncChaptersWithSource
import com.novelrealm.mobile.core.data.download.listing.ChapterDownloads
import com.novelrealm.mobile.core.data.library.favorite.ToggleFavorite
import com.novelrealm.mobile.core.data.novelchange.SetNovelChapterFlags
import com.novelrealm.mobile.core.data.novelchange.SetNovelDefaultChapterFlags
import com.novelrealm.mobile.core.data.novelchange.UpdateNovel
import com.novelrealm.mobile.core.data.novelchange.UpdateNovelFromRemote
import com.novelrealm.mobile.core.data.novelchange.UpdateNovelNotes
import com.novelrealm.mobile.core.data.source.registry.SourceRegistry
import com.novelrealm.mobile.core.database.write.NovelWriteLocks
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import retrofit2.Retrofit

/** The interactors of the novel screen and of the link lane, those the rest of the app shares. */
data class NovelInteractors(
    val toggleFavorite: ToggleFavorite,
    val setReadStatus: SetReadStatus,
    val updateChapter: UpdateChapter,
    val setNovelChapterFlags: SetNovelChapterFlags,
    val setNovelDefaultChapterFlags: SetNovelDefaultChapterFlags,
    val updateNovelNotes: UpdateNovelNotes,
    val updateNovel: UpdateNovel,
    val getCategories: GetCategories,
    val setNovelCategories: SetNovelCategories,
    val updateNovelFromRemote: UpdateNovelFromRemote,
    val syncChaptersWithSource: SyncChaptersWithSource,
    val insertServerChapters: InsertServerChapters,
)

/**
 * What the novel screen and the link lane reach beyond the database: the sources, whether a member is signed in, the
 * API, the locks the chapter writes share, the settings of the chapter lists, the scope of the writes that outlive a
 * screen, the sync a pull to refresh starts, and the downloads, made when first used.
 */
data class NovelRemote(
    val registry: SourceRegistry,
    val signedIn: StateFlow<Boolean>,
    val retrofit: Retrofit,
    val locks: NovelWriteLocks,
    val library: LibraryPreferences,
    val scope: CoroutineScope,
    val requestSync: () -> Unit,
    val downloads: () -> ChapterDownloads,
)
