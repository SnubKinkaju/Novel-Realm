package com.novelrealm.mobile.ui.reader.chapter.session

import com.novelrealm.mobile.data.remote.dto.library.ChapterProgressDto
import kotlin.math.abs

const val FINISHED_PERCENT = 97
const val NO_SAVED_PERCENT = -1

/** The resume position is written again only once the reader has moved at least this many points. */
private const val POSITION_SAVE_STEP = 3

fun isChapterFinished(percent: Int): Boolean = percent >= FINISHED_PERCENT

fun shouldSavePosition(percent: Int, lastSavedPercent: Int): Boolean {
    if (percent == lastSavedPercent) return false

    val firstSave = lastSavedPercent == NO_SAVED_PERCENT
    val movedEnough = abs(percent - lastSavedPercent) >= POSITION_SAVE_STEP
    return firstSave || movedEnough || isChapterFinished(percent)
}

fun resumePercent(progress: ChapterProgressDto?): Int =
    if (progress?.read == true) 0 else progress?.scrollPosition ?: 0
