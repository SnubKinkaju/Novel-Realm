package com.novelrealm.mobile.feature.quote.lanes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.designsystem.chip.NrTogglePill
import com.novelrealm.mobile.core.designsystem.chip.NrTogglePills
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.stage.StageContext

/** The signature tool: the chapter's title, the author and the reader's pseudo, each added or left out in one tap. */
@Composable
internal fun SignatureLane(context: StageContext, modifier: Modifier = Modifier) {
    val signature = context.state.card?.signature ?: return
    val pills = listOf(NrTogglePill("Chapitre", signature.chapterTitle), NrTogglePill("Auteur", signature.author),
        NrTogglePill("Moi", signature.reader))

    NrTogglePills(pills, { index ->
        val next = when (index) {
            0 -> signature.copy(chapterTitle = !signature.chapterTitle)
            1 -> signature.copy(author = !signature.author)
            else -> signature.copy(reader = !signature.reader)
        }

        context.onAction(ForgeAction.Edit(CardEdit.Signature(next)))
    }, modifier)
}
