// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.resume

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText

/** What a screen reader says of the resume button of a cover, which opens the novel's next unread chapter. */
internal fun coverPlayLabel(title: String): UiText = UiText.Resource(R.string.library_resume_novel_description,
    listOf(title))
