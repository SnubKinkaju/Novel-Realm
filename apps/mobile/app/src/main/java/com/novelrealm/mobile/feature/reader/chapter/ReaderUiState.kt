package com.novelrealm.mobile.feature.reader.chapter

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import kotlin.math.abs

const val FINISHED_PERCENT = 97
const val NO_SAVED_PERCENT = -1

/** The resume position is written again only once the reader has moved at least this many points. */
private const val POSITION_SAVE_STEP = 3

data class ReaderUiState(
    /** What the reader was opened for, which applies to the chapter it names only. */
    val route: ReaderRoute = ReaderRoute(novelId = 0L, chapterId = 0L),
    val isLoading: Boolean = true,
    val error: String? = null,
    val chapter: ChapterDetailResponse? = null,
    val chapters: List<ChapterResponse> = emptyList(),
    /** The resume position to restore, as a percentage; 0 once the chapter is read. */
    val initialPercent: Int = 0,
    val isFavorite: Boolean = false,
    val isRead: Boolean = false,
    val previousChapter: ChapterResponse? = null,
    val nextChapter: ChapterResponse? = null,
    val preferences: ReaderPreferences = ReaderPreferences.DEFAULT,
) {
    val hasPrevious: Boolean get() = previousChapter != null

    val hasNext: Boolean get() = nextChapter != null

    /** The rank of the current chapter in the novel, from 1; 0 when unknown. */
    val position: Int get() = chapters.indexOfFirst { it.id == chapter?.id } + 1
}

fun isChapterFinished(percent: Int): Boolean = percent >= FINISHED_PERCENT

fun shouldSavePosition(percent: Int, lastSavedPercent: Int): Boolean {
    if (percent == lastSavedPercent) return false

    val firstSave = lastSavedPercent == NO_SAVED_PERCENT
    val movedEnough = abs(percent - lastSavedPercent) >= POSITION_SAVE_STEP

    return firstSave || movedEnough || isChapterFinished(percent)
}

fun resumePercent(progress: ChapterProgress?): Int =
    if (progress?.read == true) 0 else progress?.scrollPosition ?: 0
