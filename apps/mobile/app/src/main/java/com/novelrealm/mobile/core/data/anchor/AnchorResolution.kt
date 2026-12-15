package com.novelrealm.mobile.core.data.anchor

sealed interface AnchorResolution {

    /** The paragraph at [index] is the one the anchor was written on, unchanged. */
    data class Exact(val index: Int) : AnchorResolution

    /** The paragraph at [index] was edited since: both its neighbours still frame it. */
    data class Edited(val index: Int) : AnchorResolution

    /** A low-confidence guess: the paragraph at [index] sits beside the one neighbour still found. */
    data class Approximate(val index: Int) : AnchorResolution

    /** Nothing of the anchor is left in the chapter: what was written there shows apart, with its excerpt. */
    data object Orphan : AnchorResolution
}

/** The paragraph the anchor lands on, whatever the confidence; null when it lands nowhere. */
val AnchorResolution.paragraph: Int?
    get() = when (this) {
        is AnchorResolution.Exact -> index
        is AnchorResolution.Edited -> index
        is AnchorResolution.Approximate -> index
        AnchorResolution.Orphan -> null
    }
