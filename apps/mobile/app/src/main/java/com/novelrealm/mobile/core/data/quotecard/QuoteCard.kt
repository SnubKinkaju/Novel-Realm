package com.novelrealm.mobile.core.data.quotecard

import kotlinx.serialization.Serializable

/**
 * A quote card as its author designed it. [kept] and [marks] count UTF-16 units at grapheme boundaries: [kept] in the
 * original passage, [marks] in the original passage too, or in the rewrite when there is one. [layout] holds the text
 * blocks a finger moved; the others stand where the template puts them.
 */
@Serializable
data class QuoteCard(
    val look: CardLook,
    val ratio: CardRatio = CardRatio.PORTRAIT,
    val picture: CardPicture = CardPicture(),
    val signature: CardSignature = CardSignature(),
    val kept: CardRange? = null,
    val rewrite: String? = null,
    val marks: List<CardRange> = emptyList(),
    val layout: Map<CardLayer, LayerPlacement> = emptyMap(),
    val schema: Int = SCHEMA,
) {
    companion object {
        const val SCHEMA = 2
        const val MAX_MARKS = 3
        const val MAX_LENGTH = 500
    }
}

/** What a saved look carries: the template, the tint and the type overrides, null meaning "as the template says". */
@Serializable
data class CardLook(
    val template: CardTemplateId,
    val tint: CardTint = CardTint.AUTO,
    val family: CardFamily? = null,
    val italic: Boolean? = null,
    val align: CardAlign? = null,
)

/** The picture of a template that has one; [focusX] and [focusY] are null while the template's focus applies. */
@Serializable
data class CardPicture(
    val source: PictureSource = PictureSource.COVER,
    val photo: String? = null,
    val focusX: Float? = null,
    val focusY: Float? = null,
    val zoom: Float = 1f,
)

@Serializable
data class CardSignature(val chapterTitle: Boolean = false, val author: Boolean = false, val reader: Boolean = false)

@Serializable
data class CardRange(val start: Int, val end: Int)

/** A text block of the card that a finger can move: the quote, the novel's title, and each line of the details. */
enum class CardLayer { BODY, TITLE, CHAPTER, AUTHOR, READER }

/**
 * Where a moved block stands: its centre as a share of the width ([x]) and height ([y]) of the card's safe area, so
 * that it keeps its place among the others when the ratio changes, and its [scale] over the size the template gives it.
 * A change of ratio sets [height] instead, the block's height as a share of the safe area's: the template sets the
 * text larger on a taller card, and a block that kept its scale would grow over its neighbours.
 */
@Serializable
data class LayerPlacement(val x: Float, val y: Float, val scale: Float = 1f, val height: Float? = null)

/** The catalogue names a template by the lowercase name of its id. */
enum class CardTemplateId {
    VOILE, FENETRE, LUEUR, CONTREJOUR, PAGE;

    val key: String get() = name.lowercase()
}

enum class CardTint { AUTO, PAPER, NIGHT, PALETTE_1, PALETTE_2, PALETTE_3 }

enum class CardFamily { SERIF, SANS }

enum class CardAlign { START, CENTER, END }

/** The ratios a reader chooses; [key] names the format of the catalogue. */
enum class CardRatio(val key: String, val label: String) {
    PORTRAIT("portrait", "4:5"), STORY("story", "9:16"), SQUARE("square", "1:1");
}

enum class PictureSource { COVER, PHOTO }
