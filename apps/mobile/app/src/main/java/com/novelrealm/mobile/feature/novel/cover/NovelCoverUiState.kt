package com.novelrealm.mobile.feature.novel.cover

import android.content.Intent
import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.designsystem.notice.NrNotice

/** The cover of [novel], the share sheet to start once ([send]), whether a command is under way, and its notices. */
@Immutable
data class NovelCoverUiState(
    val novel: Novel? = null,
    val busy: Boolean = false,
    val send: Intent? = null,
    val notices: List<NrNotice> = emptyList(),
)

/** Mihon's isCustomCover: the novel's row names a cover of the member's, which only a library novel shows. */
val NovelCoverUiState.isCustomCover: Boolean get() = novel?.customCover != null
