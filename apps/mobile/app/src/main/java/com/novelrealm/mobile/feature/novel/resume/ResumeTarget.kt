package com.novelrealm.mobile.feature.novel.resume

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.ResumeMode

data class ResumeTarget(val chapter: ChapterResponse, val label: String, val fromTop: Boolean = false)

fun resumeTargetOf(chapters: List<ChapterResponse>, resume: NovelResumeResponse?): ResumeTarget? {
    val target = resume?.target ?: return null
    val chapter = chapters.firstOrNull { it.id == target.chapterId }

    return chapter?.let {
        val position = if (target.scrollPosition > 0) " · ${target.scrollPosition} %" else ""

        when (resume.mode) {
            ResumeMode.START -> ResumeTarget(it, "Commencer")
            ResumeMode.RESUME -> ResumeTarget(it, "Reprendre ch. ${it.chapterNumber}$position")
            ResumeMode.REREAD -> ResumeTarget(it, "Relire depuis le début", fromTop = true)
            else -> null
        }
    }
}

/** The chapter the resume bar opens, and where in its text: its top for a new reading or a reread. */
data class ResumeOpening(val chapterId: Long, val percent: Int)

fun ResumeTarget.opening(resume: NovelResumeResponse?): ResumeOpening {
    val saved = resume?.target?.scrollPosition?.takeIf { !fromTop && resume.mode == ResumeMode.RESUME }

    return ResumeOpening(chapter.id, saved ?: 0)
}
