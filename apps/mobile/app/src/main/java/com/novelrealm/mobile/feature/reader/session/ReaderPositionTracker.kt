package com.novelrealm.mobile.feature.reader.session

import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import kotlin.math.abs

/** A position read back within a hundredth of its paragraph of the one the page was moved to is that one. */
private const val NEAR_OFFSET = 100L

/**
 * Where the member stands in the chapter open, and whether they moved the page since it opened. A position another
 * device wrote applies while they have not, and the page moving itself to it is not the member moving it.
 */
class ReaderPositionTracker {

    /** The position the page was last moved to, by the member or to one another device wrote. */
    var last: ChapterPosition = ChapterPosition.START
        private set

    private var moved = false

    /** A chapter opened at [position], kept for it: the member has not moved its page yet. */
    fun opened(position: ChapterPosition) {
        moved = false
        last = position
    }

    /**
     * Whether [position], written by another device, moves the page: only while the member has not moved it and the
     * chapter is not [read], and when it differs from the last position, which it becomes.
     */
    fun pull(position: ChapterPosition, read: Boolean): Boolean {
        if (moved || read || position == last) return false

        last = position

        return true
    }

    /**
     * Whether the page settling at [position] is the member's move, which it is once they moved, when [finishing], or
     * away from the last position; [position] becomes the last one then.
     */
    fun settled(position: ChapterPosition, finishing: Boolean): Boolean {
        if (!moved && !finishing && position.isNear(last)) return false

        moved = true
        last = position

        return true
    }
}

private fun ChapterPosition.isNear(other: ChapterPosition) =
    block == other.block && abs(blockOffset - other.blockOffset) <= NEAR_OFFSET
