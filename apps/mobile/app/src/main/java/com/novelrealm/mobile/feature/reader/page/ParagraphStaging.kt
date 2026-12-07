package com.novelrealm.mobile.feature.reader.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import com.novelrealm.mobile.feature.reader.style.ReaderStyle
import kotlin.math.ceil

/** The screens of text each frame composes while a chapter arrives: the first frame fills the screen and more. */
private const val SCREENS_PER_FRAME = 1.5f

/** The width of an average glyph, in ems, a little wide so that the estimate counts more lines than it shows. */
private const val GLYPH_WIDTH_EM = 0.6f

/** The line height of a style that leaves it unspecified, in ems. */
private const val DEFAULT_LINE_HEIGHT_EM = 1.5f

/** A page composed anew says so; restored after its activity was recreated, it says it is not. */
private val FreshPage = Saver<Boolean, Boolean>(save = { false }, restore = { it })

/** The sizes in pixels that tell how much text a screen of the reader holds. */
internal data class PageMetrics(
    val screenHeight: Float,
    val lineWidth: Float,
    val fontSize: Float,
    val lineHeight: Float,
    val paragraphGap: Float,
)

/**
 * The end, exclusive, of the paragraphs from [from] that fill [screens] screens of [metrics], estimated from their
 * length; at least one paragraph, so that the text always moves on.
 */
internal fun paragraphsFilling(blocks: List<String>, from: Int, metrics: PageMetrics,
    screens: Float = SCREENS_PER_FRAME): Int {
    val charactersPerLine = (metrics.lineWidth / (metrics.fontSize * GLYPH_WIDTH_EM)).coerceAtLeast(1f)
    val budget = metrics.screenHeight * screens
    var height = 0f
    var end = from

    while (end < blocks.size && (end == from || height < budget)) {
        val lines = ceil(blocks[end].length / charactersPerLine).coerceAtLeast(1f)
        height += lines * metrics.lineHeight + metrics.paragraphGap
        end++
    }

    return end
}

/**
 * How many paragraphs of the chapter the page composes. A chapter that opens at its top, [opensAtTop], composes first
 * the paragraphs that fill the screen and a half more, then as many at each frame until the whole text is there: its
 * first frame lays out what shows rather than the whole chapter, and the rest arrives below the screen before a finger
 * can reach it. A chapter that opens at a saved position, at a passage or at its discussion composes all of them at
 * once, as does a page restored after a rotation, since reaching that place needs the whole text measured.
 */
@Composable
internal fun rememberComposedParagraphs(blocks: List<String>, opensAtTop: Boolean, style: ReaderStyle): Int {
    val fresh = rememberSaveable(blocks, saver = FreshPage) { true }
    val metrics = pageMetrics(style)
    val latestMetrics by rememberUpdatedState(metrics)
    val composed = remember(blocks) {
        mutableIntStateOf(if (opensAtTop && fresh) paragraphsFilling(blocks, 0, metrics) else blocks.size)
    }

    LaunchedEffect(composed, blocks) {
        while (composed.intValue < blocks.size) {
            withFrameNanos { }
            composed.intValue = paragraphsFilling(blocks, composed.intValue, latestMetrics)
        }
    }

    return composed.intValue
}

@Composable
private fun pageMetrics(style: ReaderStyle): PageMetrics {
    val window = LocalWindowInfo.current.containerSize
    val text = style.textStyle

    return with(LocalDensity.current) {
        val fontSize = text.fontSize.toPx()
        val lineHeight = if (text.lineHeight.isSp) text.lineHeight.toPx() else fontSize * DEFAULT_LINE_HEIGHT_EM

        PageMetrics(window.height.toFloat(), window.width - 2 * style.horizontalPadding.toPx(), fontSize, lineHeight,
            style.paragraphSpacing.toPx())
    }
}
