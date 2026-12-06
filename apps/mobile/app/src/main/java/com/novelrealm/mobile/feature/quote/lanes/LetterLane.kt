package com.novelrealm.mobile.feature.quote.lanes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.core.data.cardprint.composition.CardTemplate
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.data.cardprint.drafting.changedText
import com.novelrealm.mobile.core.data.quotecard.CardAlign
import com.novelrealm.mobile.core.data.quotecard.CardFamily
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.glyphbutton.NrGlyphButton
import com.novelrealm.mobile.core.designsystem.glyphbutton.NrGlyphSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.stage.StageContext

private const val GLYPH_SIZE = 20

/**
 * The text tool, open straight on the letters: the typeface, italic, the alignment, the rewrite on the card, the
 * excerpt of the passage with its marks, and the way back to the quote as it was.
 */
@Composable
internal fun LetterLane(context: StageContext, modifier: Modifier = Modifier) {
    val state = context.state
    val card = state.card ?: return
    val rewritten = card.rewrite != null

    Row(modifier, Arrangement.spacedBy(NrSpace.xs, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        TypeControls(context)
        NrIconButton(NrIconButtonSpec("Modifier le texte", Icons.Outlined.Edit),
            { context.onAction(ForgeAction.Rewrite(true)) })
        NrIconButton(NrIconButtonSpec(if (rewritten) "Surligner des mots" else "Couper l’extrait et surligner",
            if (rewritten) Icons.Outlined.BorderColor else Icons.Outlined.ContentCut, checked = state.trimming),
            { context.onAction(ForgeAction.Excerpt(!state.trimming)) })
        NrIconButton(NrIconButtonSpec("Revenir au texte d’origine", Icons.Outlined.Restore,
            state = if (card.changedText) NrButtonStatus.Ready else NrButtonStatus.Disabled),
            { context.onAction(ForgeAction.Edit(CardEdit.Original)) })
    }
}

/** The typeface, italic and the alignment of the words, in the text tool and over the keyboard. */
@Composable
internal fun TypeControls(context: StageContext, modifier: Modifier = Modifier) {
    val card = context.state.card ?: return
    val template = context.state.scenes.current?.scene?.frame?.template ?: return
    val family = card.look.family ?: if (template.font == "figtree") CardFamily.SANS else CardFamily.SERIF
    val align = card.look.align ?: templateAlign(template)
    val edit = { change: CardEdit -> context.onAction(ForgeAction.Edit(change)) }

    Row(modifier, Arrangement.spacedBy(NrSpace.xs), Alignment.CenterVertically) {
        NrGlyphButton(NrGlyphSpec("Aa", "Police : ${if (family == CardFamily.SANS) "Figtree" else "Spectral"}",
            glyphStyle(family)), { edit(CardEdit.Family(nextFamily(family, template))) })
        NrIconButton(NrIconButtonSpec("Italique", Icons.Outlined.FormatItalic, checked = card.look.italic == true),
            { edit(CardEdit.Italic(if (card.look.italic == true) null else true)) })
        NrIconButton(NrIconButtonSpec(alignLabel(align), alignIcon(align)),
            { edit(CardEdit.Align(nextAlign(align, template))) })
    }
}

@Composable
private fun glyphStyle(family: CardFamily): TextStyle {
    val assets = LocalContext.current.assets

    return remember(family, assets) {
        val path = if (family == CardFamily.SANS) "quote-cards/fonts/figtree/Figtree.ttf"
        else "quote-cards/fonts/spectral/Spectral-Regular.ttf"

        TextStyle(fontFamily = FontFamily(Font(path, assets)), fontSize = GLYPH_SIZE.sp)
    }
}

/** The other typeface, none when it is the template's own. */
private fun nextFamily(current: CardFamily, template: CardTemplate): CardFamily? {
    val next = if (current == CardFamily.SERIF) CardFamily.SANS else CardFamily.SERIF
    val own = if (template.font == "figtree") CardFamily.SANS else CardFamily.SERIF

    return next.takeIf { it != own }
}

/** The next alignment of start, centre and end, none when it is the template's own. */
private fun nextAlign(current: CardAlign, template: CardTemplate): CardAlign? {
    val next = CardAlign.entries[(current.ordinal + 1) % CardAlign.entries.size]

    return next.takeIf { it != templateAlign(template) }
}

private fun templateAlign(template: CardTemplate): CardAlign = when (template.align) {
    "center" -> CardAlign.CENTER
    "end" -> CardAlign.END
    else -> CardAlign.START
}

private fun alignIcon(align: CardAlign) = when (align) {
    CardAlign.START -> Icons.AutoMirrored.Outlined.FormatAlignLeft
    CardAlign.CENTER -> Icons.Outlined.FormatAlignCenter
    CardAlign.END -> Icons.AutoMirrored.Outlined.FormatAlignRight
}

private fun alignLabel(align: CardAlign) = when (align) {
    CardAlign.START -> "Aligné au début"
    CardAlign.CENTER -> "Centré"
    CardAlign.END -> "Aligné à la fin"
}
