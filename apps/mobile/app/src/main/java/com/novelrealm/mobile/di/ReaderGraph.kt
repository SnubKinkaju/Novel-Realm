package com.novelrealm.mobile.di

import android.content.Context
import androidx.annotation.MainThread
import androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.anchor.AnchorRepository
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapteractivity.ChapterActivityRepository
import com.novelrealm.mobile.core.data.chaptercache.ChapterCache
import com.novelrealm.mobile.core.data.chaptercache.ChapterTextLoader
import com.novelrealm.mobile.core.data.chaptercache.DownloadedTexts
import com.novelrealm.mobile.core.data.chaptertext.ChapterPreparation
import com.novelrealm.mobile.core.data.chaptertext.ProgressPreferences
import com.novelrealm.mobile.core.data.chaptertext.ProgressWrites
import com.novelrealm.mobile.core.data.chaptertext.ReaderDownloads
import com.novelrealm.mobile.core.data.chaptertext.ReaderProgressRepository
import com.novelrealm.mobile.core.data.chaptertext.ReaderRepository
import com.novelrealm.mobile.core.data.chaptertext.ReaderSources
import com.novelrealm.mobile.core.data.discussion.DiscussionComposerStore
import com.novelrealm.mobile.core.data.download.manager.ReaderDownloads as DownloadsOfReader
import com.novelrealm.mobile.core.data.discussion.GifFavoritesRepository
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.preference.reader.ReaderPreferences
import com.novelrealm.mobile.core.ui.readertext.ReaderTextWarmup
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * The reader's pieces, each made when first used: the texts read from the downloads, the cache or the sites, the
 * repositories of what it reads and writes, and what other readers left on its chapter. The downloads are read where
 * the downloader writes them, shared by every profile.
 */
class ReaderGraph(private val container: AppContainer, context: Context, chapterCache: ChapterCache) {

    private val appContext = context.applicationContext

    private val texts by lazy {
        val registry = container.sourceRegistry

        ChapterTextLoader(DownloadedTexts(File(container.folders.files, "downloads")), chapterCache,
            { registry.get(it.sourceId) ?: registry.sourceOfSite(it.chapter.familyKey) }, Dispatchers.IO)
    }

    private val preparation by lazy {
        ReaderChapterPreparation({ container.passageRepository }, { container.anchorRepository },
            ReaderTextWarmup(appContext, Dispatchers.Default), container.readerPreferences)
    }

    val readerRepository by lazy {
        val database = container.database

        val pages = container.novelPages

        ReaderRepository(ReaderSources(database.handler, database.chapterRepository, database.novelRepository, texts,
            preparation), requestLinkWork = { pages.wakeLinkLane() })
    }

    private val progress = lazy {
        val interactors = container.interactors
        val writes = ProgressWrites(container.database.positionRepository, interactors.finishChapter,
            interactors.updateChapter, interactors.upsertHistory, container.database.chapterListRepository)
        val preferences = ProgressPreferences(container.basePreferences, container.libraryPreferences,
            container.downloadPreferences)

        ReaderProgressRepository(container.sync.writes, writes, preferences,
            ManagedDownloads(container.downloads.reader))
    }

    val progressRepository by progress

    val chapterActivityRepository by lazy {
        ChapterActivityRepository(container.passageRepository, container.anchorRepository)
    }
}

/** The downloads the reader drives, through the downloads' own reader rules, which choose the chapters as Mihon's. */
private class ManagedDownloads(private val reader: DownloadsOfReader) : ReaderDownloads {
    override suspend fun downloadAhead(novel: Novel, current: Chapter, next: Chapter) =
        reader.downloadAhead(novel, current, next)

    override suspend fun cancelQueued(chapterId: Long): Boolean = reader.cancelQueued(chapterId) != null

    override suspend fun queueFirst(chapterId: Long) = reader.queueFirst(chapterId)

    override suspend fun deleteAfterRead(novel: Novel, chapters: List<Chapter>, finished: Chapter) =
        reader.deleteAfterRead(novel, chapters, finished)

    override suspend fun deletePending() = reader.deletePending()
}

/**
 * How the app makes a chapter ready to open: its marks fetched into the memory the reader draws them from, its words
 * shaped with the reader's type as the preferences hold it at that moment, its paragraphs hashed into the memory the
 * marks are placed from. The passages and anchors are built on first use, as the reader builds them while its chapter
 * loads.
 */
internal class ReaderChapterPreparation(
    private val passages: () -> PassageRepository,
    private val anchors: () -> AnchorRepository,
    private val text: ReaderTextWarmup,
    private val preferences: ReaderPreferences,
) : ChapterPreparation {

    override fun shapeText(chapterId: Long, content: String, block: Int) {
        text.warm(chapterId, content, preferences.settings().type, block)
    }

    override suspend fun fetchMarks(serverChapterId: Long) {
        passages().activities.prefetch(serverChapterId)
    }

    override suspend fun hashText(serverChapterId: Long, content: String) {
        anchors().anchorsOf(serverChapterId, content)
    }
}

internal class ReaderDiscussions(private val users: UserRepository, private val gifs: GifRepository,
    private val scope: CoroutineScope, private val gifFavorites: GifFavoritesRepository) {
    private class Reader(val composer: DiscussionComposerStore, var panels: Int = 0)

    private val readers = mutableMapOf<ViewModelStore, Reader>()

    /** Rotation retains the entry. Popping it clears every panel and releases the shared lookup. */
    @MainThread
    fun <T : ViewModel> create(extras: CreationExtras, factory: (DiscussionComposerStore) -> T): T {
        val owner = checkNotNull(extras[VIEW_MODEL_STORE_OWNER_KEY]).viewModelStore
        val reader = readers.getOrPut(owner) { Reader(DiscussionComposerStore(users, gifs, scope, gifFavorites)) }
        val model = factory(reader.composer)
        reader.panels++
        model.addCloseable {
            reader.panels--

            if (reader.panels == 0) readers.remove(owner)?.composer?.close()
        }

        return model
    }
}
