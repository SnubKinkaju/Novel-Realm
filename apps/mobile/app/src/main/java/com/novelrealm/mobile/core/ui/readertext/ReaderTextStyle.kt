package com.novelrealm.mobile.core.ui.readertext

import androidx.compose.ui.text.EmojiSupportMatch
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp

enum class ReaderTypeface { SANS, SERIF, MONO }

/** The reading preferences that shape the reader's paragraphs: their type, and the margins that set their width. */
data class ReaderType(
    val fontSize: Int,
    val lineHeight: Float,
    val typeface: ReaderTypeface,
    val justify: Boolean,
    val margin: Int,
)

private val ReaderTypeface.fontFamily: FontFamily
    get() = when (this) {
        ReaderTypeface.SANS -> FontFamily.SansSerif
        ReaderTypeface.SERIF -> FontFamily.Serif
        ReaderTypeface.MONO -> FontFamily.Monospace
    }

/**
 * The text of a chapter skips EmojiCompat: it would scan every paragraph for emoji to replace, and lay them out again
 * once its font arrives. The system font draws them, the emoji of its Android version included.
 */
private val ChapterPlatformStyle = PlatformTextStyle(EmojiSupportMatch.None)

/**
 * The type of the reader's paragraphs, from the body style of the theme, [base]: the reader draws with it, and the
 * warm-up measures with it, so that both lay out the same words.
 */
fun readerTextStyle(base: TextStyle, type: ReaderType): TextStyle = base.copy(
    fontSize = type.fontSize.sp,
    lineHeight = (type.fontSize * type.lineHeight).sp,
    fontFamily = type.typeface.fontFamily,
    textAlign = if (type.justify) TextAlign.Justify else TextAlign.Start,
    letterSpacing = 0.sp,
    platformStyle = ChapterPlatformStyle,
)
