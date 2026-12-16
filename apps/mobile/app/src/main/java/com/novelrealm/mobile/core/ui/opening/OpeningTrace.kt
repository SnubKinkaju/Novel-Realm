package com.novelrealm.mobile.core.ui.opening

import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.tracing.Trace

/**
 * The screens whose opening a trace section measures, from the tap that opens them to the first frame that draws their
 * content: the journeys of :baselineprofile read each [section] with Macrobenchmark's TraceSectionMetric, the latency
 * a member feels rather than the worst frame. A section costs about ten microseconds, once per opening: never one per
 * row or per paragraph.
 */
enum class Opening(val section: String) {
    Reader("open:reader"),
    Novel("open:novel"),
    NewMessage("open:newMessage"),
    Settings("open:settings"),
    Profile("open:profile"),
    Mailbox("open:mailbox"),
}

/** A route whose screen's opening is traced: pushing it on a back stack starts the section of [opening]. */
interface TracedRoute {
    val opening: Opening
}

/**
 * The sections of the openings under way. An asynchronous section, since the tap and the frame that ends it run in
 * different frames; one at a time per screen, its cookie the screen's, so an opening asked again before it showed
 * keeps its first tap. Main thread only, as the taps and the draws are.
 */
object OpeningTrace {

    private val started = mutableSetOf<Opening>()
    private val drawing = mutableSetOf<Opening>()

    /** Starts the section of [route]'s opening, when its screen is traced. */
    fun begin(route: Any) {
        val opening = (route as? TracedRoute)?.opening ?: return

        if (started.add(opening)) Trace.beginAsyncSection(opening.section, opening.ordinal)
    }

    /** Ends the section of [opening] once [view] drew its next frame, the one that shows the content. */
    fun endAfterDraw(opening: Opening, view: View) {
        if (opening !in started || !drawing.add(opening)) return

        // The draw that follows the change the screen just made, the content's own frame: the section ends after it.
        view.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                view.viewTreeObserver.removeOnPreDrawListener(this)
                view.post { end(opening) }

                return true
            }
        })

        view.invalidate()
    }

    /** Ends the section of [route]'s opening without a frame: the member went back before its screen opened. */
    fun abandon(route: Any) {
        val opening = (route as? TracedRoute)?.opening ?: return

        if (opening !in drawing && started.remove(opening)) Trace.endAsyncSection(opening.section, opening.ordinal)
    }

    private fun end(opening: Opening) {
        drawing.remove(opening)

        if (started.remove(opening)) Trace.endAsyncSection(opening.section, opening.ordinal)
    }
}

/** Ends the section of [opening] in the frame that first draws the screen once [ready], its content shown. */
@Composable
fun ReportOpened(opening: Opening, ready: Boolean) {
    val view = LocalView.current

    if (ready) SideEffect { OpeningTrace.endAfterDraw(opening, view) }
}
