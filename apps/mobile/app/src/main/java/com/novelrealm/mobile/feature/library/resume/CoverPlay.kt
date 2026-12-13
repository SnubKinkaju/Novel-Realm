// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.resume

import com.novelrealm.client.model.ResumeChapter
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText

internal fun coverPlayLabel(title: String, chapter: ResumeChapter): UiText = UiText.Resource(
    R.string.library_resume_cover_description,
    listOf(title, chapter.chapterNumber, chapter.scrollPosition),
)
