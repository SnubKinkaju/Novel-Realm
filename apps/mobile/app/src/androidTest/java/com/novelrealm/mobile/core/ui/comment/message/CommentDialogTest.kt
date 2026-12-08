package com.novelrealm.mobile.core.ui.comment.message

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.ui.comment.thread.ThreadComment
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CommentDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun menuAndPickerFollowTheCommentAcrossRecomposition() {
        val comment = mutableStateOf(ThreadComment(1, null, null, null, "First"))
        val edits = mutableListOf<Long>()
        val deletions = mutableListOf<Long>()

        compose.setContent {
            val row = comment.value
            val menu = rememberCommentDialogState(row.id)
            val actions = CommentActions({}, {}, { deletions += row.id }, { edits += row.id }, {}, null)
            NovelRealmTheme {
                CommentDialog(menu, row, actions) {
                    Button(onClick = { menu.current = CommentDialogKind.ActionMenu }) { Text(row.body) }
                }
            }
        }

        compose.onNodeWithText("First").performClick()
        compose.runOnIdle { comment.value = comment.value.copy(body = "Edited") }
        compose.onNodeWithText("Réagir").performClick()
        compose.onNodeWithContentDescription("Fermer").performClick()
        compose.onNodeWithText("Edited").performClick()
        compose.onNodeWithText("Modifier").performClick()
        compose.onNodeWithText("Edited").performClick()
        compose.onNodeWithText("Réagir").performClick()
        compose.runOnIdle { comment.value = comment.value.copy(id = 2, body = "Second") }
        compose.onNodeWithText("Réactions").assertDoesNotExist()
        compose.onNodeWithText("Second").performClick()
        compose.onNodeWithText("Supprimer").performClick()
        assertEquals(listOf(1L), edits)
        assertEquals(listOf(2L), deletions)
    }
}
