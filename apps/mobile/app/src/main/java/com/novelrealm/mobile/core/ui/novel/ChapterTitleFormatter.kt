package com.novelrealm.mobile.core.ui.novel

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse

private const val UNTITLED_CHAPTER_PREFIX = "Chapitre "

private val LeadingNumber = Regex("""^\s*(?:\p{L}+\.?\s*)?0*(\d+)(?!\d|[.,]\d)""")

/** The title to show: a chapter's title is sometimes blank, and every screen falls back the same way. */
val ChapterResponse.displayTitle: String
    get() = chapterDisplayTitle(title, chapterNumber)

val ChapterDetailResponse.displayTitle: String
    get() = chapterDisplayTitle(title, chapterNumber)

fun chapterDisplayTitle(title: String, chapterNumber: Int): String =
    title.takeIf { it.isNotBlank() } ?: "$UNTITLED_CHAPTER_PREFIX$chapterNumber"

/**
 * « Chapitre 12 · L'éveil », or the title alone when it names the number already, or the number alone. [prefix] names
 * the number: « Ch. » where the line is short.
 */
fun chapterLine(title: String, chapterNumber: Int, prefix: String = UNTITLED_CHAPTER_PREFIX): String {
    val shown = title.trim()

    return when {
        shown.isEmpty() -> "$prefix$chapterNumber"
        titleNamesNumber(shown, chapterNumber) -> shown
        else -> "$prefix$chapterNumber · $shown"
    }
}

/**
 * Whether [title] opens on the chapter's own number, alone or after one word in any language: « Chapitre 12 »,
 * « Chapter 12 - Nightmare », « Ch. 12 », « 12. L'éveil ». « Chapter 120 » and « Chapter 12.5 » name another number.
 */
fun titleNamesNumber(title: String, chapterNumber: Int): Boolean =
    LeadingNumber.find(title)?.groupValues?.get(1) == chapterNumber.toString()

internal fun chapterCountLabel(total: Int, visible: Int? = null): String = when (visible) {
    null -> "$total " + if (total > 1) "chapitres" else "chapitre"
    else -> "$visible " + (if (visible > 1) "visibles" else "visible") + " sur $total"
}
