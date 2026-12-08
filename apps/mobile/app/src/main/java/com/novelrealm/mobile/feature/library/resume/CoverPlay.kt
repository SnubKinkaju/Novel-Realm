// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.resume

import com.novelrealm.client.model.ResumeChapter

internal fun coverPlayLabel(title: String, chapter: ResumeChapter): String =
    "Reprendre « $title », chapitre ${chapter.chapterNumber}, ${chapter.scrollPosition} % du chapitre"
