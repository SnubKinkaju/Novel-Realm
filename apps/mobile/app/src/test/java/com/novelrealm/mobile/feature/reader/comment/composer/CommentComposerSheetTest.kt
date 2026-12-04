package com.novelrealm.mobile.ui.reader.comment.composer

import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.ui.reader.comment.discussion.ComposerTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class CommentComposerSheetTest {

    @Test
    fun theTitleSaysWhatTheComposerIsWriting() {
        val edit = ComposerTarget.Edit(ChapterCommentDto(id = 1), rootId = null)

        assertEquals("Ton avis sur ce chapitre", composerTitle(ComposerTarget.NewThread))
        assertEquals("Réponse à Carole", composerTitle(ComposerTarget.Reply(rootId = 2, toPseudo = "Carole")))
        assertEquals("Réponse au fil", composerTitle(ComposerTarget.Reply(rootId = 2, toPseudo = null)))
        assertEquals("Modifier ton message", composerTitle(edit))
    }
}
