package com.novelrealm.mobile.core.ui.startup

import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect

/** Mihon's shortest splash: enough for a library read from the device or a quick answer, not for a slow network. */
private const val HOLD_CAP_MILLIS = 500L

/**
 * Holds the first draw of an activity, and with it the system splash, until its start screen can draw its content or
 * [capMillis] passed, as Mihon holds its splash until its library is loaded: the splash then gives way to the complete
 * screen in one change, instead of a spinner, then the tabs, then the grid. A gate made not [held] never waits.
 */
class FirstDrawGate(held: Boolean, private val capMillis: Long = HOLD_CAP_MILLIS,
    private val clock: () -> Long = SystemClock::uptimeMillis) {

    @Volatile
    private var opened = !held

    fun open() {
        opened = true
    }

    /** Whether a draw asked [elapsed] milliseconds after the hold began may happen. */
    fun lets(elapsed: Long): Boolean = opened || elapsed >= capMillis

    /**
     * Cancels the draws of [view] until the gate lets one through, then calls [onFirstDraw]. A cancelled draw asks for
     * the next frame, so the gate is asked again at each one, as core-splashscreen's keep-on-screen condition is.
     */
    fun hold(view: View, onFirstDraw: () -> Unit) {
        val start = clock()

        view.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!lets(clock() - start)) return false

                view.viewTreeObserver.removeOnPreDrawListener(this)
                onFirstDraw()

                return true
            }
        })
    }
}

/** An activity whose first draw a start screen can let through. */
interface FirstDrawOwner {
    val firstDrawGate: FirstDrawGate
}

/**
 * Lets the first draw of the activity through once [ready], in the frame that draws it, and reports the activity fully
 * drawn: the time to full display that logcat, Macrobenchmark and Play vitals read. The activity's own report would not
 * open the gate, since it waits for a drawn frame.
 */
@Composable
fun ReportStartDrawn(ready: Boolean) {
    val gate = (LocalActivity.current as? FirstDrawOwner)?.firstDrawGate

    ReportDrawnWhen { ready }

    if (ready) SideEffect { gate?.open() }
}
