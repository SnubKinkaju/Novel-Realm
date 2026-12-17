package com.novelrealm.mobile.core.ui.readertext

import android.app.ActivityManager
import android.content.Context
import android.view.View
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.novelrealm.mobile.core.designsystem.spacing.NrReadingGeometry
import com.novelrealm.mobile.core.designsystem.theme.Typography
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * The characters measured at most for one chapter: a long chapter, whose words stay well within the five thousand
 * shapes Minikin's cache holds, so that the next chapter warmed does not evict the current one.
 */
private const val MAX_CHARACTERS = 40_000

/** The chapters whose words stay warm: as many as the reader keeps in memory, the current, next and previous ones. */
private const val WARM_CHAPTERS = 3

/**
 * Measures, on a worker, the paragraphs of a chapter about to open with the reader's type, so that the frame that
 * shows it finds the shapes of its words in Minikin's cache, which the whole process shares, instead of shaping them
 * on the main thread. One chapter warms at a time: another chapter or another style cancels the one before. A chapter
 * warmed in the same style among the last ones is not measured again: going back to it, the reader would measure it on
 * the main thread at the same time, and the two would contend for the cache. A device with little memory does
 * nothing, since its cache would not keep the words long enough to serve.
 */
class ReaderTextWarmup(context: Context, dispatcher: CoroutineDispatcher) {

    private val appContext = context.applicationContext
    private val enabled = appContext.getSystemService(ActivityManager::class.java)?.isLowRamDevice == false

    // A warm-up that fails costs the frame nothing: the main thread then shapes the words itself.
    private val scope = CoroutineScope(SupervisorJob() + dispatcher + CoroutineExceptionHandler { _, _ -> })
    private val fontFamilyResolver by lazy { createFontFamilyResolver(appContext) }
    private var running: Job? = null
    private val warmed = ArrayDeque<Warming>()

    /** Warms the paragraphs of [content] opened on the paragraph [block], from that one. */
    fun warm(chapterId: Long, content: String, type: ReaderType, block: Int) {
        if (!enabled) return

        val density = Density(appContext)
        val margins = 2 * with(density) { NrReadingGeometry.pageMargin(type.margin).roundToPx() }
        val width = (appContext.resources.displayMetrics.widthPixels - margins).coerceAtLeast(1)
        val warming = Warming(chapterId, readerTextStyle(Typography.bodyLarge, type), density.density,
            density.fontScale, width)

        synchronized(this) {
            if (warming in warmed) return

            running?.cancel()
            warmed.addLast(warming)

            if (warmed.size > WARM_CHAPTERS) warmed.removeFirst()

            running = scope.launch { warming.measure(content, block, density) }
            running?.invokeOnCompletion { cause -> if (cause != null) forget(warming) }
        }
    }

    /** A warm-up cancelled or failed leaves its chapter cold, to be warmed again when it is prepared next. */
    private fun forget(warming: Warming) {
        synchronized(this) { warmed.remove(warming) }
    }

    private suspend fun Warming.measure(content: String, block: Int, density: Density) {
        val direction = if (appContext.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
            LayoutDirection.Rtl
        } else LayoutDirection.Ltr

        val measurer = TextMeasurer(fontFamilyResolver, density, direction, cacheSize = 0)
        val constraints = Constraints(maxWidth = width)
        val blocks = readerBlocks(content)
        var left = MAX_CHARACTERS

        for (index in openingOrder(blocks, block)) {
            if (left <= 0) return
            coroutineContext.ensureActive()
            measurer.measure(blocks[index], style, constraints = constraints)
            left -= blocks[index].length
        }
    }

    private data class Warming(
        val chapterId: Long,
        val style: TextStyle,
        val density: Float,
        val fontScale: Float,
        val width: Int,
    )
}
