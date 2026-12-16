package com.novelrealm.mobile.core.ui.novel

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val LeadingNumber = Regex("""^\s*(?:\p{L}+\.?\s*)?0*(\d+)(?!\d|[.,]\d)""")

/**
 * The title of a chapter as the site names it, or its number where the site gives it no name. [chapterNumber] is the
 * number the phone recognized, -1 when it read none.
 */
fun chapterDisplayTitle(title: String, chapterNumber: Double): UiText =
    if (title.isNotBlank() || chapterNumber < 0) UiText.Raw(title)
    else UiText.Resource(R.string.common_chapter_number, listOf(formatChapterNumber(chapterNumber)))

/** Mihon's form of a chapter number: up to three decimals, none when it is whole. */
fun formatChapterNumber(number: Double): String =
    DecimalFormat("#.###", DecimalFormatSymbols(Locale.ROOT)).format(number)

fun chapterLine(title: String, chapterNumber: Int, short: Boolean = false): UiText {
    val shown = title.trim()
    val resource = if (short) R.string.common_chapter_number_short else R.string.common_chapter_number
    val number = UiText.Resource(resource, listOf(chapterNumber))

    return when {
        shown.isEmpty() -> number
        titleNamesNumber(shown, chapterNumber) -> UiText.Raw(shown)
        else -> UiText.Resource(R.string.ui_chapter_title_label, listOf(number, shown))
    }
}

/**
 * Whether [title] opens on the chapter's own number, alone or after one word in any language: « Chapitre 12 »,
 * « Chapter 12 - Nightmare », « Ch. 12 », « 12. L'éveil ». « Chapter 120 » and « Chapter 12.5 » name another number.
 */
fun titleNamesNumber(title: String, chapterNumber: Int): Boolean =
    LeadingNumber.find(title)?.groupValues?.get(1) == chapterNumber.toString()

internal fun chapterCountLabel(total: Int, visible: Int? = null): UiText =
    if (visible == null) UiText.Plural(R.plurals.ui_chapter_total_count, total)
    else UiText.Plural(R.plurals.ui_chapter_visible_count, visible, listOf(visible, total))
