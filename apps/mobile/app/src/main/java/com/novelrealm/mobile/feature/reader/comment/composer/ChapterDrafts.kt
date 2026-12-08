package com.novelrealm.mobile.feature.reader.comment.composer

import com.novelrealm.client.model.GifResponse
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsUiState
import com.novelrealm.mobile.feature.reader.comment.discussion.ComposerTarget

internal class ChapterDrafts {
    private data class Draft(val text: String, val caret: Int, val gif: GifResponse?, val mentions: Map<Long, String>)

    private val saved = mutableMapOf<ComposerTarget, Draft>()

    fun keep(state: ChapterCommentsUiState, picked: Map<Long, String>) {
        if (state.target !is ComposerTarget.Edit && (state.draft.isNotBlank() || state.attachedGif != null)) {
            saved[state.target] = Draft(state.draft, state.caret, state.attachedGif, picked)
        }
    }

    fun resume(state: ChapterCommentsUiState, restoreMentions: (Map<Long, String>) -> Unit): ChapterCommentsUiState {
        val draft = saved.remove(state.target) ?: return state
        restoreMentions(draft.mentions)

        return state.copy(draft = draft.text, caret = draft.caret, attachedGif = draft.gif)
    }
}
