package com.novelrealm.mobile.feature.quote.stage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.data.cardprint.printing.CardFit
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.forge.ForgeTool

/**
 * The chip on the card's edge when its text does not fit: "Passer en 9:16" when the story format holds it, else
 * "Raccourcir", which opens the text tool on the excerpt and its handles, or the writing when the words are the
 * reader's own and have no excerpt to trim. While the words are written, the budget ring says it instead.
 */
@Composable
internal fun StageChip(context: StageContext, modifier: Modifier = Modifier) {
    val state = context.state
    val fit = state.fit as? CardFit.Overflow ?: return
    val colors = context.appearance.colors
    val portrait = stringResource(R.string.quote_stage_portrait_label)
    val shorten = stringResource(R.string.quote_stage_shorten_label)
    val story = fit.storyFits && state.card?.ratio != CardRatio.STORY
    val opening = ForgeAction.Tool(ForgeTool.TEXTE).takeIf { state.tool != ForgeTool.TEXTE }
    val actions = when {
        story -> listOf(ForgeAction.Edit(CardEdit.Ratio(CardRatio.STORY)))
        state.card?.rewrite != null -> listOf(ForgeAction.Rewrite(true))
        else -> listOfNotNull(opening, ForgeAction.Excerpt(true))
    }

    if (state.rewriting || (!story && state.trimming)) return

    Box(modifier.height(NrSpace.section).clip(NrShape.pill).background(colors.overlay)
        .clickable(role = Role.Button) { actions.forEach(context.onAction) }
        .padding(horizontal = NrSpace.md), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides colors.onMedia) {
            NrText(NrTextRole.Label, if (story) portrait else shorten)
        }
    }
}
