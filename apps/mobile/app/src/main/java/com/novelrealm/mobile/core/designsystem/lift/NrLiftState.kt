package com.novelrealm.mobile.core.designsystem.lift

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/**
 * The element a long press lifted: its [key], where it sat in the window, and the part of it the screen [shown], less
 * than the whole when a bar or the edge of a list hid the rest.
 */
data class NrLift(val key: Any, val origin: Rect, val shown: Rect = origin)

/**
 * The one element lifted over a screen, if any, and the finger that lifted it while it stays down: a finger that slides
 * onto an action of the menu and lifts there picks it, in one gesture.
 */
@Stable
class NrLiftState internal constructor() {
    var lifted by mutableStateOf<NrLift?>(null)
        private set

    /** The lifted element is leaving: its menu no longer answers. */
    internal var closing by mutableStateOf(false)
        private set

    /** It leaves back to its place; an action picked fades it where it is instead, as the action changes the grid. */
    internal var returning by mutableStateOf(true)
        private set

    /** Where the finger that lifted the element is, in pixels of the window, while it stays down. */
    internal var finger by mutableStateOf<Offset?>(null)
        private set

    /** The action under [finger], by its index in the menu; the menu tells it as the finger moves. */
    internal var hovered by mutableStateOf<Int?>(null)

    internal var onRelease: (Int) -> Unit = {}

    /**
     * The lifted copy has drawn. The element hides only then: the copy's window takes a frame or more to open, and the
     * element would leave a hole in the grid meanwhile.
     */
    internal var covered by mutableStateOf(false)
        private set

    /**
     * The element of [key] stays hidden while its copy covers it, lifted or going home, but not while a picked action
     * fades the copy where it is.
     */
    internal fun hides(key: Any): Boolean = lifted?.key == key && covered && (returning || !closing)

    internal fun cover() {
        if (!Snapshot.withoutReadObservation { covered }) covered = true
    }

    fun lift(key: Any, origin: Rect, shown: Rect = origin) {
        if (lifted != null) return

        closing = false
        returning = true
        covered = false
        lifted = NrLift(key, origin, shown)
    }

    /** Starts the way back; the menu ends it with [settle] once its element is home. */
    fun dismiss() = leave(home = true)

    internal fun pick() = leave(home = false)

    private fun leave(home: Boolean) {
        finger = null
        hovered = null
        returning = home
        closing = lifted != null
    }

    internal fun settle() {
        lifted = null
        closing = false
    }

    internal fun track(position: Offset) {
        if (lifted != null && !closing) finger = position
    }

    /** The finger lifted: on an action, it picks it; elsewhere the menu stays open for a tap. */
    internal fun release() {
        val picked = hovered

        finger = null
        hovered = null
        picked?.let(onRelease)
    }
}

@Composable
fun rememberNrLiftState(): NrLiftState = remember { NrLiftState() }
