package com.novelrealm.mobile.feature.quote.rewrite

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.cardprint.drafting.shownText
import com.novelrealm.mobile.core.data.cardprint.printing.CardFit
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import com.novelrealm.mobile.core.designsystem.button.NrPillButton
import com.novelrealm.mobile.core.designsystem.button.NrPillSpec
import com.novelrealm.mobile.core.designsystem.field.NrBudgetSpec
import com.novelrealm.mobile.core.designsystem.field.NrCharacterRing
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.lanes.TypeControls
import com.novelrealm.mobile.feature.quote.stage.StageContext

/**
 * The row over the keyboard while the words are written on the card, as a story editor lays it: the typeface, italic
 * and the alignment, then the character budget, which warns when the words no longer fit the card, and “Done”.
 */
@Composable
internal fun RewriteBar(context: StageContext, modifier: Modifier = Modifier) {
    val state = context.state
    val card = state.card ?: return
    val budget = NrBudgetSpec(card.shownText(state.passage.original).length, QuoteCard.MAX_LENGTH,
        strained = state.fit is CardFit.Overflow)
    val done = stringResource(R.string.quote_rewrite_done_label)

    Row(modifier.padding(horizontal = NrSpace.sm, vertical = NrSpace.xs),
        verticalAlignment = Alignment.CenterVertically) {
        TypeControls(context)
        Spacer(Modifier.weight(1f))
        NrCharacterRing(budget, Modifier.padding(end = NrSpace.md))
        NrPillButton(NrPillSpec(done), { context.onAction(ForgeAction.Rewrite(false)) },
            Modifier.padding(end = NrSpace.sm))
    }
}
