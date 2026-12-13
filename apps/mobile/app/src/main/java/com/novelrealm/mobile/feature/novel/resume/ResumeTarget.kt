package com.novelrealm.mobile.feature.novel.resume

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.ResumeMode
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText

data class ResumeTarget(val chapter: ChapterResponse, val label: UiText)

fun resumeTargetOf(chapters: List<ChapterResponse>, resume: NovelResumeResponse?): ResumeTarget? {
    val target = resume?.target ?: return null
    val chapter = chapters.firstOrNull { it.id == target.chapterId }

    return chapter?.let {
        when (resume.mode) {
            ResumeMode.START -> ResumeTarget(it, UiText.Resource(R.string.novel_resume_start_label))
            ResumeMode.RESUME -> ResumeTarget(it, if (target.scrollPosition > 0) {
                UiText.Resource(R.string.novel_resume_chapter_progress_label,
                    listOf(it.chapterNumber, target.scrollPosition))
            } else UiText.Resource(R.string.novel_resume_chapter_label, listOf(it.chapterNumber)))
            else -> null
        }
    }
}

/** The chapter the resume bar opens, and where in its text: its top for a new reading. */
data class ResumeOpening(val chapterId: Long, val percent: Int)

fun ResumeTarget.opening(resume: NovelResumeResponse?): ResumeOpening {
    val saved = resume?.target?.scrollPosition?.takeIf { resume.mode == ResumeMode.RESUME }

    return ResumeOpening(chapter.id, saved ?: 0)
}
