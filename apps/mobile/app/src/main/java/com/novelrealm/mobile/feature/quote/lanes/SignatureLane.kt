package com.novelrealm.mobile.feature.quote.lanes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.designsystem.chip.NrTogglePill
import com.novelrealm.mobile.core.designsystem.chip.NrTogglePills
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.stage.StageContext

/** The signature tool: the chapter's title, the author and the reader's pseudo, each added or left out in one tap. */
@Composable
internal fun SignatureLane(context: StageContext, modifier: Modifier = Modifier) {
    val signature = context.state.card?.signature ?: return
    val pills = listOf(NrTogglePill(stringResource(R.string.quote_signature_chapter_label), signature.chapterTitle),
        NrTogglePill(stringResource(R.string.quote_signature_author_label), signature.author),
        NrTogglePill(stringResource(R.string.quote_signature_me_label), signature.reader))

    NrTogglePills(pills, { index ->
        val next = when (index) {
            0 -> signature.copy(chapterTitle = !signature.chapterTitle)
            1 -> signature.copy(author = !signature.author)
            else -> signature.copy(reader = !signature.reader)
        }

        context.onAction(ForgeAction.Edit(CardEdit.Signature(next)))
    }, modifier)
}
