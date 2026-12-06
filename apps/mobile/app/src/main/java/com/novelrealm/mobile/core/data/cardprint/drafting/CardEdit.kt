package com.novelrealm.mobile.core.data.cardprint.drafting

import com.novelrealm.mobile.core.data.quotecard.CardAlign
import com.novelrealm.mobile.core.data.quotecard.CardFamily
import com.novelrealm.mobile.core.data.quotecard.CardLayer
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardPicture
import com.novelrealm.mobile.core.data.quotecard.CardRange
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.CardSignature
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.CardTint
import com.novelrealm.mobile.core.data.quotecard.LayerPlacement
import com.novelrealm.mobile.core.data.quotecard.PictureSource
import com.novelrealm.mobile.core.data.quotecard.QuoteCard

/** One change of a card, as a tool or a gesture of the forge makes it. */
internal sealed interface CardEdit {
    data class Look(val look: CardLook) : CardEdit
    data class Tint(val tint: CardTint) : CardEdit
    data class Family(val family: CardFamily?) : CardEdit
    data class Italic(val italic: Boolean?) : CardEdit
    data class Align(val align: CardAlign?) : CardEdit
    /** A new ratio; [layout], when set, pins every block where it stands, so that moved blocks keep their places. */
    data class Ratio(val ratio: CardRatio, val layout: Map<CardLayer, LayerPlacement>? = null) : CardEdit
    data class Picture(val source: PictureSource, val photo: String?) : CardEdit
    /** The focus of the picture, null for the template's own, and its zoom. */
    data class Framing(val x: Float?, val y: Float?, val zoom: Float) : CardEdit
    data class Signature(val signature: CardSignature) : CardEdit
    data class Trim(val kept: CardRange?) : CardEdit
    data class Rewrite(val text: String) : CardEdit
    data class Mark(val word: CardRange) : CardEdit
    data object Original : CardEdit

    /** A text block moved, or given back to the template's place when [placement] is null. */
    data class Place(val layer: CardLayer, val placement: LayerPlacement?) : CardEdit

    /** Every text block back where the template puts it. */
    data object ResetLayout : CardEdit
}

/** The card after [edit]; [original] is the text of the quote. */
internal fun QuoteCard.apply(edit: CardEdit, original: String): QuoteCard = when (edit) {
    is CardEdit.Look, is CardEdit.Tint, is CardEdit.Family, is CardEdit.Italic, is CardEdit.Align ->
        copy(look = look.restyled(edit))
    is CardEdit.Picture, is CardEdit.Framing -> copy(picture = picture.reframed(edit))
    is CardEdit.Ratio, is CardEdit.Place, CardEdit.ResetLayout -> relaid(edit)
    is CardEdit.Signature -> copy(signature = edit.signature)
    is CardEdit.Trim, is CardEdit.Rewrite, is CardEdit.Mark, CardEdit.Original -> retexted(edit, original)
}

private fun CardLook.restyled(edit: CardEdit): CardLook = when (edit) {
    is CardEdit.Look -> edit.look
    is CardEdit.Tint -> copy(tint = edit.tint)
    is CardEdit.Family -> copy(family = edit.family)
    is CardEdit.Italic -> copy(italic = edit.italic)
    is CardEdit.Align -> copy(align = edit.align)
    else -> this
}

private fun CardPicture.reframed(edit: CardEdit): CardPicture = when (edit) {
    is CardEdit.Picture -> CardPicture(edit.source, edit.photo ?: photo)
    is CardEdit.Framing -> copy(focusX = edit.x, focusY = edit.y, zoom = edit.zoom)
    else -> this
}

private fun QuoteCard.relaid(edit: CardEdit): QuoteCard = when (edit) {
    is CardEdit.Ratio -> copy(ratio = edit.ratio, layout = edit.layout ?: layout)
    is CardEdit.Place -> copy(layout = edit.placement?.let { layout + (edit.layer to it) } ?: (layout - edit.layer))
    CardEdit.ResetLayout -> copy(layout = emptyMap())
    else -> this
}

private fun QuoteCard.retexted(edit: CardEdit, original: String): QuoteCard = when (edit) {
    is CardEdit.Trim -> trimmed(edit.kept, original)
    is CardEdit.Rewrite -> copy(rewrite = edit.text.take(QuoteCard.MAX_LENGTH), marks = emptyList())
    is CardEdit.Mark -> toggleMark(marks, edit.word, rewrite ?: original)?.let { copy(marks = it) } ?: this
    CardEdit.Original -> copy(kept = null, rewrite = null, marks = emptyList())
    else -> this
}

/** The look a template takes from the current one: its tint, and none of the type overrides. */
internal fun templateLook(current: CardLook, template: CardTemplateId): CardLook = CardLook(template, current.tint)

/** The text the card shows before the excerpt marks: the rewrite, else the excerpt kept, else the whole quote. */
internal fun QuoteCard.shownText(original: String): String {
    val bounds = 0..original.length

    return rewrite ?: kept?.let { original.substring(it.start.coerceIn(bounds), it.end.coerceIn(bounds)) } ?: original
}

/** Whether the text tool's "original" button has anything to restore. */
internal val QuoteCard.changedText: Boolean get() = kept != null || rewrite != null || marks.isNotEmpty()

/** Closes a keyboard session: an empty rewrite, or one equal to the excerpt, gives the original back. */
internal fun QuoteCard.settledRewrite(original: String): QuoteCard {
    val text = rewrite ?: return this
    val excerpt = copy(rewrite = null).shownText(original)

    return if (text.isBlank() || text.trim() == excerpt.trim()) copy(rewrite = null) else this
}

private fun QuoteCard.trimmed(range: CardRange?, original: String): QuoteCard {
    val whole = range == null || (range.start <= 0 && range.end >= original.length)
    val kept = range.takeUnless { whole }

    return copy(kept = kept, marks = clipMarks(marks, kept))
}
